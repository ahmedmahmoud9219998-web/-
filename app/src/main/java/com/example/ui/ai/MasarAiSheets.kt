package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantMessage
import com.example.ai.AssistantUiState
import com.example.ai.FareAdviceUiState
import com.example.ui.theme.DropoffCoral
import com.example.ui.theme.DropoffCoralSoft
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldRoute
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.OnElectricLime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SlateMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FareAdviceSheet(
    state: FareAdviceUiState,
    currentOffer: Int,
    onApplyRecommendedFare: (Int) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ElectricLimeContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "تحليل السعر الذكي",
                            tint = ObsidianInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text("تحليل السعر الذكي", style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
                        Text("تقدير مدعوم بـ Gemini AI", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = SlateMuted)
                }
            }

            when (state) {
                FareAdviceUiState.Idle, FareAdviceUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = ObsidianInk, strokeWidth = 3.dp)
                        Text(
                            text = "جاري تحليل المسافة والوقت واقتراح أفضل أجرة...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
                is FareAdviceUiState.Error -> {
                    Surface(
                        color = DropoffCoralSoft,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DropoffCoral
                            )
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DropoffCoral),
                                modifier = Modifier.testTag("fare_advice_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = DropoffCoral, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إعادة المحاولة", color = DropoffCoral)
                            }
                        }
                    }
                }
                is FareAdviceUiState.Success -> {
                    val advice = state.advice
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ObsidianInk,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("الأجرة الموصى بها", style = MaterialTheme.typography.labelMedium, color = PureWhite.copy(alpha = 0.72f))
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${advice.recommendedFare} ج.م",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = ElectricLime,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Surface(
                                color = ElectricLime,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = advice.fairnessLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnElectricLime,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("احتمالية قبول السائقين سريعاً", style = MaterialTheme.typography.labelMedium, color = ObsidianInk)
                            Text("${advice.acceptanceChancePercent}%", style = MaterialTheme.typography.labelMedium, color = EmeraldDark)
                        }
                        LinearProgressIndicator(
                            progress = { (advice.acceptanceChancePercent / 100f).coerceIn(0f, 1f) },
                            color = EmeraldRoute,
                            trackColor = EmeraldSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = advice.tipAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ObsidianInk,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.4f)
                                .height(50.dp)
                        ) {
                            Text("الإبقاء ($currentOffer)", color = ObsidianInk, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = {
                                onApplyRecommendedFare(advice.recommendedFare)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricLime,
                                contentColor = OnElectricLime
                            ),
                            modifier = Modifier
                                .weight(0.6f)
                                .height(50.dp)
                                .testTag("apply_ai_fare_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تطبيق ${advice.recommendedFare} ج.م", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasarAssistantSheet(
    messages: List<AssistantMessage>,
    uiState: AssistantUiState,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember {
        listOf(
            "هل الأجرة المقترحة عادلة؟",
            "كيف أتفادى الزحام في هذا المسار؟",
            "اكتب ملاحظة واضحة للسائق",
            "نصائح أمان أثناء الرحلة"
        )
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ObsidianInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "مساعد مسار",
                            tint = ElectricLime,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text("مساعد مسار الذكي", style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
                        Text("إجابات فورية مدعومة بـ Gemini AI", style = MaterialTheme.typography.labelSmall, color = EmeraldDark)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = SlateMuted)
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickPrompts) { prompt ->
                    Surface(
                        onClick = { onSendMessage(prompt) },
                        shape = RoundedCornerShape(12.dp),
                        color = ElectricLimeContainer,
                        border = BorderStroke(1.dp, ElectricLime)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.Start else Arrangement.End
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (msg.isUser) ObsidianInk else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) PureWhite else ObsidianInk,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                if (uiState is AssistantUiState.Loading && messages.lastOrNull()?.isUser == true) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianInk)
                            Spacer(Modifier.width(8.dp))
                            Text("يكتب المساعد...", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                    }
                }
            }

            if (uiState is AssistantUiState.Error) {
                Surface(
                    color = DropoffCoralSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.message,
                        color = DropoffCoral,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    placeholder = { Text("اسأل مساعد مسار...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_assistant_input")
                )
                IconButton(
                    onClick = {
                        val text = input
                        if (text.isNotBlank()) {
                            input = ""
                            onSendMessage(text)
                        }
                    },
                    enabled = input.isNotBlank() && uiState !is AssistantUiState.Loading,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (input.isNotBlank()) ElectricLime else SlateDivider)
                        .testTag("ai_assistant_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = ObsidianInk
                    )
                }
            }
        }
    }
}
