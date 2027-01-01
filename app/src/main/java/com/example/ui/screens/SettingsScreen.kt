package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.DateTimeUtils
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.example.ui.components.StyledCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    userEmail: String,
    userName: String,
    userPhotoUrl: String?,
    preferences: UserPreferences,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onUpdatePreferences: (UserPreferences) -> Unit,
    onReloadSampleData: () -> Unit,
    onSignOut: () -> Unit,
) {
    var goalMinutes by remember(preferences.dailyGoalMinutes) { mutableFloatStateOf(preferences.dailyGoalMinutes.toFloat()) }
    var startHour by remember(preferences.workDayStartMin) { mutableFloatStateOf((preferences.workDayStartMin / 60f)) }
    var endHour by remember(preferences.workDayEndMin) { mutableFloatStateOf((preferences.workDayEndMin / 60f)) }
    val semantics = MyDayColors.semantic

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Profile Card
        item {
            StyledCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = userPhotoUrl,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = (userName.firstOrNull() ?: userEmail.firstOrNull() ?: 'M').uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName.ifBlank { "MyDay Member" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = userEmail.ifBlank { "Signed in with Google" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Cloud sync active • Isolated to your account",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantics.success,
                        )
                    }
                }
            }
        }

        // Theme Mode
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DarkMode, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = currentThemeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }

        // Focus Goal & Day Window
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Schedule & Goals", style = MaterialTheme.typography.titleMedium)
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Daily focus goal", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                DateTimeUtils.formatDuration(goalMinutes.roundToInt()),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Slider(
                            value = goalMinutes,
                            onValueChange = { goalMinutes = it },
                            onValueChangeFinished = {
                                onUpdatePreferences(preferences.copy(dailyGoalMinutes = goalMinutes.roundToInt()))
                            },
                            valueRange = 120f..720f,
                            steps = 19,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Timeline start hour", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                DateTimeUtils.formatMinutesOfDay(startHour.roundToInt() * 60),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = MonoFontFamily,
                            )
                        }
                        Slider(
                            value = startHour,
                            onValueChange = { startHour = it.coerceAtMost(endHour - 2f) },
                            onValueChangeFinished = {
                                onUpdatePreferences(preferences.copy(workDayStartMin = startHour.roundToInt() * 60))
                            },
                            valueRange = 4f..11f,
                            steps = 6,
                        )
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Timeline end hour", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                DateTimeUtils.formatMinutesOfDay(endHour.roundToInt() * 60),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = MonoFontFamily,
                            )
                        }
                        Slider(
                            value = endHour,
                            onValueChange = { endHour = it.coerceAtLeast(startHour + 2f) },
                            onValueChangeFinished = {
                                onUpdatePreferences(preferences.copy(workDayEndMin = endHour.roundToInt() * 60))
                            },
                            valueRange = 16f..24f,
                            steps = 7,
                        )
                    }
                }
            }
        }

        // Reminders
        item {
            StyledCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Task Reminders", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Highlight upcoming reminder offsets on your schedule",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = preferences.remindersEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePreferences(preferences.copy(remindersEnabled = enabled))
                        },
                    )
                }
            }
        }

        // Sample Data & Sign Out
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReloadSampleData,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reload Sample Demonstration Data")
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantics.danger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
