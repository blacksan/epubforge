package com.epubforge.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.epubforge.ui.designsystem.component.HeaderPullToRefresh
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.epubforge.data.Story
import com.epubforge.engine.DownloadState
import com.epubforge.reader.ReaderActivity
import com.epubforge.ui.ChallengeActivity
import com.epubforge.ui.Fmt
import com.epubforge.ui.StoryCover
import com.epubforge.ui.app
import com.epubforge.ui.designsystem.component.AppCard
import com.epubforge.ui.designsystem.component.BrandMark
import com.epubforge.ui.designsystem.component.CardRows
import com.epubforge.ui.designsystem.component.DangerButton
import com.epubforge.ui.designsystem.component.EmptyState
import com.epubforge.ui.designsystem.component.LoadingSpinner
import com.epubforge.ui.designsystem.component.OverlineLabel
import com.epubforge.ui.designsystem.component.PillIconButton
import com.epubforge.ui.designsystem.component.PillTitle
import com.epubforge.ui.designsystem.component.PillTopBar
import com.epubforge.ui.designsystem.component.ScreenScaffold
import com.epubforge.ui.designsystem.component.SectionHeader
import com.epubforge.ui.designsystem.component.TintedIcon
import com.epubforge.ui.designsystem.component.successColor
import com.epubforge.ui.designsystem.component.tonalButtonColors
import com.epubforge.ui.designsystem.icon.ForgeIcons
import com.epubforge.ui.designsystem.theme.AppTheme
import kotlinx.coroutines.launch

/** Header of the tab screens: brand mark, centred title and subtitle, one round action. */
@Composable
internal fun TabTopBar(title: String, subtitle: String? = null, action: @Composable RowScope.() -> Unit = {}) {
    PillTopBar(center = { PillTitle(title, subtitle = subtitle) }, navigation = { BrandMark() }, actions = action)
}

/** Header of the detail screens: back button, centred title, optional actions. */
@Composable
internal fun DetailTopBar(title: String, onBack: () -> Unit, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    PillTopBar(
        center = { PillTitle(title, subtitle = subtitle) },
        navigation = { com.epubforge.ui.designsystem.component.PillBackButton(onBack) },
        actions = actions,
    )
}

/** Mihon's Updates tab: newly found chapters across the library. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(onOpenStory: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val updates by remember { app.db.chapters().observeUpdates() }.collectAsStateWithLifecycle(initialValue = null)
    val stories by remember { app.db.stories().observeLibrary() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val byId = remember(stories) { stories.associate { it.story.id to it.story } }
    val dl by app.downloads.states.collectAsStateWithLifecycle()
    val progress by app.updates.progress.collectAsStateWithLifecycle()

    ScreenScaffold(topBar = {
        TabTopBar(
            "Updates",
            subtitle = if (progress.running) "Checking ${progress.current}" else updates?.size?.takeIf { it > 0 }?.let { "$it new chapter${if (it == 1) "" else "s"}" },
        ) {
            PillIconButton(onClick = { app.scope.launch { app.updates.check() } }) {
                Icon(Icons.Filled.Refresh, "Update library")
            }
        }
    }) { padding ->
        HeaderPullToRefresh(
            topPadding = padding.calculateTopPadding(),
            isRefreshing = progress.running,
            onRefresh = { app.scope.launch { app.updates.check() } },
            modifier = Modifier.fillMaxSize(),
        ) {
            val list = updates
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    ForgeIcons.Updates, "No recent updates",
                    "New chapters found when your library is checked appear here. Pull down to check now.",
                    Modifier.padding(padding),
                )
                else -> {
                    val groups = remember(list) { list.groupBy { Fmt.relativeDay(it.chapter.fetchedAt) } }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                        groups.forEach { (day, entries) ->
                            item(key = "h-$day") { SectionHeader(day) }
                            itemsIndexed(entries, key = { _, u -> u.chapter.storyId + u.chapter.url }) { i, u ->
                                CardSegment(i, entries.size) {
                                    val c = u.chapter
                                    val story = byId[c.storyId]
                                    val state = dl[app.downloads.key(c.storyId, c.url)]
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            if (c.downloaded) context.startActivity(ReaderActivity.intent(context, c.storyId, c.url))
                                            else onOpenStory(c.storyId)
                                        }.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (story != null) StoryCover(story, Modifier.width(40.dp).aspectRatio(2f / 3f).clickable { onOpenStory(c.storyId) })
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f).alpha(if (c.read) 0.5f else 1f)) {
                                            Text(u.storyTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(c.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        ChapterState(
                                            downloaded = c.downloaded,
                                            failed = state?.status == DownloadState.Status.Error,
                                            busy = state != null,
                                            onDownload = { scope.launch { app.downloads.enqueue(c.storyId, listOf(c.url)) } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Trailing state of a chapter row: done tick, failure, a loading indicator, or a round download button. */
