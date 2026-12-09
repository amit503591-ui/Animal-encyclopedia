package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppPreferencesState
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusEndangered
import com.example.ui.theme.StatusLeastConcern
import com.example.ui.theme.StatusNearThreatened
import com.example.ui.theme.StatusVulnerable
import com.example.util.AppStrings
import com.example.util.Localization

fun speciesDrawableRes(imageKey: String): Int = when (imageKey) {
    "mammal" -> R.drawable.img_species_mammal_1796820463673
    "bird" -> R.drawable.img_species_bird_1796820463879
    "wilderness" -> R.drawable.img_species_wilderness_1796820464495
    else -> R.drawable.img_hero_expedition_1796820460919
}

fun conservationColor(code: String): Color = when (code) {
    "CR" -> StatusCritical
    "EN" -> StatusEndangered
    "VU" -> StatusVulnerable
    "NT" -> StatusNearThreatened
    else -> StatusLeastConcern
}

@Composable
fun SpeciesImage(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = speciesDrawableRes(imageKey)),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun ConservationBadge(
    statusCode: String,
    modifier: Modifier = Modifier
) {
    val accent = conservationColor(statusCode)
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusCode,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ConnectivityStatusBar(
    isOnline: Boolean,
    isGuest: Boolean,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    strings: AppStrings,
    onSyncNow: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isGuest -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f)
        isOnline -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = when {
        isGuest -> MaterialTheme.colorScheme.onTertiaryContainer
        isOnline -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (isOnline && !isGuest) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = if (isGuest) "Guest Mode" else if (isOnline) strings.onlineBadge else strings.offlineBadge,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = when {
                            isGuest -> "GUEST MODE · Local & AI active${if (pendingSyncCount > 0) " ($pendingSyncCount local logs)" else ""}"
                            isOnline -> "${strings.onlineBadge} · ${if (pendingSyncCount > 0) "$pendingSyncCount pending sync" else "Cloud synced"}"
                            else -> "${strings.offlineBadge} · ${strings.offlineFieldGuideNote}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = fg
                    )
                }
            }
            if (isGuest) {
                TextButton(
                    onClick = onSignInClick,
                    modifier = Modifier.testTag("guest_banner_signin_button")
                ) {
                    Text("Sign In")
                }
            } else if (pendingSyncCount > 0 && isOnline) {
                TextButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("sync_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = strings.syncNow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isSyncing) "..." else strings.syncNow)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsBottomSheet(
    prefs: AppPreferencesState,
    strings: AppStrings,
    isGuest: Boolean,
    userEmail: String?,
    onSetDarkMode: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetOfflineMode: (Boolean) -> Unit,
    onSetRareAlerts: (Boolean) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Field Research Settings",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (isGuest) "Guest Researcher (Local Storage Only)" else (userEmail ?: "Signed in with Google"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // Day / Light, Night / Dark & Red-Light Nocturnal Night-Vision Mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when (prefs.darkMode) {
                            "light" -> Icons.Default.LightMode
                            "red_night" -> Icons.Default.RemoveRedEye
                            else -> Icons.Default.DarkMode
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Day / Night & Nocturnal Vision", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "Red Night Vision removes blue & green wavelengths to preserve scotopic vision during owl, reptile & nocturnal mammal surveys.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "light" to "Light / Day",
                        "dark" to "Dark / Night",
                        "red_night" to "Red Night Vision",
                        "system" to "System"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = prefs.darkMode == key,
                            onClick = { onSetDarkMode(key) },
                            leadingIcon = when (key) {
                                "light" -> ({ Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) })
                                "dark" -> ({ Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) })
                                "red_night" -> ({ Icon(Icons.Default.RemoveRedEye, contentDescription = null, modifier = Modifier.size(16.dp)) })
                                else -> null
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("theme_chip_$key")
                        )
                    }
                }
            }

            // Multilingual Support
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Localization.supportedLanguages.forEach { (code, name) ->
                        FilterChip(
                            selected = prefs.language == code,
                            onClick = { onSetLanguage(code) },
                            label = { Text(name) },
                            modifier = Modifier.testTag("lang_chip_$code")
                        )
                    }
                }
            }

            // Offline Field Mode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.offlineModeToggle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Save battery & queue logs locally until you reconnect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = prefs.offlineMode,
                    onCheckedChange = onSetOfflineMode,
                    modifier = Modifier.testTag("offline_mode_switch")
                )
            }

            // Rare Species Alerts
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(strings.rareAlertsToggle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Notify on CR/EN wildlife community alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = prefs.rareAlertsEnabled,
                    onCheckedChange = onSetRareAlerts,
                    modifier = Modifier.testTag("rare_alerts_switch")
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isGuest) {
                    Button(
                        onClick = onSignInWithGoogle,
                        modifier = Modifier.testTag("settings_google_signin_button")
                    ) {
                        Text("Sign in with Google")
                    }
                } else {
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.signOut, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.signOut)
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        }
    }
}
