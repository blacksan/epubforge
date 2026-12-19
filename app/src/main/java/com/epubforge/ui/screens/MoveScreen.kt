package com.epubforge.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.epubforge.transfer.ReceiveState
import com.epubforge.transfer.ReceiveViewModel
import com.epubforge.transfer.SendState
import com.epubforge.transfer.SendViewModel
import com.epubforge.ui.Fmt
import com.epubforge.ui.designsystem.component.AppCard
import com.epubforge.ui.designsystem.component.LoadingSpinner
import com.epubforge.ui.designsystem.component.TintedIcon
import com.epubforge.ui.designsystem.icon.ForgeIcons
import com.epubforge.ui.designsystem.theme.AppTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

private const val MODE_CHOOSE = "choose"
private const val MODE_SEND = "send"
private const val MODE_RECEIVE = "receive"

/**
 * Move to a new phone. The old phone shows a QR code ("Send"); the new one scans it ("Receive") and gets the library,
 * settings and sync logins over the local network. [startReceive] opens straight on the receiving side; [payload] is a
 * code that arrived as a link (from a camera app) and is handled as if it had been scanned.
 */
@Composable
fun MoveScreen(
    startReceive: Boolean,
    payload: String?,
    onPayloadConsumed: () -> Unit,
    onBack: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val send: SendViewModel = viewModel()
    val receive: ReceiveViewModel = viewModel()
    var mode by rememberSaveable { mutableStateOf(if (startReceive) MODE_RECEIVE else MODE_CHOOSE) }

    LaunchedEffect(payload) {
        if (payload != null) {
            mode = MODE_RECEIVE
            receive.onCode(payload)
            onPayloadConsumed()
        }
    }

    fun backToChoice() {
        if (mode == MODE_SEND) send.stop()
        if (mode == MODE_RECEIVE) receive.reset()
        mode = MODE_CHOOSE
    }
    BackHandler(enabled = mode != MODE_CHOOSE) { backToChoice() }

    SubScreen("Move to a new phone", onBack = { if (mode == MODE_CHOOSE) onBack() else backToChoice() }) { mod ->
        Column(mod.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (mode) {
                MODE_SEND -> SendPane(send, onDone = ::backToChoice)
                MODE_RECEIVE -> ReceivePane(receive, onOpenLibrary)
                else -> ChoosePane(
                    onSend = { mode = MODE_SEND },
                    onReceive = { mode = MODE_RECEIVE },
                )
            }
        }
    }
}

