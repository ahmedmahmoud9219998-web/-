package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.UserMode
import com.example.data.UserProfile
import com.example.ui.theme.AmberStar
import com.example.ui.theme.DropoffCoral
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MistBackground
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.OnElectricLime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SlateMuted

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    userEmail: String?,
    completedTripsCount: Int,
    onSaveProfile: (String, String?, UserMode, String?, String?) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone ?: "") }
    var selectedMode by remember(profile?.preferredMode) { mutableStateOf(profile?.mode ?: UserMode.PASSENGER) }
    var vehicleModel by remember(profile?.vehicleModel) { mutableStateOf(profile?.vehicleModel ?: "") }
    var vehiclePlate by remember(profile?.vehiclePlate) { mutableStateOf(profile?.vehiclePlate ?: "") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MistBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("حسابي", style = MaterialTheme.typography.headlineLarge, color = ObsidianInk)

        // Hero Identity Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianInk,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(ElectricLime),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = ObsidianInk, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { "مستخدم مسار" } ?: "مستخدم مسار",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.7f))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = AmberStar, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${profile?.rating ?: 4.9}", style = MaterialTheme.typography.labelMedium, color = ElectricLime)
                        }
                        Text("• $completedTripsCount رحلة مكتملة", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.8f))
                    }
                }
            }
        }

        // Mode Switcher Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, SlateDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الوضع الافتراضي للتطبيق", style = MaterialTheme.typography.titleSmall, color = ObsidianInk)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UserMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Surface(
                            onClick = { selectedMode = mode },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ElectricLime else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (active) ObsidianInk else SlateDivider),
                            modifier = Modifier.weight(1f).testTag("profile_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (mode == UserMode.DRIVER) Icons.Rounded.DirectionsCar else Icons.Rounded.Person,
                                    contentDescription = mode.labelAr,
                                    tint = ObsidianInk,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "وضع ${mode.labelAr}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ObsidianInk,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Editable Profile Fields
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, SlateDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("البيانات الشخصية وبيانات المركبة", style = MaterialTheme.typography.titleSmall, color = ObsidianInk)
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("الاسم المعروض") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(32) },
                    label = { Text("رقم الهاتف (خاص بك فقط)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vehicleModel,
                    onValueChange = { vehicleModel = it.take(80) },
                    label = { Text("نوع السيارة (لوضع السائق)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vehiclePlate,
                    onValueChange = { vehiclePlate = it.take(30) },
                    label = { Text("رقم اللوحة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveProfile(displayName, phone, selectedMode, vehicleModel, vehiclePlate) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnElectricLime),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ التعديلات", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DropoffCoral),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = DropoffCoral)
            Spacer(Modifier.width(8.dp))
            Text("تسجيل الخروج", color = DropoffCoral, style = MaterialTheme.typography.labelLarge)
        }
    }
}
