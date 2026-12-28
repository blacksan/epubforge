package com.epubforge.ui.designsystem.component

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt

/**
 * Lets a floating header slide away with the content when scrolling down and return on any scroll up. Attach
 * [connection] around the scrolling content and draw the header in [HidingHeader]. The content keeps its full top
 * padding, so it never jumps; only the header moves.
 */
@Stable
class HeaderScroll internal constructor(offset: Float = 0f, private var scrolled: Float = 0f) {
    /** 0 = fully shown, -[height] = fully hidden, in pixels. */
    var offset by mutableFloatStateOf(offset)
        private set
    internal var height = 0f
    internal var pinned = false

    internal fun onScroll(consumedY: Float, availableY: Float) {
        // Dragging down past the top also counts, so the header always returns, even over a list too short to scroll.
        scrolled = if (availableY > 0f) 0f else (scrolled - consumedY).coerceAtLeast(0f)
        if (!pinned) offset = (offset + consumedY + availableY.coerceAtLeast(0f)).coerceIn(-height, 0f)
    }

    /** Where a half-hidden header should come to rest. Near the top it always shows, or it would leave a gap there. */
    internal fun restingOffset(): Float = if (scrolled < height || offset > -height / 2) 0f else -height

    internal suspend fun moveTo(target: Float) {
        if (offset != target) animate(offset, target) { value, _ -> offset = value }
    }

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            onScroll(consumed.y, available.y)
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!pinned) moveTo(restingOffset())
            return Velocity.Zero
        }
    }

    internal companion object {
        val StateSaver = Saver<HeaderScroll, List<Float>>(
            save = { listOf(it.offset, it.scrolled) },
            restore = { HeaderScroll(it[0], it[1]) },
        )
    }
}

/**
 * State for a header that hides on scroll. While [pinned] (search or selection is active) it stays on screen. It also
 * stays for screen reader users, who would otherwise lose the back button.
 */
@Composable
fun rememberHeaderScroll(pinned: Boolean = false): HeaderScroll {
    val state = rememberSaveable(saver = HeaderScroll.StateSaver) { HeaderScroll() }
    val keep = pinned || touchExplorationOn()
    state.pinned = keep
    LaunchedEffect(keep) { if (keep) state.moveTo(0f) }
    return state
}

@Composable
private fun touchExplorationOn(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var on by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/** Draws [header] moved by [state], over a fade that keeps the status bar readable when content passes under it. */
@Composable
fun HidingHeader(state: HeaderScroll, header: @Composable () -> Unit) {
    val page = MaterialTheme.colorScheme.background
    Box {
        Box(
            Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(0f to page, 0.6f to page.copy(alpha = 0.85f), 1f to page.copy(alpha = 0f))),
        )
        Box(
            Modifier.onSizeChanged { state.height = it.height.toFloat() }
                .offset { IntOffset(0, state.offset.roundToInt()) },
        ) { header() }
    }
}
