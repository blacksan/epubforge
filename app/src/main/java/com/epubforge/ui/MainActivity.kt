package com.epubforge.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import com.epubforge.ui.designsystem.component.LocalFloatingBarInsets
import com.epubforge.ui.designsystem.component.OdinEmphasizedEasing
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import com.epubforge.ui.designsystem.component.LoadingSpinner
import com.epubforge.ui.designsystem.theme.FieldShape
import com.epubforge.ui.designsystem.icon.ForgeIcons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.epubforge.ui.screens.AboutScreen
import com.epubforge.ui.screens.DownloadsScreen
import com.epubforge.ui.screens.HistoryScreen
import com.epubforge.ui.screens.LibraryScreen
import com.epubforge.ui.screens.MoreScreen
import com.epubforge.ui.screens.MoveScreen
import com.epubforge.ui.screens.OptionsScreen
import com.epubforge.ui.screens.SettingsScreen
import com.epubforge.ui.screens.StoryScreen
import com.epubforge.ui.screens.SyncScreen
import com.epubforge.ui.screens.UpdatesScreen
import com.epubforge.ui.designsystem.theme.AppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_TAB = "tab"
        const val EXTRA_STORY = "story"
    }

    private val incoming = mutableStateOf<String?>(null)
    private val incomingFiles = mutableStateOf<List<android.net.Uri>>(emptyList())
    private val navRequest = mutableStateOf<String?>(null)
    // A transfer code opened as a link (from a camera app), until the move screen has taken it.
    private val movePayload = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Only on a fresh start: after rotation or a theme change the same intent would import and open the file again.
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by app.settings.flow.collectAsStateWithLifecycle()
            AppTheme(settings.theme, settings.dynamicColor, settings.pureBlack) {
                AppRoot(
                    incoming.value, { incoming.value = null }, navRequest.value, { navRequest.value = null },
                    incomingFiles.value, { incomingFiles.value = emptyList() },
                    movePayload.value, { movePayload.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_TAB)?.let { navRequest.value = it }
        intent.getStringExtra(EXTRA_STORY)?.let { navRequest.value = "story/$it" }
        // Move to a new phone: the QR code opened from a camera app.
        if (intent.action == Intent.ACTION_VIEW && intent.data?.scheme == "epubforge" && intent.data?.host == "move") {
            movePayload.value = intent.dataString
            return
        }
        // Ebook files opened or shared from a file manager or another app.
        val files = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" })
            Intent.ACTION_SEND -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            )
            Intent.ACTION_SEND_MULTIPLE -> (
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            ).orEmpty()
            else -> emptyList()
        }
        if (files.isNotEmpty()) { incomingFiles.value = files; return }
        val text = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        } ?: return
        Regex("""https?://\S+""").find(text)?.let { incoming.value = it.value }
    }
}

