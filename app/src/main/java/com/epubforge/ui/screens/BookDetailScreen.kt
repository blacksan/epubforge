package com.epubforge.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import com.epubforge.ui.designsystem.component.AppCard
import com.epubforge.ui.designsystem.component.HidingHeader
import com.epubforge.ui.designsystem.component.rememberHeaderScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.epubforge.ui.designsystem.component.PillIconButton
import com.epubforge.ui.designsystem.component.StatusPill
import com.epubforge.ui.designsystem.component.TintedIcon
import com.epubforge.ui.designsystem.icon.ForgeIcons
import com.epubforge.ui.designsystem.theme.AppTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.epubforge.data.BookFormats
import com.epubforge.data.LocalBooks
import com.epubforge.data.Story
import com.epubforge.reader.ReaderActivity
import com.epubforge.ui.BookActions
import com.epubforge.ui.Fmt
import com.epubforge.ui.StoryCover
import com.epubforge.ui.app
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Details page for an imported ebook file. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(story: Story, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val chapter by remember(story.id) { app.db.chapters().observe(story.id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val history by remember(story.id) { app.db.history().observeFor(story.id) }.collectAsStateWithLifecycle(initialValue = null)
    val book = chapter.firstOrNull { it.url == LocalBooks.BOOK_CHAPTER }
    val file = app.storage.bookFile(story)
    val present = file?.isFile == true
    var overflow by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val attach = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            error = try { app.books.import(uri, intoStory = story); null } catch (e: Exception) { e.message }
        }
    }

    val progress = book?.progress ?: 0f
    val actionLabel = if (book?.read == true) "Read again" else if (progress > 0.001f) "Resume · ${(progress * 100).roundToInt()}%" else "Start reading"
    val header = rememberHeaderScroll()
    Scaffold(
        modifier = Modifier.nestedScroll(header.connection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HidingHeader(header) {
            DetailTopBar(story.title, onBack, subtitle = story.site.ifBlank { "Ebook" }) {
                Box {
                    PillIconButton(onClick = { overflow = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(overflow, { overflow = false }, shape = MaterialTheme.shapes.medium) {
                        if (present) DropdownMenuItem(text = { Text("Share file") }, leadingIcon = { Icon(ForgeIcons.Share, null) }, onClick = {
                            overflow = false
                            BookActions.shareFile(context, file!!, BookFormats.mime(file.name), story.title)
                        })
                        DropdownMenuItem(text = { Text(if (present) "Replace file" else "Choose file") }, leadingIcon = { Icon(ForgeIcons.Folder, null) }, onClick = {
                            overflow = false; attach.launch(BookFormats.mimeTypes)
                        })
                        DropdownMenuItem(
                            text = { Text("Remove from library", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(ForgeIcons.Trash, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { overflow = false; confirmRemove = true },
                        )
                    }
                }
            }
        } },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp),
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
                            listOfNotNull(
                                story.site.ifBlank { "Ebook" } to MaterialTheme.colorScheme.primary,
                                if (present) Fmt.size(file!!.length()) to MaterialTheme.colorScheme.onSurfaceVariant else null,
                            ),
                        )
                        LinearProgressIndicator(
                            progress = { if (book?.read == true) 1f else progress },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(6.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            drawStopIndicator = {},
                        )
                        Text(
                            when {
                                book?.read == true -> "Finished"
                                progress > 0.001f -> "${(progress * 100).roundToInt()}% read"
                                else -> "Not started"
                            } + (history?.let { h ->
                                " · last read ${Fmt.relativeDay(h.readAt).lowercase()}" +
                                    if (h.chapterTitle.isNotBlank() && h.chapterTitle != story.title) " · ${h.chapterTitle}" else ""
                            } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                if (present) Button(
                    onClick = { context.startActivity(ReaderActivity.intent(context, story.id)) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(ForgeIcons.Read, null, Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(actionLabel)
                }
            }

            if (!present) {
                AppCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        TintedIcon(ForgeIcons.Folder, AppTheme.extended.warning)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("The book's file isn't on this device", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "It was imported on another device; your reading progress came across with sync. " +
                                    "With ebook file sync on, the file arrives on the next sync. Or choose the same file here to read it.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                            )
                            Button(onClick = { attach.launch(BookFormats.mimeTypes) }) { Text("Choose file") }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
            if (story.description.isNotBlank()) Description(story.description)
            if (story.tags.isNotBlank()) Tags(story.tags)
            Text(
                "Added ${Fmt.date(story.addedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove from library?") },
            text = { Text("The book's copy inside EpubForge is deleted. The original file you imported isn't touched.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch { app.repo.removeFromLibrary(story); onBack() }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}
