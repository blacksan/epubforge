package com.epubforge.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.epubforge.ui.designsystem.component.HeaderPullToRefresh
import com.epubforge.ui.designsystem.component.tonalButtonColors
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.epubforge.data.LibraryItem
import com.epubforge.sync.SyncState
import com.epubforge.ui.Fmt
import com.epubforge.ui.StoryCover
import com.epubforge.ui.app
import com.epubforge.ui.designsystem.component.BrandMark
import com.epubforge.ui.designsystem.component.CardRows
import com.epubforge.ui.designsystem.component.ChipLabel
import com.epubforge.ui.designsystem.component.CountPill
import com.epubforge.ui.designsystem.component.EmptyState
import com.epubforge.ui.designsystem.component.PillChip
import com.epubforge.ui.designsystem.component.PillIconButton
import com.epubforge.ui.designsystem.component.PillTitle
import com.epubforge.ui.designsystem.component.PillTopBar
import com.epubforge.ui.designsystem.component.ScreenScaffold
import com.epubforge.ui.designsystem.icon.ForgeIcons
import kotlinx.coroutines.launch

/** Library filters shown as chips; the chosen one lasts while the app is open. */
private enum class LibraryFilter(val label: String) { All("All"), Unread("Unread"), Books("Books") }

@Composable
fun LibraryScreen(onOpenStory: (String) -> Unit, onAdd: () -> Unit, onImport: () -> Unit, onSetUpFromPhone: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val items by remember { app.db.stories().observeLibrary() }.collectAsStateWithLifecycle(initialValue = null)
    val settings by app.settings.flow.collectAsStateWithLifecycle()
    val syncState by app.sync.state.collectAsStateWithLifecycle()
    val updateState by app.updates.progress.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.All) }
    var sortMenu by remember { mutableStateOf(false) }

    val shown = remember(items, query, settings.librarySort, filter) {
        val list = (items ?: emptyList()).filter {
            (query.isBlank() || it.story.title.contains(query, true) || it.story.author.contains(query, true)) &&
                when (filter) {
                    LibraryFilter.All -> true
                    LibraryFilter.Unread -> it.unread > 0
                    LibraryFilter.Books -> it.story.isLocalBook
                }
        }
        when (settings.librarySort) {
            1 -> list.sortedBy { it.story.title.lowercase() }
            2 -> list.sortedByDescending { it.story.addedAt }
            3 -> list.sortedByDescending { it.unread }
            else -> list.sortedByDescending { maxOf(it.lastReadAt, it.story.addedAt) }
        }
    }
    val total = items?.size ?: 0
    val newChapters = items?.sumOf { it.unread } ?: 0

    ScreenScaffold(
        pinHeader = searching,
        topBar = {
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                PillTopBar(
                    navigation = { PillIconButton(onClick = { searching = false; query = "" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") } },
                    center = {
                        TextField(
                            value = query, onValueChange = { query = it }, placeholder = { Text("Search your library") }, singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    },
                    actions = { if (query.isNotEmpty()) PillIconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } },
                )
            } else {
                PillTopBar(
                    navigation = { BrandMark() },
                    center = {
                        PillTitle(
                            "Library",
                            subtitle = when {
                                updateState.running -> "Checking ${updateState.current} (${updateState.done + 1}/${updateState.total})"
                                total == 0 -> null
                                else -> "$total ${if (total == 1) "story" else "stories"}" +
                                    if (newChapters > 0) " · $newChapters unread" else ""
                            },
                        )
                    },
                    actions = { PillIconButton(onClick = { searching = true }) { Icon(ForgeIcons.Search, "Search") } },
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                // Material hides the text of an extended button from screen readers and expects the name on the icon.
                icon = { Icon(ForgeIcons.Add, "Add story") },
                text = { Text("Add story") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) { padding ->
        HeaderPullToRefresh(
            topPadding = padding.calculateTopPadding(),
            isRefreshing = (syncState as? SyncState.Running)?.background == false || updateState.running,
            onRefresh = {
                // Like Mihon: pull down to check every story for new chapters (and sync).
                app.scope.launch {
                    if (app.sync.enabled) app.sync.syncNow()
                    app.updates.check()
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            val list = items
            val chips: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { side ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = side, vertical = 6.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LibraryFilter.entries.forEach { f ->
                        PillChip(selected = filter == f, onClick = { filter = f }, label = { ChipLabel(f.label) })
                    }
                    Spacer(Modifier.weight(1f))
                    Box {
                        IconButton(
                            onClick = { sortMenu = true },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort and display") }
                        DropdownMenu(sortMenu, onDismissRequest = { sortMenu = false }, shape = MaterialTheme.shapes.medium) {
                            listOf("Last read", "Title", "Date added", "Unread count").forEachIndexed { i, label ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    trailingIcon = { if (settings.librarySort == i) Icon(Icons.Filled.Check, null) },
                                    onClick = { sortMenu = false; scope.launch { app.settings.update { it.copy(librarySort = i) } } },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (settings.libraryList) "Show as grid" else "Show as list") },
                                onClick = { sortMenu = false; scope.launch { app.settings.update { it.copy(libraryList = !it.libraryList) } } },
                            )
                        }
                    }
                }
            }
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    ForgeIcons.Library,
                    "Your library is empty",
                    "Tap Add story and paste a link from Royal Road or any site WebToEpub supports, then download chapters " +
                        "and read them offline. Or import your own EPUB, MOBI, AZW3, FB2, CBZ or PDF files.",
                    Modifier.padding(padding),
                    action = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onAdd) { Text("Add story") }
                                FilledTonalButton(onClick = onImport, colors = tonalButtonColors()) { Text("Import a file") }
                            }
                            TextButton(onClick = onSetUpFromPhone, modifier = Modifier.heightIn(min = 48.dp)) { Text("Set up from another phone") }
                        }
                    },
                )
                settings.libraryList -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.plusBottom(80.dp)) {
                    item(key = "chips") { chips(16.dp) }
                    if (shown.isEmpty()) item(key = "none") { NoMatches(query) }
                    else itemsIndexed(shown, key = { _, it -> it.story.id }) { i, item ->
                        CardSegment(i, shown.size) {
                            Row(
                                Modifier.fillMaxWidth().clickable { onOpenStory(item.story.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StoryCover(item.story, Modifier.width(44.dp).aspectRatio(2f / 3f))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.story.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOf(
                                            item.story.author,
                                            if (item.story.isLocalBook) "" else "${item.total} chapters",
                                            if (item.lastReadAt > 0) "read ${Fmt.relativeDay(item.lastReadAt).lowercase()}" else "",
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.unread > 0) CountPill(item.unread, Modifier.semantics { contentDescription = "${item.unread} unread" })
                            }
                        }
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = padding.plusBottom(80.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "chips", span = { GridItemSpan(maxLineSpan) }) { chips(4.dp) }
                    if (shown.isEmpty()) item(key = "none", span = { GridItemSpan(maxLineSpan) }) { NoMatches(query) }
                    items(shown, key = { it.story.id }) { item ->
                        GridItem(item, Modifier.padding(horizontal = 4.dp)) { onOpenStory(item.story.id) }
                    }
                }
            }
        }
    }
}

private fun PaddingValues.plusBottom(extra: androidx.compose.ui.unit.Dp) = object : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = this@plusBottom.calculateLeftPadding(layoutDirection)
    override fun calculateRightPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = this@plusBottom.calculateRightPadding(layoutDirection)
    override fun calculateTopPadding() = this@plusBottom.calculateTopPadding()
    override fun calculateBottomPadding() = this@plusBottom.calculateBottomPadding() + extra
}

@Composable
private fun NoMatches(query: String) {
    Text(
        if (query.isBlank()) "Nothing here yet." else "Nothing in your library matches “$query”.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

/** Cover with the unread count on it and the title underneath. */
@Composable
private fun GridItem(item: LibraryItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clickable(onClick = onClick)) {
        Box {
            StoryCover(item.story, Modifier.fillMaxWidth().aspectRatio(2f / 3f), shape)
            if (item.unread > 0) CountPill(
                item.unread,
                Modifier.align(Alignment.TopEnd).padding(8.dp).semantics { contentDescription = "${item.unread} unread" },
            )
        }
        Text(
            item.story.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