@Composable
private fun AppRoot(
    incoming: String?, consumeIncoming: () -> Unit, navRequest: String?, consumeNav: () -> Unit,
    incomingFiles: List<android.net.Uri>, consumeFiles: () -> Unit,
    movePayload: String?, consumeMovePayload: () -> Unit,
) {
    val context = LocalContext.current
    val nav = rememberNavController()
    var addUrl by remember { mutableStateOf<String?>(null) }

    // Importing ebook files.
    var importing by remember { mutableStateOf(false) }
    var importErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    val importScope = rememberCoroutineScope()
    fun importBooks(uris: List<android.net.Uri>, openReader: Boolean = false) {
        if (uris.isEmpty()) return
        addUrl = null
        importing = true
        importScope.launch {
            val added = mutableListOf<String>()
            val errors = mutableListOf<String>()
            for (u in uris) {
                try { added += context.app.books.import(u).id } catch (e: Exception) { errors += (e.message ?: "Couldn't import a file") }
            }
            importing = false
            importErrors = errors
            when {
                // One file opened from a file manager or another app: straight into the reader (it is in the library too).
                added.size == 1 && openReader -> {
                    nav.navigate("story/${added.first()}")
                    context.startActivity(com.epubforge.reader.ReaderActivity.intent(context, added.first()))
                }
                added.size == 1 -> nav.navigate("story/${added.first()}")
                added.isNotEmpty() -> nav.navigateTab("library")
            }
        }
    }
    val pickBooks = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { importBooks(it) }

    // Look for a newer release each time the app opens (official builds only; at most every 30 min).
    LaunchedEffect(Unit) {
        context.app.settings.awaitLoaded()
        context.app.updater.check(manual = false)
    }
    UpdateDialog()
    LaunchedEffect(incomingFiles) {
        if (incomingFiles.isNotEmpty()) { importBooks(incomingFiles, openReader = true); consumeFiles() }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(incoming) {
        if (incoming != null) { addUrl = incoming; consumeIncoming() }
    }
    LaunchedEffect(movePayload) {
        if (movePayload != null && nav.currentDestination?.route?.startsWith("move") != true) nav.navigate("move?mode=receive")
    }
    LaunchedEffect(navRequest) {
        if (navRequest != null) {
            if (navRequest.startsWith("story/")) nav.navigate(navRequest) else nav.navigateTab(navRequest)
            consumeNav()
        }
    }

    // Bring verification pages to the front while the app is open.
    val challenge by context.app.challenges.pending.collectAsStateWithLifecycle()
    var lastChallenge by remember { mutableLongStateOf(0L) }
    LaunchedEffect(challenge) {
        val c = challenge
        if (c != null && c.id != lastChallenge) {
            lastChallenge = c.id
            context.startActivity(ChallengeActivity.intent(context))
        }
    }

    val queue by context.app.db.queue().observe().collectAsStateWithLifecycle(initialValue = emptyList())
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val current = Tab.entries.firstOrNull { it.route == route }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val floating = current != null && !wide
    val badges = if (queue.isNotEmpty()) mapOf(Tab.Downloads to queue.size) else emptyMap()

    // Phones: the floating pill bar over the content; tab screens keep clear of it through LocalFloatingBarInsets.
    // Tablets and foldables (600 dp and wider): a navigation rail.
    val barInsets = if (floating) {
        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).add(WindowInsets(bottom = FloatingBarClearance))
    } else WindowInsets(0, 0, 0, 0)
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wide && current != null) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(top = 24.dp)) {
                Spacer(Modifier.weight(1f))
                Tab.entries.forEach { tab ->
                    NavigationRailItem(
                        selected = tab == current,
                        onClick = { nav.navigateTab(tab.route) },
                        icon = {
                            BadgedBox(badge = { badges[tab]?.let { Badge { Text("$it") } } }) { Icon(tab.icon, null) }
                        },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
        CompositionLocalProvider(LocalFloatingBarInsets provides barInsets) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                NavHost(
                    nav, startDestination = "library",
                    // Black behind the pages: the page below fades a little into it, which reads as a shade.
                    modifier = Modifier.background(Color.Black),
                    enterTransition = { if (isTab(targetState)) fadeIn(tween(FADE_MS)) else PageMotion.openTop },
                    exitTransition = { if (isTab(targetState)) ExitTransition.KeepUntilTransitionsFinished else PageMotion.openBelow },
                    popEnterTransition = { if (isTab(initialState)) EnterTransition.None else PageMotion.backBelow },
                    popExitTransition = { if (isTab(initialState)) fadeOut(tween(FADE_MS)) else PageMotion.backTop },
                ) {
                    val openStory: (String) -> Unit = { nav.navigate("story/$it") }
                    composable("library") {
                        LibraryScreen(onOpenStory = openStory, onAdd = { addUrl = "" }, onImport = { pickBooks.launch(com.epubforge.data.BookFormats.mimeTypes) }, onSetUpFromPhone = { nav.navigate("move?mode=receive") })
                    }
                    composable("updates") { UpdatesScreen(onOpenStory = openStory) }
                    composable("history") { HistoryScreen(onOpenStory = openStory) }
                    composable("downloads") { DownloadsScreen(onOpenStory = openStory) }
                    composable("more") { MoreScreen(onNavigate = { nav.navigate(it) }, onImport = { pickBooks.launch(com.epubforge.data.BookFormats.mimeTypes) }) }
                    page("story/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                        StoryScreen(storyId = entry.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() })
                    }
                    page("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                    page("sync") { SyncScreen(onBack = { nav.popBackStack() }, onMove = { nav.navigate("move") }) }
                    page("move?mode={mode}", arguments = listOf(navArgument("mode") { type = NavType.StringType; defaultValue = "" })) { entry ->
                        MoveScreen(
                            startReceive = entry.arguments?.getString("mode") == "receive",
                            payload = movePayload, onPayloadConsumed = consumeMovePayload,
                            onBack = { nav.popBackStack() },
                            onOpenLibrary = { nav.navigateTab("library") },
                        )
                    }
                    page("options") { OptionsScreen(onBack = { nav.popBackStack() }) }
                    page("about") { AboutScreen(onBack = { nav.popBackStack() }) }
                }
                BottomBarHost(floating, Modifier.align(Alignment.BottomCenter)) {
                    FloatingNavBar(selected = current, onSelect = { nav.navigateTab(it.route) }, badges = badges)
                }
            }
        }
    }

    if (importing) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Importing") },
            text = { Row(verticalAlignment = Alignment.CenterVertically) { LoadingSpinner(Modifier.size(32.dp)); Spacer(Modifier.width(12.dp)); Text("Adding to your library…") } },
        )
    }
    if (importErrors.isNotEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { importErrors = emptyList() },
            confirmButton = { TextButton(onClick = { importErrors = emptyList() }) { Text("OK") } },
            title = { Text("Couldn't import") },
            text = { Text(importErrors.joinToString("\n\n")) },
        )
    }

    addUrl?.let { initial ->
        AddStorySheet(
            initial = initial,
            onImport = { addUrl = null; pickBooks.launch(com.epubforge.data.BookFormats.mimeTypes) },
            onDismiss = { addUrl = null },
            onAdded = { id ->
                addUrl = null
                nav.navigate("story/$id")
            },
        )
    }
}

