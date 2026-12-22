package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VehicleTier
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MasarAiVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class FareAdvice(
    val recommendedFare: Int,
    val fairnessLabel: String,
    val acceptanceChancePercent: Int,
    val tipAr: String
)

sealed interface FareAdviceUiState {
    data object Idle : FareAdviceUiState
    data object Loading : FareAdviceUiState
    data class Success(val advice: FareAdvice) : FareAdviceUiState
    data class Error(val message: String) : FareAdviceUiState
}

data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data object Loading : AssistantUiState
    data class Error(val message: String) : AssistantUiState
}

class MasarAiViewModel : ViewModel() {

    private val fareAdviceSchema = Schema.obj(
        properties = mapOf(
            "recommendedFare" to Schema.integer(description = "Recommended fair fare in EGP rounded to nearest 5"),
            "fairnessLabel" to Schema.string(description = "Short Arabic label like عادل ومناسب or منخفض قليلاً or سريع القبول"),
            "acceptanceChancePercent" to Schema.integer(description = "Estimated chance 0..100 that nearby drivers accept quickly"),
            "tipAr" to Schema.string(description = "Concise practical Arabic tip for the passenger in 1-2 sentences")
        )
    )

    private val assistantSystemInstruction = content {
        text(
            "أنت مساعد ذكي داخل تطبيق «مسار» لطلب السيارات والتفاوض على الأجرة مع التتبع المباشر على الخريطة في مصر. " +
                "أجب دائماً باللغة العربية الفصحى البسيطة والودودة وبإيجاز عملي مفيد (2 إلى 4 جمل غالباً). " +
                "ساعد الركاب والسائقين في تقدير الأجرة العادلة، اختيار أفضل نقاط الانطلاق لتفادي الزحام، نصائح السلامة، وكتابة ملاحظات واضحة للسائق."
        )
    }

    private fun fareAdviceConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fareAdviceSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFareModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = fareAdviceConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFareModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = fareAdviceConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val _fareAdviceState = MutableStateFlow<FareAdviceUiState>(FareAdviceUiState.Idle)
    val fareAdviceState: StateFlow<FareAdviceUiState> = _fareAdviceState.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            AssistantMessage(
                id = "welcome",
                isUser = false,
                text = "أهلاً بك في مساعد مسار الذكي! اسألني عن الأجرة العادلة، أفضل وقت للانطلاق، أو نصائح سريعة لرحلتك."
            )
        )
    )
    val messages: StateFlow<List<AssistantMessage>> = _messages.asStateFlow()

    private val _assistantState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val assistantState: StateFlow<AssistantUiState> = _assistantState.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun analyzeFare(
        pickupName: String,
        dropoffName: String,
        distanceKm: Double,
        estimatedMinutes: Int,
        tier: VehicleTier,
        offeredFare: Double
    ) {
        viewModelScope.launch {
            _fareAdviceState.value = FareAdviceUiState.Loading
            val prompt = """
                حلّل هذه الرحلة داخل تطبيق مسار واقترح السعر العادل بالجنيه المصري (مقرب لأقرب 5 جنيه):
                - من: $pickupName
                - إلى: $dropoffName
                - المسافة: ${String.format("%.1f", distanceKm)} كم
                - الوقت المتوقع: $estimatedMinutes دقيقة
                - فئة السيارة: ${tier.labelAr}
                - عرض الراكب الحالي: ${offeredFare.toInt()} ج.م
                أعد النتيجة بصيغة JSON حسب المخطط المحدد فقط.
            """.trimIndent()

            try {
                val jsonString = runWithFallback(primaryFareModel, fallbackFareModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let { buffer.append(it) }
                    }
                    buffer.toString()
                }
                if (jsonString.isBlank()) {
                    _fareAdviceState.value = FareAdviceUiState.Error("عاد النموذج باستجابة فارغة، حاول مرة أخرى.")
                    return@launch
                }
                val obj = JSONObject(jsonString)
                val recommended = obj.optInt("recommendedFare", offeredFare.toInt()).coerceIn(20, 5000)
                val fairness = obj.optString("fairnessLabel", "سعر مقترح")
                val chance = obj.optInt("acceptanceChancePercent", 75).coerceIn(5, 100)
                val tip = obj.optString("tipAr", "السعر المقترح يساعدك في الحصول على سائق بسرعة.")
                _fareAdviceState.value = FareAdviceUiState.Success(
                    FareAdvice(
                        recommendedFare = recommended,
                        fairnessLabel = fairness,
                        acceptanceChancePercent = chance,
                        tipAr = tip
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Fare advice timed out after fallback", e)
                _fareAdviceState.value = FareAdviceUiState.Error("انتهت مهلة تحليل السعر، يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fare advice generation failed", e)
                _fareAdviceState.value = FareAdviceUiState.Error(
                    e.localizedMessage ?: "تعذر تحليل السعر حالياً."
                )
            }
        }
    }

    fun resetFareAdvice() {
        _fareAdviceState.value = FareAdviceUiState.Idle
    }

    fun sendAssistantMessage(userText: String, tripContext: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _assistantState.value is AssistantUiState.Loading) return

        val userMsg = AssistantMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        val botId = "m_${System.currentTimeMillis() + 1}"
        _messages.update { it + userMsg }
        _assistantState.value = AssistantUiState.Loading

        val promptWithContext = if (tripContext.isNotBlank()) {
            "سياق الرحلة الحالية: $tripContext\n\nسؤال المستخدم: $trimmed"
        } else {
            trimmed
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            val partial = accumulated.toString()
                            _messages.update { list ->
                                if (list.any { it.id == botId }) {
                                    list.map { if (it.id == botId) it.copy(text = partial, isStreaming = true) else it }
                                } else {
                                    list + AssistantMessage(botId, isUser = false, text = partial, isStreaming = true)
                                }
                            }
                        }
                    }
                    accumulated.toString()
                }
                if (replyText.isNotBlank()) {
                    _messages.update { list ->
                        list.map { if (it.id == botId) it.copy(text = replyText, isStreaming = false) else it }
                    }
                    chatHistory.add(content("user") { text(promptWithContext) })
                    chatHistory.add(content("model") { text(replyText) })
                    _assistantState.value = AssistantUiState.Idle
                } else {
                    _assistantState.value = AssistantUiState.Error("لم يتم استلام رد من المساعد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant reply timed out after fallback", e)
                _messages.update { list -> list.filterNot { it.id == botId } }
                _assistantState.value = AssistantUiState.Error("انتهت مهلة الاتصال بالمساعد، حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant chat failed", e)
                _messages.update { list -> list.filterNot { it.id == botId } }
                _assistantState.value = AssistantUiState.Error(
                    e.localizedMessage ?: "تعذر إرسال الرسالة إلى المساعد."
                )
            }
        }
    }
}
