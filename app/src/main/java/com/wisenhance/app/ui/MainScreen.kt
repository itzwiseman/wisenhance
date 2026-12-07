package com.wisenhance.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wisenhance.app.MainViewModel
import com.wisenhance.app.Mode
import com.wisenhance.app.core.CrashLog
import java.io.File

@Composable
fun WisenhanceApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showToken by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.setImage(uri)
    }

    val pick = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // Share sheet is a one-shot event: fire it, then clear the request.
    LaunchedEffect(state.shareRequest) {
        val uri = state.shareRequest ?: return@LaunchedEffect
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (state.saveFormat == "jpg") "image/jpeg" else "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share enhanced image"))
        viewModel.consumeShare()
    }

    // A tiled run can take minutes; the screen sleeping mid-run throttles it.
    val view = LocalView.current
    DisposableEffect(state.busy) {
        view.keepScreenOn = state.busy
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
        viewModel.dismissNotice()
    }

    Column(Modifier.fillMaxSize().background(Ios.palette.background)) {
        Box(Modifier.weight(1f)) {
            when (state.tab) {
                0 -> EnhanceScreen(
                    state = state,
                    onPick = pick,
                    onEnhance = viewModel::enhance,
                    onSave = viewModel::saveResult,
                    onShare = viewModel::shareResult,
                    onNew = viewModel::clearPhoto,
                    onMode = viewModel::setMode,
                    onDeviceModel = viewModel::selectDeviceModel,
                    onCloudModel = viewModel::selectCloudModel,
                    onCloudScale = viewModel::setCloudScale,
                    onToken = { showToken = true },
                    onCustomOutput = viewModel::setCustomOutput,
                    onFormat = viewModel::setSaveFormat,
                    onCancel = viewModel::cancelEnhance,
                )

                else -> SettingsScreen(
                    state = state,
                    onToken = { showToken = true },
                    onMode = viewModel::setMode,
                    onDiagnostics = { showDiagnostics = true },
                )
            }
        }
        IosTabBar(
            tabs = listOf(
                IosTab("Enhance", IosIcons.Sparkle),
                IosTab("Settings", IosIcons.Sliders),
            ),
            selected = state.tab,
            onSelect = viewModel::setTab,
        )
    }

    if (showToken) {
        TokenSheet(
            initial = state.token,
            onDismiss = { showToken = false },
            onSave = { token ->
                viewModel.setToken(token)
                showToken = false
            },
        )
    }

    if (showDiagnostics) {
        DiagnosticsSheet(onDismiss = { showDiagnostics = false })
    }

    val error = state.error
    if (error != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text("Something went wrong", style = IosText.Headline) },
            text = { Text(error, style = IosText.Subhead) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissError) {
                    Text("OK", style = IosText.Headline, color = Ios.palette.blue)
                }
            },
            containerColor = Ios.palette.card,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TokenSheet(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val p = Ios.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf(initial) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.card,
        scrimColor = Color.Black.copy(alpha = 0.32f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = IosIcons.Key,
                    contentDescription = null,
                    tint = p.blue,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text("Replicate token", style = IosText.Title, color = p.label)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Cloud mode runs on Replicate using your own account. Create a token at " +
                    "replicate.com/account/api-tokens and paste it here. It stays on this device.",
                style = IosText.Footnote,
                color = p.secondaryLabel,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                placeholder = { Text("r8_…", style = IosText.Body, color = p.tertiaryLabel) },
                textStyle = IosText.Body.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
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
            Spacer(Modifier.height(16.dp))
            IosButton(
                text = "Save token",
                onClick = { onSave(draft.trim()) },
                enabled = draft.isNotBlank(),
            )
            Spacer(Modifier.height(8.dp))
            IosButton(
                text = "Remove token",
                onClick = { onSave("") },
                kind = IosButtonKind.Plain,
                enabled = initial.isNotBlank(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsSheet(onDismiss: () -> Unit) {
    val p = Ios.palette
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        text = readLog(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.card,
        scrimColor = Color.Black.copy(alpha = 0.32f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = IosIcons.Info,
                    contentDescription = null,
                    tint = p.blue,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text("Diagnostics", style = IosText.Title, color = p.label)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.fill)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                Text(
                    text = text.ifBlank { "Nothing logged yet." },
                    style = IosText.Footnote.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                    color = p.secondaryLabel,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IosButton(
                    text = "Clear",
                    onClick = {
                        CrashLog.file(context).delete()
                        text = ""
                    },
                    modifier = Modifier.weight(1f),
                    kind = IosButtonKind.Tinted,
                    icon = IosIcons.Trash,
                )
                IosButton(
                    text = "Share log",
                    onClick = {
                        shareLog(context, CrashLog.file(context))
                    },
                    modifier = Modifier.weight(1f),
                    kind = IosButtonKind.Filled,
                    icon = IosIcons.Share,
                )
            }
        }
    }
}

private fun readLog(context: Context): String {
    val file = CrashLog.file(context)
    if (!file.exists()) return ""
    return runCatching { file.readText() }.getOrDefault("")
}

private fun shareLog(context: Context, file: File) {
    if (!file.exists() || file.length() == 0L) {
        Toast.makeText(context, "No log to share yet.", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = runCatching {
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }.getOrNull() ?: return

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share diagnostics"))
}
