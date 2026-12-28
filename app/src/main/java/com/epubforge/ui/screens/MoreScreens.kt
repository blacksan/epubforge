package com.epubforge.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.annotation.SuppressLint
import android.app.Activity
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.epubforge.ui.designsystem.component.LoadingSpinner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.epubforge.ui.designsystem.component.AppCard
import com.epubforge.ui.designsystem.component.HidingHeader
import com.epubforge.ui.designsystem.component.rememberHeaderScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.epubforge.ui.designsystem.component.AppLogo
import com.epubforge.ui.designsystem.component.IconRow
import com.epubforge.ui.designsystem.component.PillIconButton
import com.epubforge.ui.designsystem.component.RowGroup
import com.epubforge.ui.designsystem.component.ScreenScaffold
import com.epubforge.ui.designsystem.component.SectionHeader
import com.epubforge.ui.designsystem.component.TintedIcon
import com.epubforge.ui.designsystem.icon.ForgeIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.epubforge.BuildConfig
import com.epubforge.R
import com.epubforge.engine.EngineEvent
import com.epubforge.engine.POPUP_URL
import com.epubforge.engine.W2EBridge
import com.epubforge.engine.W2EWebView
import com.epubforge.net.Http
import com.epubforge.net.NativeProxy
import com.epubforge.sync.SyncProvider
import com.epubforge.ui.BookActions
import com.epubforge.ui.Fmt
import com.epubforge.ui.app
import kotlinx.coroutines.launch

/**
 * Detail screen frame: floating pill header with a back button. By default [content]'s modifier scrolls, keeps clear of
 * the header and hides it on scroll. With [scrolls] false (a page that scrolls by itself, like a WebView) the header stays.
 */
@Composable
internal fun SubScreen(title: String, onBack: () -> Unit, scrolls: Boolean = true, content: @Composable (Modifier) -> Unit) {
    val header = rememberHeaderScroll(pinned = !scrolls)
    Scaffold(
        modifier = Modifier.nestedScroll(header.connection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HidingHeader(header) { DetailTopBar(title, onBack) } },
    ) { padding ->
        // Shrink above the keyboard so a focused field scrolls into view instead of hiding behind it.
        content(
            if (scrolls) Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(padding)
            else Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
        )
    }
}

/**
 * A group of settings rows on one card. Rows inside (ListItem, [SwitchRow], [SliderRow]) take the card tone, so the
 * group reads as one surface.
 */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        MaterialTheme(colorScheme = cs.copy(surface = cs.surfaceContainerLow)) {
            Column(Modifier.padding(vertical = 8.dp), content = content)
        }
    }
}

