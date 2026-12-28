package com.epubforge.ui.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.epubforge.ui.designsystem.theme.AppTheme

/** Inner padding of cards. */
val CardPadding = PaddingValues(16.dp)

/** Expressive indeterminate indicator for loading states. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingSpinner(modifier: Modifier = Modifier) {
    LoadingIndicator(modifier)
}

@Composable
fun CenteredLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingSpinner() }
}

/**
 * Screen frame of the design: the page colour, a floating [topBar] (usually [PillTopBar]) and content padded so it clears
 * the header, the floating bottom bar ([LocalFloatingBarInsets]) and the gesture bar. [content] gets that padding and
 * should apply it inside its scrolling area: the header slides away on scroll unless [pinHeader] is set.
 */
@Composable
fun ScreenScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: SnackbarHostState? = null,
    pinHeader: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val header = rememberHeaderScroll(pinHeader)
    val bar = LocalFloatingBarInsets.current
    // Scaffold already lifts the FAB and snackbar above the gesture bar; add only the floating bar's own height.
    val aboveBar = (bar.asPaddingValues().calculateBottomPadding() - WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()).coerceAtLeast(0.dp)
    Scaffold(
        modifier = modifier.nestedScroll(header.connection),
        topBar = { HidingHeader(header, topBar) },
        floatingActionButton = { Box(Modifier.padding(bottom = aboveBar)) { floatingActionButton() } },
        snackbarHost = { if (snackbarHost != null) SnackbarHost(snackbarHost, Modifier.padding(bottom = aboveBar)) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        val dir = LocalLayoutDirection.current
        val barBottom = bar.asPaddingValues().calculateBottomPadding()
        content(
            PaddingValues(
                start = inner.calculateStartPadding(dir),
                end = inner.calculateEndPadding(dir),
                top = inner.calculateTopPadding(),
                bottom = maxOf(inner.calculateBottomPadding(), barBottom),
            ),
        )
    }
}

/**
 * Pull to refresh for screens under the floating header: the indicator comes down from below the header
 * ([topPadding]) instead of hiding behind it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeaderPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topPadding),
            )
        },
        content = content,
    )
}

/** Empty or no-results state: a large duotone icon in a tinted circle, a title and a line of help. */
@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TintedIcon(icon, MaterialTheme.colorScheme.primary, size = 96.dp, iconSize = 48.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** Small overline label: 11 sp, upper case, letter-spaced, muted (section labels, tile headings). */
@Composable
fun OverlineLabel(text: String, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val locale = LocalConfiguration.current.locales[0]
    Text(
        text.uppercase(locale),
        modifier = modifier.semantics { contentDescription = text },
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A section label between cards, read as a heading by TalkBack. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    OverlineLabel(text, modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp).semantics { heading() })
}

/** Selected pill colours (bottom bar, chips, badges): primary in dark, the ink inverse surface in light. */
@Composable
fun selectedPillColors(): Pair<Color, Color> {
    val s = MaterialTheme.colorScheme
    return if (s.isDark()) s.primary to s.onPrimary else s.inverseSurface to s.inverseOnSurface
}

/**
 * Filter chip as a fully round pill. Unselected: the highest container tone with a 1 dp `outline` border drawn by the chip
 * (3:1 or better). Selected: [selectedPillColors].
 */
@Composable
fun PillChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val s = MaterialTheme.colorScheme
    val (on, onOn) = selectedPillColors()
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.heightIn(min = 38.dp),
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = s.surfaceContainerHighest,
            labelColor = s.onSurface,
            iconColor = s.onSurfaceVariant,
            selectedContainerColor = on,
            selectedLabelColor = onOn,
            selectedLeadingIconColor = onOn,
            selectedTrailingIconColor = onOn,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = s.outline,
            selectedBorderColor = Color.Transparent,
        ),
    )
}

/** Label for a chip: always one line. */
@Composable
fun ChipLabel(text: String) {
    Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

/** A small count pill in the selected colours (unread chapters on covers, queue size). */
@Composable
fun CountPill(count: Int, modifier: Modifier = Modifier) {
    val (bg, fg) = selectedPillColors()
    Box(
        modifier.heightIn(min = 22.dp).background(bg, CircleShape).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("$count", style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }
}

/** A tinted status pill (Ongoing, Completed, a chapter count). */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 26.dp).background(color.copy(alpha = 0.15f), CircleShape).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Success colour, for done and downloaded states. */
val successColor: Color
    @Composable get() = AppTheme.extended.success

/** A destructive action: outlined, with error-coloured content. */
@Composable
fun DangerButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        content = content,
    )
}

/** Tonal button tone inside cards: visible on white cards in light and on raised cards in dark. */
@Composable
fun tonalButtonColors() = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
