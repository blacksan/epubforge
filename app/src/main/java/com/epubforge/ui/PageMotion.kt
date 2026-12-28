package com.epubforge.ui

import android.app.Activity
import android.os.Build
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.epubforge.R
import com.epubforge.ui.designsystem.component.OdinEmphasizedEasing

/**
 * "Slide over": a new page slides in on top from the right while the one below drifts back a little and dims;
 * back does the reverse. res/anim/page_*.xml is the same movement for the reader, which is its own activity.
 */
internal object PageMotion {
    const val MS = 400
    private const val DRIFT = 0.26f
    private const val DIMMED = 0.55f
    private val move = tween<IntOffset>(MS, easing = OdinEmphasizedEasing)
    private val dim = tween<Float>(MS, easing = OdinEmphasizedEasing)

    val openTop = slideInHorizontally(move) { it }
    val openBelow = slideOutHorizontally(move) { -(it * DRIFT).toInt() } + fadeOut(dim, targetAlpha = DIMMED)
    val backBelow = slideInHorizontally(move) { -(it * DRIFT).toInt() } + fadeIn(dim, initialAlpha = DIMMED)
    val backTop = slideOutHorizontally(move) { it }
}

/** A soft shadow just outside the left edge: off screen at rest, over the page below while sliding. */
internal fun Modifier.pageEdgeShadow(): Modifier = drawBehind {
    val w = 28.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f)), startX = -w, endX = 0f),
        topLeft = Offset(-w, 0f), size = Size(w, size.height),
    )
}

/** Gives an activity opened over the app the same movement. Call it from onCreate, before the first frame. */
internal fun Activity.slideOverOnOpen() {
    if (Build.VERSION.SDK_INT >= 34) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.page_open_top, R.anim.page_open_below, android.graphics.Color.BLACK)
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.page_back_below, R.anim.page_back_top, android.graphics.Color.BLACK)
    } else @Suppress("DEPRECATION") overridePendingTransition(R.anim.page_open_top, R.anim.page_open_below)
}

/** The way back on Android 13 and older; call it after finish(). Newer versions already know it from [slideOverOnOpen]. */
internal fun Activity.slideOverOnFinish() {
    if (Build.VERSION.SDK_INT < 34) @Suppress("DEPRECATION") overridePendingTransition(R.anim.page_back_below, R.anim.page_back_top)
}