@Composable
private fun ChoosePane(onSend: () -> Unit, onReceive: () -> Unit) {
    Text(
        "Copy your library, downloaded chapters, settings and sync logins to another phone. " +
            "Both phones need to be on the same Wi-Fi, or one can share its hotspot with the other.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
    ChoiceCard(ForgeIcons.Share, "Send from this phone", "Show a QR code for the new phone to scan.", onSend)
    ChoiceCard(ForgeIcons.Import, "Receive on this phone", "Scan the QR code shown on your old phone.", onReceive)
}

@Composable
private fun ChoiceCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TintedIcon(icon, MaterialTheme.colorScheme.primary, size = 56.dp, iconSize = 30.dp)
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- sending

@Composable
private fun SendPane(vm: SendViewModel, onDone: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Only a fresh screen starts a session: after rotation the state is already Waiting, Done or Failed.
    LaunchedEffect(Unit) { if (vm.state.value is SendState.Idle) vm.start() }
    when (val s = state) {
        SendState.Idle, SendState.Preparing -> Status("Getting ready…", busy = true)
        SendState.NoNetwork -> {
            Status("Connect both phones to the same Wi-Fi, or turn on this phone's hotspot and join it from the new phone")
            Button(onClick = { vm.start() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
        }
        is SendState.Waiting -> {
            KeepScreenOn()
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    QrCode(s.uri)
                    if (s.retryNote) Text("The other phone disconnected. Scan the code again.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Text(
                        "On the new phone: open EpubForge → Backup and sync → Move to a new phone → Receive",
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    )
                    Text(
                        "This phone: ${s.addresses.joinToString(", ") { "$it:${s.port}" }}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    OutlinedButton(onClick = { vm.stop(); onDone() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop") }
                }
            }
        }
        is SendState.Sending -> {
            KeepScreenOn()
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Sending to the new phone", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(Fmt.size(s.bytes) + " sent. Keep both phones on and close together.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { vm.stop(); onDone() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop") }
                }
            }
        }
        is SendState.Done -> {
            DoneCard("Everything was sent", "${Fmt.size(s.bytes)} copied to the new phone.")
            Button(onClick = { vm.stop(); onDone() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
        }
        is SendState.Failed -> {
            Status(s.message, error = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.start() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show a new code") }
                OutlinedButton(onClick = { vm.stop(); onDone() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        }
    }
}

/** The code is drawn black on white whatever the theme: scanners need that contrast. */
@Composable
private fun QrCode(text: String) {
    val bitmap = remember(text) { qrBitmap(text) }
    Image(
        bitmap = bitmap,
        contentDescription = "QR code to scan on the new phone",
        filterQuality = FilterQuality.None,
        modifier = Modifier.size(260.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(6.dp),
    )
}

private fun qrBitmap(text: String): ImageBitmap {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
    val scale = 8
    val w = matrix.width * scale
    val h = matrix.height * scale
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val row = y / scale
        for (x in 0 until w) {
            pixels[y * w + x] = if (matrix.get(x / scale, row)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    return bmp.asImageBitmap()
}

// ---------------------------------------------------------------- receiving

@Composable
private fun ReceivePane(vm: ReceiveViewModel, onOpenLibrary: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents
        if (text != null) vm.onCode(text)
    }
    val scan = {
        scanner.launch(
            ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("Point the camera at the code on your old phone")
                setBeepEnabled(false)
                setOrientationLocked(false)
            },
        )
    }

    when (val s = state) {
        ReceiveState.Idle -> {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Receive on this phone", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "On your old phone open EpubForge → Backup and sync → Move to a new phone → Send from this phone. Then scan the code it shows.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { scan() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Scan QR code") }
                }
            }
        }
        is ReceiveState.Confirm -> {
            Status("Waiting for your answer…", busy = true)
            AlertDialog(
                onDismissRequest = { vm.reset() },
                title = { Text("Copy everything?") },
                text = { Text("Copy everything from ${s.device}? Stories already on this phone are kept and merged.") },
                confirmButton = { TextButton(onClick = { vm.confirm() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Import") } },
                dismissButton = { TextButton(onClick = { vm.reset() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
            )
        }
        is ReceiveState.Connecting -> {
            KeepScreenOn()
            Status("Connecting to ${s.device}…", busy = true)
        }
        is ReceiveState.Receiving -> {
            KeepScreenOn()
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Receiving from ${s.device}", style = MaterialTheme.typography.titleMedium)
                    if (s.total > 0) {
                        val f = (s.bytes.toFloat() / s.total).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                        Text("${Fmt.size(s.bytes)} of ${Fmt.size(s.total)} (${(f * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("${Fmt.size(s.bytes)} received", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { vm.reset() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                }
            }
        }
        is ReceiveState.Applying -> {
            KeepScreenOn()
            Status("Setting up your library…", busy = true)
        }
        is ReceiveState.Done -> {
            DoneCard(
                "Moved ${s.stories} ${if (s.stories == 1) "story" else "stories"} from ${s.device}",
                "Your settings and sync login came along too.",
            )
            Button(onClick = { vm.reset(); onOpenLibrary() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Go to library") }
        }
        is ReceiveState.Failed -> {
            Status(s.message, error = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.reset(); scan() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Scan again") }
                OutlinedButton(onClick = { vm.reset() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        }
    }
}

// ---------------------------------------------------------------- shared bits

@Composable
private fun Status(text: String, busy: Boolean = false, error: Boolean = false) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (busy) LoadingSpinner(Modifier.size(32.dp))
            Text(
                text, style = MaterialTheme.typography.bodyMedium,
                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DoneCard(title: String, text: String) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TintedIcon(ForgeIcons.Check, AppTheme.extended.success)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Keeps the screen awake while the code is shown or a transfer runs. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
