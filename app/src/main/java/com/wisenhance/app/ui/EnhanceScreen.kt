package com.wisenhance.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wisenhance.app.Mode
import com.wisenhance.app.UiState
import com.wisenhance.app.core.DeviceModel
import com.wisenhance.app.core.OutputResolution
import com.wisenhance.app.core.cloudModel
import kotlin.math.roundToInt

@Composable
fun EnhanceScreen(
    state: UiState,
    onPick: () -> Unit,
    onEnhance: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onNew: () -> Unit,
    onMode: (Mode) -> Unit,
    onDeviceModel: (String) -> Unit,
    onCloudModel: (String) -> Unit,
    onCloudScale: (Int) -> Unit,
    onToken: () -> Unit,
    onCustomOutput: (Boolean, String) -> Unit,
    onFormat: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = Ios.palette
    var zoomOpen by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(p.background)) {
        Box(Modifier.weight(1f)) {
            IosLargeTitleScaffold(title = "Enhance") {
                item { PhotoCard(state.sourcePreview, onPick) }

                val result = state.resultPreview
                val source = state.sourcePreview
                if (result != null && source != null) {
                    item {
                        IosSection(header = "Result") {
                            Box(Modifier.padding(12.dp)) {
                                CompareCard(
                                    before = source,
                                    after = result,
                                    sizeLabel = state.result?.let { "${it.width} × ${it.height} px" },
                                    onOpen = { zoomOpen = true },
                                )
                            }
                        }
                    }
                }

                item {
                    IosSection(
                        header = "Engine",
                        footer = when (state.mode) {
                            Mode.Device -> "Runs fully on this phone. No upload, no token."
                            Mode.Cloud -> "Cloud runs use your own Replicate token and credit."
                        },
                    ) {
                        Box(Modifier.padding(12.dp)) {
                            IosSegmented(
                                options = listOf("On device", "Cloud"),
                                selected = if (state.mode == Mode.Device) 0 else 1,
                                onSelect = { index ->
                                    onMode(if (index == 0) Mode.Device else Mode.Cloud)
                                },
                            )
                        }
                    }
                }

                item {
                    when (state.mode) {
                        Mode.Device -> DeviceModels(state, onDeviceModel)
                        Mode.Cloud -> CloudPanel(state, onCloudModel, onCloudScale, onToken)
                    }
                }

                item {
                    OutputSizeSection(
                        enabled = state.customOutputEnabled,
                        size = state.customOutputSize,
                        format = state.saveFormat,
                        onChange = onCustomOutput,
                        onFormat = onFormat,
                    )
                }

                item { Spacer(Modifier.height(6.dp)) }
            }
        }
        ActionBar(
            state = state,
            onEnhance = onEnhance,
            onSave = onSave,
            onShare = onShare,
            onNew = onNew,
            onCancel = onCancel,
        )

        val fullSource = state.sourcePreview
        val fullResult = state.resultPreview
        if (zoomOpen && fullSource != null && fullResult != null) {
            ZoomViewer(
                before = fullSource,
                after = fullResult,
                sizeLabel = state.result?.let { "${it.width} × ${it.height} px" }.orEmpty(),
                onClose = { zoomOpen = false },
            )
        }
    }
}