@Composable
internal fun ChapterState(downloaded: Boolean, failed: Boolean, busy: Boolean, onDownload: () -> Unit) {
    when {
        downloaded -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(ForgeIcons.Check, "Downloaded", tint = successColor, modifier = Modifier.size(24.dp))
        }
        failed -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Error, "Failed", tint = MaterialTheme.colorScheme.error)
        }
        busy -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { LoadingSpinner(Modifier.size(36.dp)) }
        else -> IconButton(
            onClick = onDownload,
            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), contentColor = MaterialTheme.colorScheme.primary),
        ) { Icon(ForgeIcons.Downloads, "Download chapter", Modifier.size(20.dp)) }
    }
}

/** Mihon's History tab: the last chapter read in each story. */
@Composable
fun HistoryScreen(onOpenStory: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val history by remember { app.db.history().observe() }.collectAsStateWithLifecycle(initialValue = null)
    val stories by remember { app.db.stories().observeLibrary() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val byId = remember(stories) { stories.associate { it.story.id to it.story } }
    var confirmClear by remember { mutableStateOf(false) }

    ScreenScaffold(topBar = {
        TabTopBar("History") {
            if (!history.isNullOrEmpty()) PillIconButton(onClick = { confirmClear = true }) { Icon(ForgeIcons.Trash, "Clear history") }
        }
    }) { padding ->
        val list = history
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(ForgeIcons.History, "Nothing read yet", "Chapters you read show up here so you can jump back in.", Modifier.padding(padding))
            else -> {
                val groups = remember(list) { list.groupBy { Fmt.relativeDay(it.entry.readAt) } }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                    groups.forEach { (day, entries) ->
                        item(key = "h-$day") { SectionHeader(day) }
                        itemsIndexed(entries, key = { _, h -> "h-" + h.entry.storyId }) { i, h ->
                            CardSegment(i, entries.size) {
                                val story = byId[h.entry.storyId]
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        context.startActivity(ReaderActivity.intent(context, h.entry.storyId, null))
                                    }.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (story != null) StoryCover(story, Modifier.width(44.dp).aspectRatio(2f / 3f).clickable { onOpenStory(h.entry.storyId) })
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(h.storyTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${h.entry.chapterTitle} · ${Fmt.time(h.entry.readAt)}", style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { scope.launch { app.db.history().delete(h.entry.storyId) } }) {
                                        Icon(Icons.Filled.Close, "Remove from history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { context.startActivity(ReaderActivity.intent(context, h.entry.storyId, null)) },
                                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    ) {
                                        Icon(ForgeIcons.Read, "Resume")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear history?") },
        text = { Text("Your library and reading progress are kept.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; scope.launch { app.db.history().clear() } }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )
}

/** Download queue, grouped by story, with live status (Mihon's download queue). */
@Composable
fun DownloadsScreen(onOpenStory: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val queue by remember { app.db.queue().observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val states by app.downloads.states.collectAsStateWithLifecycle()
    val status by app.downloads.status.collectAsStateWithLifecycle()
    val challenge by app.challenges.pending.collectAsStateWithLifecycle()
    val stories by remember { app.db.stories().observeLibrary() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val storyById = remember(stories) { stories.associate { it.story.id to it.story } }
    var settingsFor by remember { mutableStateOf<Story?>(null) }
    var menu by remember { mutableStateOf(false) }

    // Chapter titles for queued items.
    val titles = remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(queue) {
        val ids = queue.map { it.storyId }.distinct()
        val map = HashMap<String, String>()
        ids.forEach { id -> app.db.chapters().list(id).forEach { map[app.downloads.key(id, it.url)] = it.title } }
        titles.value = map
    }
    val groups = queue.groupBy { it.storyId }

    ScreenScaffold(topBar = {
        TabTopBar(
            "Downloads",
            subtitle = if (queue.isEmpty()) null else "${groups.size} ${if (groups.size == 1) "story" else "stories"} · ${queue.size} chapter${if (queue.size == 1) "" else "s"} left",
        ) {
            if (queue.isNotEmpty()) Box {
                PillIconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Retry failed") }, onClick = { menu = false; app.downloads.retryFailed() })
                    DropdownMenuItem(text = { Text("Cancel all") }, onClick = { menu = false; scope.launch { app.downloads.clear() } })
                }
            }
        }
    }) { padding ->
        if (queue.isEmpty()) {
            EmptyState(
                ForgeIcons.Downloads, "No downloads",
                "Download chapters from a story's page. They're saved on your phone for reading offline.",
                Modifier.padding(padding),
            )
            return@ScreenScaffold
        }
        val paused = status.paused || app.downloads.isPaused || !status.running
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item(key = "summary") {
                AppCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp).fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (paused) TintedIcon(ForgeIcons.Downloads, MaterialTheme.colorScheme.primary, size = 64.dp, iconSize = 32.dp)
                        else LoadingSpinner(Modifier.size(64.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            OverlineLabel(if (paused) "Paused" else "Downloading")
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("${queue.size}", style = MaterialTheme.typography.headlineLarge)
                                Text(
                                    " chapter${if (queue.size == 1) "" else "s"} left", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            if (status.message.isNotBlank()) Text(
                                status.message, style = MaterialTheme.typography.bodySmall,
                                color = if (status.paused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { if (paused) app.downloads.resume() else app.downloads.pause() },
                            colors = if (paused) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) else tonalButtonColors(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text(if (paused) "Resume" else "Pause") }
                        DangerButton(onClick = { scope.launch { app.downloads.clear() } }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel all") }
                    }
                }
            }
            challenge?.let { c ->
                item(key = "challenge") {
                    val warn = AppTheme.extended.warning
                    AppCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            TintedIcon(ForgeIcons.Globe, warn)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Verification needed", style = MaterialTheme.typography.titleSmall)
                                Text("${c.host} wants to check you're human.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { context.startActivity(ChallengeActivity.intent(context)) },
                                colors = ButtonDefaults.buttonColors(containerColor = warn, contentColor = AppTheme.extended.onWarning),
                            ) { Text("Open") }
                        }
                    }
                }
            }
            item(key = "qh") { SectionHeader("Queue") }
            groups.forEach { (storyId, items) ->
                val story = storyById[storyId]
                item(key = "s-$storyId") {
                    AppCard(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenStory(storyId) }.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (story != null) StoryCover(story, Modifier.width(40.dp).aspectRatio(2f / 3f))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(story?.title ?: "Story", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${items.size} queued", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { settingsFor = story }) { Icon(Icons.Filled.MoreVert, "Download settings and log") }
                        }
                        items.take(MAX_ROWS_PER_STORY).forEach { q ->
                            val k = app.downloads.key(q.storyId, q.chapterUrl)
                            val st = states[k]
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text(titles.value[k] ?: q.chapterUrl, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    when (st?.status) {
                                        DownloadState.Status.Downloading -> LinearWavyProgressIndicatorOrPlain(Modifier.fillMaxWidth().padding(top = 6.dp, end = 8.dp))
                                        DownloadState.Status.Error -> Text(
                                            st.message.ifBlank { "Failed" }, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        )
                                        else -> Text("Queued", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (st?.status == DownloadState.Status.Error) {
                                    IconButton(onClick = { app.downloads.retryFailed(q.storyId) }) { Icon(Icons.Filled.Refresh, "Retry") }
                                }
                                IconButton(onClick = { scope.launch { app.downloads.cancel(q.storyId, q.chapterUrl) } }) { Icon(Icons.Filled.Close, "Cancel") }
                            }
                        }
                        if (items.size > MAX_ROWS_PER_STORY) {
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                "and ${items.size - MAX_ROWS_PER_STORY} more", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    settingsFor?.let { s -> QueueStorySheet(s) { settingsFor = null } }
}

/** Rows shown per story in the queue; a story with hundreds of queued chapters shows a count for the rest. */
private const val MAX_ROWS_PER_STORY = 25

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LinearWavyProgressIndicatorOrPlain(modifier: Modifier) {
    LinearWavyProgressIndicator(modifier)
}

/** Per-story sheet on the Downloads tab: options in use, actions and the download log. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueStorySheet(story: Story, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val logs by app.downloads.logs.collectAsStateWithLifecycle()
    val log = logs[story.id] ?: emptyList()
    val settings = app.settings.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(story.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Line("Images", if (story.downloadImages) "Downloaded" else "Skipped")
            Line("Author's notes", if (story.includeAuthorNotes) "Included" else "Removed")
            Line(
                "Delay between requests",
                if (story.delayMs >= 0) "%.2f s".format(story.delayMs / 1000.0)
                else "Site default (%.2f s)".format((if (story.site.contains("royalroad")) settings.royalRoadDelayMs else settings.defaultDelayMs) / 1000.0),
            )
            Line("Pause after failures in a row", if (settings.stopAfterFailures > 0) "${settings.stopAfterFailures}" else "Never")
            Text(
                "Change these on the story's page (⋮ → Download settings).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { scope.launch { app.downloads.moveToTop(story.id) }; onDismiss() }, colors = tonalButtonColors()) { Text("Move to top") }
                DangerButton(onClick = { scope.launch { app.downloads.cancelStory(story.id) }; onDismiss() }) { Text("Cancel all") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Log", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(story.url + "\n" + log.joinToString("\n")))
                    android.widget.Toast.makeText(context, "Log copied", android.widget.Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy log")
                }
            }
            val scroll = rememberScrollState()
            LaunchedEffect(log.size) { scroll.scrollTo(scroll.maxValue) }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small)
                    .padding(12.dp).verticalScroll(scroll)
            ) {
                Text(log.ifEmpty { listOf("No log entries yet.") }.joinToString("\n"), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

