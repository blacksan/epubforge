package com.epubforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.epubforge.ui.designsystem.component.FloatingPill
import com.epubforge.ui.designsystem.component.OdinEmphasizedEasing
import com.epubforge.ui.designsystem.component.isDark
import com.epubforge.ui.designsystem.icon.ForgeIcons
import com.epubforge.ui.designsystem.theme.AppTheme

/** The five top-level destinations. */
enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Library("library", "Library", ForgeIcons.Library),
    Updates("updates", "Updates", ForgeIcons.Updates),
    History("history", "History", ForgeIcons.History),
    Downloads("downloads", "Downloads", ForgeIcons.Downloads),
    More("more", "More", ForgeIcons.More),
}

/*
 * Sizing at 360 dp wide, 1.0 font scale: bar 336, inside its 8 dp padding 320; four unselected tabs 4 x 48 = 192;
 * the selected tab gets 128 = 12 + 28 icon + 6 gap + label + 12, so the label has 70 dp. "Downloads" in Outfit SemiBold
 * 14 sp is about 68 dp; at the 1.15 font-scale cap autoSize steps it down to 12 sp before any ellipsis.
 */
private val BAR_SIDE = 12.dp
private val SELECTED_PAD = 12.dp
private val UNSELECTED_PAD = 10.dp
private val LABEL_GAP = 6.dp
private val LABEL_SIZE = 14.sp
private const val MAX_LABEL_FONT_SCALE = 1.15f
internal const val MOVE_MS = 450
internal const val FADE_MS = 220

/** Space kept under tab content for the floating bar: 18 dp gap + 68 dp bar + 10 dp. */
val FloatingBarClearance = 96.dp

/**
 * Phone bottom bar: a floating pill 12 dp from the sides and 18 dp above the gesture bar. Every tab shows its duotone
 * icon; only the selected one shows its label, in a filled pill that grows as the label slides in. [badges] puts a count
 * on a tab's icon (the download queue). TalkBack reads each item as a tab with its name.
 */
@Composable
fun FloatingNavBar(selected: Tab?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier, badges: Map<Tab, Int> = emptyMap()) {
    FloatingPill(
        modifier
            .navigationBarsPadding()
            .padding(start = BAR_SIDE, end = BAR_SIDE, bottom = 18.dp)
            .selectableGroup(),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val on = t == selected
                NavPillItem(t, on, badges[t] ?: 0, onClick = { onSelect(t) }, modifier = if (on) Modifier.weight(1f, fill = false) else Modifier)
            }
        }
    }
}

@Composable
private fun NavPillItem(tab: Tab, selected: Boolean, badge: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val dark = s.isDark()
    val pill = if (dark) s.primary else s.inverseSurface
    val onPill = if (dark) s.onPrimary else s.inverseOnSurface
    val bg by animateColorAsState(if (selected) pill else pill.copy(alpha = 0f), tween(FADE_MS), label = "navPill")
    val fg by animateColorAsState(if (selected) onPill else s.onSurfaceVariant, tween(FADE_MS), label = "navContent")
    val padding by animateDpAsState(if (selected) SELECTED_PAD else UNSELECTED_PAD, tween(MOVE_MS, easing = OdinEmphasizedEasing), label = "navPadding")
    val name = if (badge > 0) "${tab.label}, $badge" else tab.label
    Row(
        modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(bg)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .semantics { contentDescription = name }
            .padding(horizontal = padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgedBox(
            badge = {
                if (badge > 0) Badge(containerColor = s.error, contentColor = s.onError, modifier = Modifier.offset(x = (-2).dp, y = 2.dp)) {
                    Text(if (badge > 99) "99+" else "$badge")
                }
            },
        ) {
            Icon(tab.icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
        }
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(tween(MOVE_MS, easing = OdinEmphasizedEasing), expandFrom = Alignment.Start) + fadeIn(tween(FADE_MS)),
            exit = shrinkHorizontally(tween(MOVE_MS, easing = OdinEmphasizedEasing), shrinkTowards = Alignment.Start) + fadeOut(tween(FADE_MS)),
        ) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = LABEL_SIZE),
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = LABEL_SIZE),
                    modifier = Modifier.padding(start = LABEL_GAP).clearAndSetSemantics {},
                )
            }
        }
    }
}

@Preview(name = "Bottom bar, 360 dp, dark", widthDp = 360, showBackground = true)
@Composable
private fun FloatingNavBarDarkPreview() {
    AppTheme(themeMode = 2, dynamicColor = false) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            FloatingNavBar(selected = Tab.Downloads, onSelect = {}, badges = mapOf(Tab.Downloads to 38))
        }
    }
}

@Preview(name = "Bottom bar, 360 dp, light, font 1.3", widthDp = 360, fontScale = 1.3f, showBackground = true)
@Composable
private fun FloatingNavBarLightPreview() {
    AppTheme(themeMode = 1, dynamicColor = false) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            FloatingNavBar(selected = Tab.Downloads, onSelect = {})
        }
    }
}