@Composable
private fun PhotoCard(source: Bitmap?, onPick: () -> Unit) {
    val p = Ios.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.card)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onPick,
                ),
        ) {
            if (source == null) {
                Column(
                    modifier = Modifier.fillMaxWidth().height(196.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(p.blue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = IosIcons.Photo,
                            contentDescription = null,
                            tint = p.blue,
                            modifier = Modifier.size(27.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Choose a photo", style = IosText.Headline, color = p.label)
                    Spacer(Modifier.height(3.dp))
                    Text("JPEG, PNG or WebP", style = IosText.Footnote, color = p.secondaryLabel)
                }
            } else {
                val bitmap: Bitmap = source
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
                    val height = (maxWidth / ratio).coerceAtMost(340.dp)
                    Box(Modifier.fillMaxWidth().height(height)) {
                        Image(
                            bitmap = image,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.Black.copy(alpha = 0.42f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "Change",
                                style = IosText.Footnote.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceModels(state: UiState, onSelect: (String) -> Unit) {
    IosSection(
        header = "Model",
        footer = "Runs in 512 px tiles, so a large photo keeps its real detail instead of " +
            "being shrunk first. Output is capped at 8192 px on the long edge.",
    ) {
        state.deviceModels.forEachIndexed { index, model ->
            ModelRow(
                model = model,
                selected = model.id == state.deviceModelId,
                onClick = { onSelect(model.id) },
            )
            if (index != state.deviceModels.lastIndex) IosDivider()
        }
    }
}

@Composable
private fun ModelRow(model: DeviceModel, selected: Boolean, onClick: () -> Unit) {
    val p = Ios.palette
    IosRow(
        title = model.name,
        subtitle = model.detail,
        onClick = onClick,
        trailing = {
            if (selected) {
                Icon(
                    imageVector = IosIcons.Check,
                    contentDescription = "Selected",
                    tint = p.blue,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    )
}

@Composable
private fun CloudPanel(
    state: UiState,
    onCloudModel: (String) -> Unit,
    onCloudScale: (Int) -> Unit,
    onToken: () -> Unit,
) {
    val p = Ios.palette
    val model = cloudModel(state.cloudModelId)

    IosSection(
        header = "Cloud account",
        footer = "Create a token at replicate.com/account/api-tokens.",
    ) {
        IosRow(
            title = if (state.token.isBlank()) "Add Replicate token" else "Replicate token",
            subtitle = if (state.token.isBlank()) {
                "Required for cloud mode"
            } else {
                "••••••••" + state.token.takeLast(4)
            },
            icon = IosIcons.Key,
            titleColor = if (state.token.isBlank()) p.blue else null,
            showChevron = true,
            onClick = onToken,
        )
    }

    IosSection(header = "Cloud model") {
        state.cloudModels.forEachIndexed { index, cloud ->
            IosRow(
                title = cloud.name,
                subtitle = cloud.detail,
                onClick = { onCloudModel(cloud.id) },
                trailing = {
                    if (cloud.id == state.cloudModelId) {
                        Icon(
                            imageVector = IosIcons.Check,
                            contentDescription = "Selected",
                            tint = p.blue,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )
            if (index != state.cloudModels.lastIndex) IosDivider()
        }
    }

    if (model.scales.size > 1) {
        IosSection(header = "Scale") {
            Box(Modifier.padding(12.dp)) {
                IosSegmented(
                    options = model.scales.map { "×$it" },
                    selected = model.scales.indexOf(state.cloudScale).coerceAtLeast(0),
                    onSelect = { index -> onCloudScale(model.scales[index]) },
                )
            }
        }
    }
}

@Composable
private fun OutputSizeSection(
    enabled: Boolean,
    size: String,
    format: String,
    onChange: (Boolean, String) -> Unit,
    onFormat: (String) -> Unit,
) {
    val p = Ios.palette
    var draft by remember { mutableStateOf(size) }
    val parsed = OutputResolution.parse(draft)
    val footer = when {
        !enabled -> "The model decides the output size. Turn this on to pin the finished image."
        parsed != null -> "The finished image is resized to ${parsed.width} × ${parsed.height}."
        draft.isBlank() -> "Enter a size like 4096 × 4096."
        else -> "That is not a readable size — the model output is kept untouched."
    }

    IosSection(header = "Output", footer = footer) {
        IosRow(
            title = "Custom size",
            subtitle = "Resize after enhancing",
            onClick = { onChange(!enabled, draft) },
            trailing = {
                IosSwitch(checked = enabled, onCheckedChange = { onChange(it, draft) })
            },
        )
        if (enabled) {
            IosDivider()
            Box(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        onChange(true, it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = {
                        Text("4096 × 4096", style = IosText.Body, color = p.tertiaryLabel)
                    },
                    textStyle = IosText.Body.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = p.fill,
                        unfocusedContainerColor = p.fill,
                        focusedBorderColor = p.blue,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = p.blue,
                        focusedTextColor = p.label,
                        unfocusedTextColor = p.label,
                    ),
                )
            }
        }
        IosDivider()
        IosRow(
            title = "File format",
            subtitle = if (format == "jpg") "JPEG · smaller files" else "PNG · lossless",
            trailing = {
                Box(Modifier.width(148.dp)) {
                    IosSegmented(
                        options = listOf("PNG", "JPEG"),
                        selected = if (format == "jpg") 1 else 0,
                        onSelect = { index -> onFormat(if (index == 0) "png" else "jpg") },
                    )
                }
            },
        )
    }
}

@Composable
private fun ActionBar(
    state: UiState,
    onEnhance: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onNew: () -> Unit,
    onCancel: () -> Unit,
) {
    val p = Ios.palette
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.background)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        when {
            state.saving -> {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = IosIcons.Save,
                            contentDescription = null,
                            tint = p.blue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = state.status.ifBlank { "Saving…" },
                            style = IosText.Footnote,
                            color = p.secondaryLabel,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    IosProgressBar(0f)
                }
            }

            state.result != null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        text = "Save",
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                        kind = IosButtonKind.Filled,
                        icon = IosIcons.Save,
                    )
                    IosButton(
                        text = "Share",
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                        kind = IosButtonKind.Tinted,
                        icon = IosIcons.Share,
                    )
                    IosButton(
                        text = "New",
                        onClick = onNew,
                        modifier = Modifier.weight(1f),
                        kind = IosButtonKind.Tinted,
                        icon = IosIcons.Reset,
                    )
                }
            }

            state.busy -> {
                val percent = (state.progress.coerceIn(0f, 1f) * 100f).roundToInt()
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = IosIcons.Sparkle,
                            contentDescription = null,
                            tint = p.blue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = state.status.ifBlank { "Enhancing…" },
                            style = IosText.Footnote,
                            color = p.secondaryLabel,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Text(
                            text = "$percent%",
                            style = IosText.Headline.copy(fontFeatureSettings = "tnum"),
                            color = p.label,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    IosProgressBar(state.progress)
                    Spacer(Modifier.height(12.dp))
                    IosButton(
                        text = "Cancel",
                        onClick = onCancel,
                        kind = IosButtonKind.Tinted,
                        icon = IosIcons.Xmark,
                    )
                }
            }

            else -> {
                IosButton(
                    text = "Enhance",
                    onClick = onEnhance,
                    enabled = state.source != null,
                    icon = IosIcons.Sparkle,
                )
            }
        }
    }
}
