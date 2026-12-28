package com.epubforge.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.unit.sp
import com.epubforge.ui.designsystem.component.HeaderPullToRefresh
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import com.epubforge.ui.designsystem.component.AppCard
import com.epubforge.ui.designsystem.component.HidingHeader
import com.epubforge.ui.designsystem.component.rememberHeaderScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.epubforge.ui.designsystem.component.FloatingPill
import com.epubforge.ui.designsystem.component.LoadingSpinner
import com.epubforge.ui.designsystem.component.PillIconButton
import com.epubforge.ui.designsystem.component.PillTitle
import com.epubforge.ui.designsystem.component.PillTopBar
import com.epubforge.ui.designsystem.component.StatusPill
import com.epubforge.ui.designsystem.component.successColor
import com.epubforge.ui.designsystem.icon.ForgeIcons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.epubforge.data.Chapter
import com.epubforge.data.Story
import com.epubforge.engine.DownloadState
import com.epubforge.reader.ReaderActivity
import com.epubforge.ui.BookActions
import com.epubforge.ui.Fmt
import com.epubforge.ui.StoryCover
import com.epubforge.ui.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ChapterFilter { All, Unread, Downloaded }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StoryScreen(storyId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val story by remember(storyId) { app.db.stories().observe(storyId) }.collectAsStateWithLifecycle(initialValue = null)
    story?.takeIf { it.isLocalBook }?.let { BookDetailScreen(it, onBack); return }
    val chapters by remember(storyId) { app.db.chapters().observe(storyId) }.collectAsStateWithLifecycle(initialValue = null)
    val dlStates by app.downloads.states.collectAsStateWithLifecycle()
    val history by remember(storyId) { app.db.history().observeFor(storyId) }.collectAsStateWithLifecycle(initialValue = null)
    val snackbar = remember { SnackbarHostState() }

    var refreshing by remember { mutableStateOf(false) }
    var descending by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(ChapterFilter.All) }
    val selected = remember { mutableStateListOf<String>() }
    var downloadMenu by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var pendingOpen by remember { mutableStateOf<String?>(null) }

    val s = story
    val all = chapters ?: emptyList()
    val visible = remember(all, filter, descending) {
        val list = all.filter { !it.removed || it.downloaded }.filter {
            when (filter) {
                ChapterFilter.All -> true
                ChapterFilter.Unread -> !it.read
                ChapterFilter.Downloaded -> it.downloaded
            }
        }
        if (descending) list.reversed() else list
    }
    val active = all.filter { !it.removed }

    fun state(c: Chapter): DownloadState? = dlStates[app.downloads.key(storyId, c.url)]

    fun download(list: List<Chapter>, front: Boolean = false) {
        val todo = list.filter { !it.downloaded }
        if (todo.isEmpty()) {
            scope.launch { snackbar.showSnackbar("Already downloaded") }
            return
        }
        scope.launch {
            app.downloads.enqueue(storyId, todo.map { it.url }, front)
            snackbar.showSnackbar("Downloading ${todo.size} chapter${if (todo.size == 1) "" else "s"}")
        }
    }

    fun open(c: Chapter) {
        if (c.downloaded) {
            context.startActivity(ReaderActivity.intent(context, storyId, c.url))
        } else {
            pendingOpen = c.url
            download(listOf(c), front = true)
        }
    }

    // Open a chapter as soon as its download finishes (tapping an undownloaded chapter).
    LaunchedEffect(all, pendingOpen) {
        val p = pendingOpen ?: return@LaunchedEffect
        val c = all.firstOrNull { it.url == p } ?: return@LaunchedEffect
        if (c.downloaded) {
            pendingOpen = null
            context.startActivity(ReaderActivity.intent(context, storyId, c.url))
        } else if (state(c)?.status == DownloadState.Status.Error) {
            pendingOpen = null
        }
    }

    BackHandler(enabled = selected.isNotEmpty()) { selected.clear() }

    val resumeChapter = remember(all, history) {
        history?.chapterUrl?.let { u -> all.firstOrNull { it.url == u && !it.read } }
            ?: all.firstOrNull { !it.read && !it.removed }
    }

    val readCount = active.count { it.read }
    val downloadedCount = all.count { it.downloaded }
    val overflowMenu: @Composable () -> Unit = {
        DropdownMenu(overflow, onDismissRequest = { overflow = false }, shape = MaterialTheme.shapes.medium) {
            DropdownMenuItem(text = { Text("Refresh chapter list") }, leadingIcon = { Icon(ForgeIcons.Sync, null) }, onClick = {
                overflow = false
                refreshing = true
                scope.launch {
                    val found = app.updates.check(listOf(storyId))
                    refreshing = false
                    snackbar.showSnackbar(if (found.isEmpty()) "No new chapters" else "${found.sumOf { it.second }} new chapters")
                }
            })
            DropdownMenuItem(text = { Text("Download settings") }, leadingIcon = { Icon(ForgeIcons.Settings, null) }, onClick = {
                overflow = false; dialog = "settings"
            })
            DropdownMenuItem(text = { Text("Open in browser") }, leadingIcon = { Icon(ForgeIcons.Globe, null) }, onClick = {
                overflow = false; s?.let { BookActions.openUrl(context, it.url) }
            })
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Delete all downloads") }, leadingIcon = { Icon(ForgeIcons.Trash, null, tint = MaterialTheme.colorScheme.error) }, onClick = {
                overflow = false; dialog = "deleteDownloads"
            })
            DropdownMenuItem(text = { Text("Remove from library", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.error) }, onClick = {
                overflow = false; dialog = "remove"
            })
        }
    }
    val downloadMenuContent: @Composable () -> Unit = {
        DropdownMenu(downloadMenu, onDismissRequest = { downloadMenu = false }, shape = MaterialTheme.shapes.medium) {
            val unread = active.filter { !it.read && !it.downloaded }
            listOf(1, 5, 10, 25).forEach { n ->
                DropdownMenuItem(
                    text = { Text(if (n == 1) "Next chapter" else "Next $n chapters") },
                    onClick = { downloadMenu = false; download(unread.take(n)) },
                )
            }
            DropdownMenuItem(text = { Text("Unread") }, onClick = { downloadMenu = false; download(active.filter { !it.read }) })
            DropdownMenuItem(text = { Text("All") }, onClick = { downloadMenu = false; download(active) })
            DropdownMenuItem(text = { Text("Custom range…") }, onClick = { downloadMenu = false; dialog = "range" })
        }
    }

    val header = rememberHeaderScroll(pinned = selected.isNotEmpty())
    Scaffold(
        modifier = Modifier.nestedScroll(header.connection),
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HidingHeader(header) {
            if (selected.isNotEmpty()) {
                PillTopBar(
                    navigation = { PillIconButton(onClick = { selected.clear() }) { Icon(Icons.Filled.Close, "Clear selection") } },
                    center = { PillTitle("${selected.size} selected") },
                    actions = {
                        IconButton(onClick = {
                            val idx = selected.map { u -> visible.indexOfFirst { it.url == u } }.filter { it >= 0 }
                            if (idx.isNotEmpty()) {
                                val range = visible.subList(idx.min(), idx.max() + 1).map { it.url }
                                range.filter { it !in selected }.forEach { selected += it }
                            }
                        }) { Icon(Icons.Outlined.UnfoldMore, "Select range") }
                        IconButton(onClick = { visible.map { it.url }.filter { it !in selected }.forEach { selected += it } }) {
                            Icon(Icons.Filled.SelectAll, "Select all")
                        }
                        IconButton(onClick = {
                            val now = visible.map { it.url }.filter { it !in selected }
                            selected.clear(); selected.addAll(now)
                        }) { Icon(Icons.Filled.FlipToBack, "Invert selection") }
                    },
                )
            } else {
                DetailTopBar(s?.title ?: "", onBack, subtitle = s?.site) {
                    Box {
                        PillIconButton(onClick = { overflow = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        overflowMenu()
                    }
                }
            }
        } },
        bottomBar = {
            AnimatedVisibility(
                selected.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            ) {
                val sel = all.filter { it.url in selected }
                FloatingPill(Modifier.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 18.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        SelectionAction(ForgeIcons.Downloads, "Download") { download(sel); selected.clear() }
                        SelectionAction(ForgeIcons.Trash, "Delete") {
                            scope.launch { app.repo.deleteDownloads(storyId, sel.filter { it.downloaded }.map { it.url }) }
                            selected.clear()
                        }
                        SelectionAction(ForgeIcons.Check, "Read") {
                            scope.launch { app.repo.setRead(storyId, sel.map { it.url }, true) }
                            selected.clear()
                        }
                        SelectionAction(Icons.Filled.RemoveDone, "Unread") {
                            scope.launch { app.repo.setRead(storyId, sel.map { it.url }, false) }
                            selected.clear()
                        }
                        if (sel.size == 1) SelectionAction(Icons.Filled.ArrowDownward, "Read before") {
                            scope.launch { app.repo.markPreviousRead(storyId, sel[0].position) }
                            selected.clear()
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (s == null) return@Scaffold
        HeaderPullToRefresh(
            topPadding = padding.calculateTopPadding(),
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    val found = app.updates.check(listOf(storyId))
                    refreshing = false
                    snackbar.showSnackbar(if (found.isEmpty()) "No new chapters" else "${found.sumOf { it.second }} new chapters")
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp),
            ) {
                item(key = "hero") {
                    Hero(
                        story = s,
                        total = active.size,
                        read = readCount,
                        downloaded = downloadedCount,
                        resumeLabel = resumeChapter?.let { c -> if (readCount > 0 || history != null) "Resume ch. ${c.position + 1}" else "Start reading" },
                        onResume = { resumeChapter?.let { open(it) } },
                        onDownload = { downloadMenu = true },
                        downloadMenu = downloadMenuContent,
                        onExport = { dialog = "export" },
                    )
                }
                if (s.description.isNotBlank()) item(key = "about") { Description(s.description) }
                if (s.tags.isNotBlank()) item(key = "tags") { Tags(s.tags) }
                item(key = "chapters") {
                    Row(
                        Modifier.fillMaxWidth().clickable { dialog = "filter" }.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Chapters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                        Text(
                            listOfNotNull(
                                if (filter != ChapterFilter.All) filter.name else null,
                                if (descending) "Newest first" else "Oldest first",
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Icon(Icons.AutoMirrored.Filled.Sort, "Filter and sort", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                itemsIndexed(visible, key = { _, c -> c.url }) { i, c ->
                    CardSegment(i, visible.size) {
                        ChapterRow(
                            chapter = c,
                            state = state(c),
                            selected = c.url in selected,
                            selecting = selected.isNotEmpty(),
                            onClick = {
                                if (selected.isNotEmpty()) {
                                    if (c.url in selected) selected.remove(c.url) else selected += c.url
                                } else open(c)
                            },
                            onLongClick = { if (c.url in selected) selected.remove(c.url) else selected += c.url },
                            onDownload = { download(listOf(c)) },
                            onCancel = { scope.launch { app.downloads.cancel(storyId, c.url) } },
                            onRetry = { app.downloads.retryFailed(storyId) },
                            onDelete = { scope.launch { app.repo.deleteDownloads(storyId, listOf(c.url)) } },
                        )
                    }
                }
            }
        }
    }

    when (dialog) {
        "range" -> RangeDialog(active.size, onDismiss = { dialog = null }) { from, to ->
            dialog = null
            download(active.filter { it.position + 1 in from..to })
        }
        "filter" -> FilterSheet(filter, descending, onDismiss = { dialog = null }, onFilter = { filter = it }, onSort = { descending = it })
        "export" -> if (s != null) ExportDialog(s, all, onDismiss = { dialog = null })
        "settings" -> if (s != null) StoryDownloadSettings(s, onDismiss = { dialog = null })
        "deleteDownloads" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete all downloads?") },
            text = { Text("Downloaded chapters of this story will be removed from the device. Reading progress is kept.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    scope.launch { app.repo.deleteDownloads(storyId, all.filter { it.downloaded }.map { it.url }) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        "remove" -> if (s != null) AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Remove from library?") },
            text = { Text("“${s.title}”, its downloaded chapters and reading progress will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    scope.launch { app.repo.removeFromLibrary(s); onBack() }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RowScope.SelectionAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(CircleShape).clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * One piece of a long list drawn as a single card: [index] of [count] rows on the card tone, rounded at the ends, with a
 * hairline between rows. Each row stays its own lazy item, so a story with thousands of chapters scrolls smoothly.
 */
@Composable
internal fun CardSegment(index: Int, count: Int, content: @Composable () -> Unit) {
    val r = 24.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        content()
    }
}

/** The story card: cover, title, author, status pills, reading progress, and the Resume / Download / Export group. */
@Composable
private fun Hero(
    story: Story,
    total: Int,
    read: Int,
    downloaded: Int,
    resumeLabel: String?,
    onResume: () -> Unit,
    onDownload: () -> Unit,
    downloadMenu: @Composable () -> Unit,
    onExport: () -> Unit,
) {
    AppCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
        Row(Modifier.padding(16.dp)) {
            StoryCover(story, Modifier.width(96.dp).height(144.dp), RoundedCornerShape(14.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(story.title, style = MaterialTheme.typography.titleLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                if (story.author.isNotBlank()) Text(
                    "by ${story.author}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                )
                FlowRowPills(
                    listOf(
                        "$total chapter${if (total == 1) "" else "s"}" to MaterialTheme.colorScheme.primary,
                        "$downloaded downloaded" to successColor,
                    ),
                )
                if (total > 0) {
                    val f = read.toFloat() / total
                    LinearProgressIndicator(
                        progress = { f },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(6.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {},
                    )
                    Text(
                        "$read of $total read · ${(f * 100).toInt()}%", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (resumeLabel != null) Button(
                onClick = onResume,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(ForgeIcons.Read, null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    resumeLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                )
            } else Spacer(Modifier.weight(1f))
            Box {
                FilledTonalIconButton(onClick = onDownload, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest), modifier = Modifier.size(52.dp)) {
                    Icon(ForgeIcons.Downloads, "Download chapters")
                }
                downloadMenu()
            }
            FilledTonalIconButton(onClick = onExport, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest), modifier = Modifier.size(52.dp)) {
                Icon(ForgeIcons.Export, "Export EPUB")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlowRowPills(pills: List<Pair<String, Color>>) {
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        pills.forEach { (t, c) -> StatusPill(t, c) }
    }
}

@Composable
internal fun MetaLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Description(text: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 20.dp, vertical = 10.dp).animateContentSize()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
        Text(
            if (expanded) "Show less" else "Show more",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Tags(tags: String) {
    FlowRow(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(16).forEach { t ->
            StatusPill(t, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.padding(bottom = 6.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterRow(
    chapter: Chapter,
    state: DownloadState?,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val dim = chapter.read && !selected
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (dim) 0.45f else 1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!chapter.read) {
                    Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Spacer(Modifier.width(8.dp))
                }
                Text(chapter.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                buildString {
                    append("Chapter ${chapter.position + 1}")
                    if (chapter.removed) append(" • removed from site")
                    if (!chapter.read && chapter.progress in 0.01f..0.99f) append(" • ${(chapter.progress * 100).toInt()}% read")
                    if (state?.status == DownloadState.Status.Error) append(" • download failed")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state?.status == DownloadState.Status.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (!selecting) Box {
            when {
                chapter.downloaded -> IconButton(onClick = { menu = true }) {
                    Icon(ForgeIcons.Check, "Downloaded", tint = successColor)
                }
                state?.status == DownloadState.Status.Downloading -> IconButton(onClick = { menu = true }) {
                    LoadingSpinner(Modifier.size(32.dp))
                }
                state?.status == DownloadState.Status.Queued -> IconButton(onClick = { menu = true }) {
                    Icon(ForgeIcons.History, "Queued", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state?.status == DownloadState.Status.Error -> IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.Error, "Download failed", tint = MaterialTheme.colorScheme.error)
                }
                else -> IconButton(
                    onClick = onDownload,
                    modifier = Modifier.semantics { contentDescription = "Download chapter" },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), contentColor = MaterialTheme.colorScheme.primary),
                ) { Icon(ForgeIcons.Downloads, null, Modifier.size(20.dp)) }
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                when {
                    chapter.downloaded -> DropdownMenuItem(text = { Text("Delete download") }, onClick = { menu = false; onDelete() })
                    state?.status == DownloadState.Status.Error -> {
                        DropdownMenuItem(text = { Text("Retry") }, onClick = { menu = false; onRetry() })
                        DropdownMenuItem(text = { Text("Cancel") }, onClick = { menu = false; onCancel() })
                    }
                    else -> DropdownMenuItem(text = { Text("Cancel download") }, onClick = { menu = false; onCancel() })
                }
            }
        }
    }
}

@Composable
private fun RangeDialog(total: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    var from by remember { mutableStateOf("1") }
    var to by remember { mutableStateOf(total.toString()) }
    val a = from.toIntOrNull()
    val b = to.toIntOrNull()
    val valid = a != null && b != null && a in 1..total && b in a..total
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download a range") },
        text = {
            Column {
                Text("Chapters 1 to $total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedTextField(
                        from, { from = it.filter(Char::isDigit) }, label = { Text("From") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        to, { to = it.filter(Char::isDigit) }, label = { Text("To") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(a!!, b!!) }, enabled = valid) { Text(if (valid) "Download ${b!! - a!! + 1}" else "Download") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    filter: ChapterFilter,
    descending: Boolean,
    onDismiss: () -> Unit,
    onFilter: (ChapterFilter) -> Unit,
    onSort: (Boolean) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Show", style = MaterialTheme.typography.titleSmall)
            listOf(ChapterFilter.All to "All chapters", ChapterFilter.Unread to "Unread", ChapterFilter.Downloaded to "Downloaded").forEach { (f, label) ->
                Row(Modifier.fillMaxWidth().clickable { onFilter(f) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = filter == f, onClick = { onFilter(f) })
                    Text(label)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Sort", style = MaterialTheme.typography.titleSmall)
            listOf(false to "First chapter first", true to "Newest chapter first").forEach { (d, label) ->
                Row(Modifier.fillMaxWidth().clickable { onSort(d) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = descending == d, onClick = { onSort(d) })
                    Icon(if (d) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label)
                }
            }
        }
    }
}

/** Export downloaded chapters as an EPUB, then save or share it. */
@Composable
private fun ExportDialog(story: Story, chapters: List<Chapter>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val downloaded = chapters.filter { it.downloaded }
    var allChapters by remember { mutableStateOf(true) }
    var from by remember { mutableStateOf(((downloaded.firstOrNull()?.position ?: 0) + 1).toString()) }
    var to by remember { mutableStateOf(((downloaded.lastOrNull()?.position ?: 0) + 1).toString()) }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val name = BookActions.safeFileName(story.title) + ".epub"

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/epub+zip")) { uri ->
        val f = result ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
                    true
                } catch (e: Exception) { false }
            }
            Toast.makeText(context, if (ok) "EPUB saved" else "Could not save EPUB", Toast.LENGTH_SHORT).show()
            if (ok) onDismiss()
        }
    }

    val inRange = downloaded.filter { allChapters || (it.position + 1) in ((from.toIntOrNull() ?: 1)..(to.toIntOrNull() ?: Int.MAX_VALUE)) }
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Export EPUB") },
        text = {
            Column {
                val r = result
                when {
                    downloaded.isEmpty() -> Text("Download some chapters first. Only downloaded chapters go into the EPUB.")
                    r != null -> Text("Created $name (${Fmt.size(r.length())}).")
                    working -> Row(verticalAlignment = Alignment.CenterVertically) {
                        LoadingSpinner(Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Building EPUB…")
                    }
                    else -> {
                        Row(Modifier.fillMaxWidth().clickable { allChapters = true }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = allChapters, onClick = { allChapters = true })
                            Text("All downloaded chapters (${downloaded.size})")
                        }
                        Row(Modifier.fillMaxWidth().clickable { allChapters = false }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = !allChapters, onClick = { allChapters = false })
                            Text("A range")
                        }
                        if (!allChapters) Row {
                            OutlinedTextField(
                                from, { from = it.filter(Char::isDigit) }, label = { Text("From") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                to, { to = it.filter(Char::isDigit) }, label = { Text("To") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${inRange.size} chapters will be included.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            val r = result
            if (r != null) {
                Row {
                    TextButton(onClick = { BookActions.shareFile(context, r, "application/epub+zip", "Share EPUB") }) { Text("Share") }
                    TextButton(onClick = { saveLauncher.launch(name) }) { Text("Save") }
                }
            } else if (downloaded.isNotEmpty()) {
                TextButton(enabled = !working && inRange.isNotEmpty(), onClick = {
                    working = true
                    error = null
                    scope.launch {
                        try {
                            val dir = File(context.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                            val out = File(dir, name)
                            app.repo.exportEpub(story, inRange.map { it.url }.toSet(), out)
                            result = out
                        } catch (e: Exception) {
                            error = e.message ?: "Export failed"
                        } finally {
                            working = false
                        }
                    }
                }) { Text("Export") }
            }
        },
        dismissButton = { if (!working) TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StoryDownloadSettings(story: Story, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val siteDefault = app.settings.current.let { if (story.site.contains("royalroad")) it.royalRoadDelayMs else it.defaultDelayMs }
    var s by remember { mutableStateOf(story) }
    fun save(n: Story) { s = n; scope.launch { app.repo.updateStoryOptions(n) } }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp).navigationBarsPadding()) {
            Text("Download settings", style = MaterialTheme.typography.titleLarge)
            Text("For “${story.title}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SettingSwitch("Download images", null, s.downloadImages) { save(s.copy(downloadImages = it)) }
            SettingSwitch("Include author's notes", "Notes and comments the writer adds to chapters", s.includeAuthorNotes) { save(s.copy(includeAuthorNotes = it)) }
            SettingSwitch("Use the site's default delay", "%.2f s between requests".format(siteDefault / 1000.0), s.delayMs < 0) {
                save(s.copy(delayMs = if (it) -1 else siteDefault))
            }
            if (s.delayMs >= 0) {
                var v by remember(s.delayMs) { mutableFloatStateOf(s.delayMs.toFloat()) }
                Row(Modifier.padding(top = 8.dp)) {
                    Text("Delay between requests", Modifier.weight(1f))
                    Text("%.2f s".format(v / 1000f), color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = v, onValueChange = { v = it }, onValueChangeFinished = { save(s.copy(delayMs = (v / 250).toInt() * 250)) }, valueRange = 0f..10_000f)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Changes apply to chapters downloaded from now on. Delete and re-download a chapter to apply them to it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
