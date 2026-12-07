package com.wisenhance.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wisenhance.app.Mode
import com.wisenhance.app.UiState
import com.wisenhance.app.core.cloudModel
import com.wisenhance.app.core.deviceModel

@Composable
fun SettingsScreen(
    state: UiState,
    onToken: () -> Unit,
    onMode: (Mode) -> Unit,
    onDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = Ios.palette
    Column(modifier.fillMaxSize().background(p.background)) {
        IosLargeTitleScaffold(title = "Settings") {
            item {
                IosSection(
                    header = "Cloud",
                    footer = "Cloud runs are billed by Replicate to your own account.",
                ) {
                    IosRow(
                        title = "Replicate token",
                        subtitle = if (state.token.isBlank()) "Not set" else "••••••••" + state.token.takeLast(4),
                        icon = IosIcons.Key,
                        showChevron = true,
                        onClick = onToken,
                    )
                    IosDivider()
                    IosRow(
                        title = "Cloud model",
                        subtitle = cloudModel(state.cloudModelId).name,
                        icon = IosIcons.Cloud,
                    )
                    IosDivider()
                    IosRow(
                        title = "Use cloud by default",
                        subtitle = "Sends the photo to Replicate",
                        icon = IosIcons.Bolt,
                        trailing = {
                            IosSwitch(
                                checked = state.mode == Mode.Cloud,
                                onCheckedChange = { onMode(if (it) Mode.Cloud else Mode.Device) },
                            )
                        },
                    )
                }
            }

            item {
                IosSection(header = "Device engine") {
                    IosRow(
                        title = "Real-ESRGAN · ncnn",
                        subtitle = if (state.engineReady) "Native library loaded" else "Native library unavailable",
                        icon = IosIcons.Sparkle,
                        iconTint = if (state.engineReady) p.green else p.red,
                    )
                    IosDivider()
                    IosRow(
                        title = "Vulkan GPUs",
                        subtitle = if (state.gpuCount > 0) "${state.gpuCount} available" else "None detected",
                        icon = IosIcons.Bolt,
                        iconTint = if (state.gpuCount > 0) p.orange else p.secondaryLabel,
                    )
                    IosDivider()
                    IosRow(
                        title = "Default model",
                        subtitle = deviceModel(state.deviceModelId).name,
                        icon = IosIcons.Sliders,
                    )
                }
            }

            item {
                IosSection(header = "Storage") {
                    IosRow(
                        title = "Save location",
                        subtitle = "Pictures/Wisenhance",
                        icon = IosIcons.Save,
                    )
                    IosDivider()
                    IosRow(
                        title = "Diagnostics",
                        subtitle = "wisenhance.log",
                        icon = IosIcons.Info,
                        showChevron = true,
                        onClick = onDiagnostics,
                    )
                }
            }

            item {
                IosSection(header = "About") {
                    IosRow(
                        title = "Version",
                        trailing = {
                            Text(
                                text = "1.0 (1)",
                                style = IosText.Body,
                                color = p.secondaryLabel,
                            )
                        },
                    )
                    IosDivider()
                    IosRow(
                        title = "Engine",
                        trailing = {
                            Text(
                                text = "ncnn + Real-ESRGAN",
                                style = IosText.Body,
                                color = p.secondaryLabel,
                            )
                        },
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.indigo.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = IosIcons.Sparkle,
                            contentDescription = null,
                            tint = p.indigo,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Wisenhance",
                        style = IosText.Subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = p.label,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "A calm front end for Real-ESRGAN.",
                        style = IosText.Footnote,
                        color = p.secondaryLabel,
                    )
                }
            }
        }
    }
}