@Composable
fun MoreScreen(onNavigate: (String) -> Unit, onImport: () -> Unit) {
    val context = LocalContext.current
    val settings by context.app.settings.flow.collectAsStateWithLifecycle()
    val updateState by context.app.updater.state.collectAsStateWithLifecycle()
    ScreenScaffold(topBar = {
        TabTopBar("More") {
            PillIconButton(onClick = { onNavigate("about") }) { Icon(ForgeIcons.About, "About") }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(bottom = 16.dp)) {
            AppCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppLogo(Modifier.size(84.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("EpubForge", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME}" + when (val u = updateState) {
                            is com.epubforge.update.UpdateState.Available -> " · ${u.release.version} available"
                            is com.epubforge.update.UpdateState.UpToDate -> " · up to date"
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SectionHeader("Library")
            RowGroup(
                Modifier.padding(horizontal = 16.dp),
                rows = listOf(
                    {
                        IconRow(
                            ForgeIcons.Sync, "Backup and sync",
                            when {
                                settings.syncProvider != SyncProvider.OFF ->
                                    SyncProvider.name(settings.syncProvider) + " · " + if (settings.lastSync > 0) "synced " + Fmt.relativeDay(settings.lastSync).lowercase() else "not synced yet"
                                settings.autoBackupDays > 0 -> "Automatic backups on"
                                else -> "Backups, WebDAV and Supabase sync"
                            },
                            onClick = { onNavigate("sync") },
                        )
                    },
                    { IconRow(ForgeIcons.Import, "Import a file", "EPUB, MOBI, AZW3, FB2, CBZ, PDF", onClick = onImport) },
                ),
            )
            SectionHeader("App")
            RowGroup(
                Modifier.padding(horizontal = 16.dp),
                rows = listOf(
                    { IconRow(ForgeIcons.Settings, "Settings", "Appearance, request pacing, retries", onClick = { onNavigate("settings") }) },
                    { IconRow(ForgeIcons.Options, "WebToEpub options", "Author notes, images, chapter limits", onClick = { onNavigate("options") }) },
                    { IconRow(ForgeIcons.About, "About", "Updates, versions and licences", onClick = { onNavigate("about") }) },
                ),
            )
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    SectionHeader(text)
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) { { Text(subtitle) } } else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
internal fun SliderRow(title: String, value: Int, range: IntRange, step: Int, label: (Int) -> String, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(label(v.toInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = v,
            onValueChange = { v = it },
            onValueChangeFinished = { onChange((v.toInt() / step) * step) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        )
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val s by app.settings.flow.collectAsStateWithLifecycle()
    var themeDialog by remember { mutableStateOf(false) }
    var clearCookies by remember { mutableStateOf(false) }
    var intervalDialog by remember { mutableStateOf(false) }
    fun update(block: (com.epubforge.data.AppSettings) -> com.epubforge.data.AppSettings) = scope.launch { app.settings.update(block) }

    SubScreen("Settings", onBack) { mod ->
        Column(mod.padding(bottom = 32.dp)) {
            SectionTitle("Appearance")
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(ForgeIcons.Settings, null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text("Theme") },
                    supportingContent = { Text(listOf("Follow system", "Light", "Dark")[s.theme]) },
                    modifier = Modifier.clickable { themeDialog = true },
                )
                SwitchRow("Wallpaper colours", "Colour the app from your wallpaper (Android 12+)", s.dynamicColor) { v -> update { it.copy(dynamicColor = v) } }
                SwitchRow("Pure black dark mode", "Better for OLED screens", s.pureBlack) { v -> update { it.copy(pureBlack = v) } }
            }

            SectionTitle("Downloading")
            SettingsCard {
                Text(
                    "Requests to each site are spaced out and retried politely. When a site asks you to verify you're " +
                        "human, the page opens for you to complete, then downloading resumes.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SliderRow("Royal Road delay between requests", s.royalRoadDelayMs, 500..10_000, 250, { "${"%.2f".format(it / 1000.0)} s" }) { v ->
                    update { it.copy(royalRoadDelayMs = v) }
                }
                SliderRow("Other sites delay between requests", s.defaultDelayMs, 0..10_000, 250, { "${"%.2f".format(it / 1000.0)} s" }) { v ->
                    update { it.copy(defaultDelayMs = v) }
                }
                SliderRow("Retries when rate limited", s.maxRetries, 0..10, 1, { "$it" }) { v -> update { it.copy(maxRetries = v) } }
            }
            SectionTitle("Download defaults")
            SettingsCard {
                Text(
                    "Used for stories you add from now on; change them per story on its page (⋮ → Download settings).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SwitchRow("Download images", null, s.includeImages) { v -> update { it.copy(includeImages = v) } }
                SwitchRow("Include author's notes", null, s.includeAuthorNotes) { v -> update { it.copy(includeAuthorNotes = v) } }
                SliderRow("Pause downloads after failures in a row", s.stopAfterFailures, 0..20, 1, { if (it == 0) "Never" else "$it" }) { v ->
                    update { it.copy(stopAfterFailures = v) }
                }
            }

            SectionTitle("Library updates")
            SettingsCard {
                ListItem(
                    headlineContent = { Text("Check for new chapters") },
                    supportingContent = { Text(if (s.updateIntervalHours == 0) "Off" else "Every ${s.updateIntervalHours} hours") },
                    modifier = Modifier.clickable { intervalDialog = true },
                )
                SwitchRow("Download new chapters automatically", "New chapters are queued for offline reading", s.autoDownloadNew) { v ->
                    update { it.copy(autoDownloadNew = v) }
                }
                SwitchRow("Only on Wi-Fi", null, s.updateWifiOnly) { v -> update { it.copy(updateWifiOnly = v) } }
                SwitchRow("Notify about new chapters", null, s.notifyNewChapters) { v -> update { it.copy(notifyNewChapters = v) } }
            }

            SectionTitle("Site data")
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(ForgeIcons.Trash, null, tint = MaterialTheme.colorScheme.error) },
                    headlineContent = { Text("Clear site cookies") },
                    supportingContent = { Text("Signs you out of sites and forgets verifications") },
                    modifier = Modifier.clickable { clearCookies = true },
                )
            }
        }
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("Theme") },
            text = {
                Column {
                    listOf("Follow system", "Light", "Dark").forEachIndexed { i, label ->
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = { if (s.theme == i) Icon(Icons.Filled.Check, null) },
                            modifier = Modifier.clickable { update { it.copy(theme = i) }; themeDialog = false },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("Close") } },
        )
    }
    if (intervalDialog) {
        AlertDialog(
            onDismissRequest = { intervalDialog = false },
            title = { Text("Check for new chapters") },
            text = {
                Column {
                    listOf(0 to "Off", 6 to "Every 6 hours", 12 to "Every 12 hours", 24 to "Daily", 48 to "Every 2 days").forEach { (h, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = { if (s.updateIntervalHours == h) Icon(Icons.Filled.Check, null) },
                            modifier = Modifier.clickable { update { it.copy(updateIntervalHours = h) }; intervalDialog = false },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { intervalDialog = false }) { Text("Close") } },
        )
    }
    if (clearCookies) {
        AlertDialog(
            onDismissRequest = { clearCookies = false },
            title = { Text("Clear cookies?") },
            text = { Text("You'll be signed out of sites and may need to verify again.") },
            confirmButton = {
                TextButton(onClick = {
                    clearCookies = false
                    android.webkit.CookieManager.getInstance().removeAllCookies(null)
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { clearCookies = false }) { Text("Cancel") } },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OptionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    SubScreen("WebToEpub options", onBack, scrolls = false) { mod ->
        Column(mod.fillMaxSize()) {
            Text(
                "This is WebToEpub's own page. Open “Advanced Options” to change how books are built " +
                    "(how pages are cleaned up, chapter title handling and more). Settings apply to every download.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val proxy = NativeProxy(app.http, app.gate, app.challenges, Http.userAgent(ctx), { app.settings.current.maxRetries })
                    val bridge = W2EBridge(ctx, proxy) { e ->
                        if (e is EngineEvent.OpenUrl) BookActions.openUrl(ctx, e.url)
                    }
                    WebView(ctx).also {
                        W2EWebView.configure(it, proxy, bridge)
                        it.loadUrl(POPUP_URL)
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val w2eVersion = remember {
        try {
            val manifest = context.assets.open("w2e/manifest.json").bufferedReader().readText()
            Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(manifest)?.groupValues?.get(1) ?: "?"
        } catch (e: Exception) { "?" }
    }
    val w2eCommit = remember {
        try { context.assets.open("w2e/w2e_commit.txt").bufferedReader().readText().trim() } catch (e: Exception) { "" }
    }
    SubScreen("About", onBack) { mod ->
        Column(mod.padding(top = 6.dp, bottom = 32.dp)) { SettingsCard {
            ListItem(headlineContent = { Text("Version") }, supportingContent = { Text(BuildConfig.VERSION_NAME) })
            val updater = context.app.updater
            if (updater.enabled) {
                val app = context.app
                val settings by app.settings.flow.collectAsStateWithLifecycle()
                val updateState by updater.state.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()
                ListItem(
                    headlineContent = { Text("Check for updates") },
                    supportingContent = {
                        Text(when (val u = updateState) {
                            is com.epubforge.update.UpdateState.Checking -> "Checking…"
                            is com.epubforge.update.UpdateState.UpToDate -> "You have the latest version"
                            is com.epubforge.update.UpdateState.Available -> "Version ${u.release.version} is available"
                            is com.epubforge.update.UpdateState.Downloading -> "Downloading ${u.release.version}… ${(u.progress * 100).toInt()}%"
                            is com.epubforge.update.UpdateState.ReadyToInstall -> "Version ${u.release.version} is ready to install"
                            is com.epubforge.update.UpdateState.Error -> u.message
                            else -> "Tap to check now"
                        })
                    },
                    modifier = Modifier.clickable { scope.launch { updater.check(manual = true) } },
                )
                SwitchRow("Check when the app opens", "Looks for a newer release on GitHub", settings.checkUpdates) { v ->
                    scope.launch { app.settings.update { it.copy(checkUpdates = v) } }
                }
            }
            ListItem(
                headlineContent = { Text("WebToEpub") },
                supportingContent = { Text("$w2eVersion${if (w2eCommit.isNotBlank()) " ($w2eCommit)" else ""} — by David Teviotdale and contributors") },
                modifier = Modifier.clickable { BookActions.openUrl(context, "https://github.com/dteviot/WebToEpub") },
            )
            ListItem(
                headlineContent = { Text("Reader engine") },
                supportingContent = { Text("foliate-js by John Factotum, via Readest's fork (MIT)") },
                modifier = Modifier.clickable { BookActions.openUrl(context, "https://github.com/readest/foliate-js") },
            )
            ListItem(
                headlineContent = { Text("License") },
                supportingContent = { Text("Free software under GPL-3.0-or-later. EpubForge bundles WebToEpub (GPL-3.0) and foliate-js (MIT).") },
            )
            ListItem(
                headlineContent = { Text("Design") },
                supportingContent = { Text("Interface inspired by Mihon; Odin design language with Material 3 Expressive. Outfit font (SIL OFL 1.1).") },
                modifier = Modifier.clickable { BookActions.openUrl(context, "https://github.com/mihonapp/mihon") },
            )
        } }
    }
}