private fun isTab(entry: NavBackStackEntry) = Tab.entries.any { it.route == entry.destination.route }

/** A page opened over a tab or another page; its left edge casts a shadow on the page below while it slides. */
private fun NavGraphBuilder.page(
    route: String, arguments: List<NamedNavArgument> = emptyList(), content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    Box(Modifier.fillMaxSize().pageEdgeShadow()) { content(entry) }
}

/** Slides the floating bottom bar in and out (outside any Row or Column scope, so the plain AnimatedVisibility is used). */
@Composable
private fun BottomBarHost(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(MOVE_MS, easing = OdinEmphasizedEasing)) { it } + fadeIn(tween(FADE_MS)),
        exit = slideOutVertically(tween(MOVE_MS, easing = OdinEmphasizedEasing)) { it } + fadeOut(tween(FADE_MS)),
    ) { content() }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Paste a story link; the app reads the story's details and chapter list and adds it to the library. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStorySheet(initial: String, onImport: () -> Unit, onDismiss: () -> Unit, onAdded: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(initial) }
    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    fun add() {
        val u = url.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            error = "Enter a link starting with https://"
            return
        }
        working = true
        error = null
        status = "Reading the story's chapter list…"
        app.scope.launch {
            try {
                val story = app.repo.addStory(u) { line -> status = line.take(120) }
                scope.launch { onAdded(story.id) }
            } catch (e: Exception) {
                error = com.epubforge.engine.ErrorText.friendly(e.message ?: "Couldn't read that link")
            } finally {
                working = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!working) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding()) {
            Text("Add a story", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Paste the link to a story or any of its chapters. Royal Road and the 400+ other sites WebToEpub supports work.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; error = null },
                label = { Text("Story link") },
                placeholder = { Text("https://www.royalroad.com/fiction/…") },
                singleLine = true,
                enabled = !working,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (!working) add() }),
                trailingIcon = {
                    IconButton(onClick = { clipboard.getText()?.text?.let { url = it.trim() } }, enabled = !working) {
                        Icon(Icons.Filled.ContentPaste, "Paste")
                    }
                },
                shape = FieldShape,
                modifier = Modifier.fillMaxWidth(),
            )
            if (working) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingSpinner(Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onImport, enabled = !working) {
                    Icon(ForgeIcons.Import, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import a file")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss, enabled = !working) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { add() }, enabled = url.isNotBlank() && !working, modifier = Modifier.height(48.dp)) { Text("Add") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
