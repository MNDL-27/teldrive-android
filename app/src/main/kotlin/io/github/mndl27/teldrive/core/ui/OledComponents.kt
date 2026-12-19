package io.github.mndl27.teldrive.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import kotlin.math.roundToInt

/**
 * Inset grouped container matching Apple Files / iOS Settings luminance stepping without heavy
 * borders.
 */
@Composable
internal fun OledGroupedCard(
    modifier: Modifier = Modifier,
    containerColor: Color = TeldriveTheme.colors.surfaceGrouped,
    contentColor: Color = TeldriveTheme.colors.textPrimary,
    shape: Shape = RoundedCornerShape(18.dp),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** Subtle `0.5.dp` hairline divider aligned with row text so leading icons stay unobstructed. */
@Composable
internal fun OledInsetDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp,
    endIndent: Dp = 0.dp,
    color: Color = TeldriveTheme.colors.divider,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent, end = endIndent),
        thickness = 0.5.dp,
        color = color,
    )
}

/**
 * iOS-style segmented control with a spring-animated sliding thumb, `48.dp` accessible touch
 * targets, and subtle haptic feedback on selection changes.
 */
@Composable
internal fun <T> IosSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (options.isEmpty()) return
    val colors = TeldriveTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val count = options.size
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    var trackSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(
        modifier = modifier.alpha(if (enabled) 1f else 0.55f),
        contentAlignment = Alignment.Center,
    ) {
        val innerPadding = 2.dp
        val availableWidth = (maxWidth - innerPadding * 2).coerceAtLeast(0.dp)
        val segmentWidth = availableWidth / count
        val thumbOffset by
            animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "iosSegmentedThumb",
            )
        val trackHeightDp = with(density) { trackSize.height.toDp() }
        val hitHeight = trackHeightDp.coerceAtLeast(48.dp)
        val thumbHeight = (trackHeightDp - innerPadding * 2).coerceAtLeast(28.dp)

        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .onSizeChanged { trackSize = it }
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.segmentedTrack)
                    .padding(innerPadding),
        ) {
            Box(
                modifier =
                    Modifier.offset { IntOffset(thumbOffset.toPx().roundToInt(), 0) }
                        .width(segmentWidth)
                        .height(thumbHeight)
                        .then(
                            if (colors.isDark) Modifier
                            else Modifier.shadow(1.dp, RoundedCornerShape(7.dp), clip = false),
                        )
                        .background(colors.segmentedThumb, RoundedCornerShape(7.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { option ->
                    val isSelected = option == selected
                    Box(
                        modifier =
                            Modifier.weight(1f)
                                .heightIn(min = 28.dp)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label(option),
                            modifier = Modifier.clearAndSetSemantics {},
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Transparent >=48dp interactive slots preserve the compact 32dp track visually while
        // keeping every segment easy to tap and individually focusable in TalkBack.
        Row(
            modifier = Modifier.fillMaxWidth().height(hitHeight).semantics { selectableGroup() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val optionLabel = label(option)
                Box(
                    modifier =
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(9.dp))
                            .selectable(
                                selected = isSelected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(
                                            HapticFeedbackType.TextHandleMove,
                                        )
                                        onSelect(option)
                                    }
                                },
                            )
                            .semantics { contentDescription = optionLabel },
                )
            }
        }
    }
}

/**
 * iOS-style pill switch (`51.dp x 31.dp`) with spring thumb travel and clear unchecked outline.
 *
 * When embedded inside a full-row `toggleable` container (like the Settings Dynamic Color row), set
 * [decorative] = `true` so TalkBack focuses the parent row once instead of twice.
 */
@Composable
internal fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    decorative: Boolean = false,
) {
    val colors = TeldriveTheme.colors
    val haptic = LocalHapticFeedback.current
    val trackColor by
        animateColorAsState(
            targetValue = if (checked) colors.green else colors.switchTrackUnchecked,
            animationSpec = tween(durationMillis = 180),
            label = "iosSwitchTrack",
        )
    val thumbOffset by
        animateDpAsState(
            targetValue = if (checked) 22.dp else 2.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "iosSwitchThumb",
        )

    val containerModifier =
        if (decorative) {
            modifier.clearAndSetSemantics {}
        } else {
            modifier
                .defaultMinSize(minWidth = 51.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckedChange(next)
                    },
                )
        }

    Box(
        modifier = containerModifier.alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(width = 51.dp, height = 31.dp)
                    .clip(CircleShape)
                    .background(trackColor)
                    .then(
                        if (checked) Modifier
                        else Modifier.border(1.dp, colors.switchBorderUnchecked, CircleShape),
                    ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier =
                    Modifier.offset { IntOffset(thumbOffset.toPx().roundToInt(), 0) }
                        .size(27.dp)
                        .shadow(1.5.dp, CircleShape, clip = false)
                        .background(Color.White, CircleShape)
                        .border(0.5.dp, Color(0x33000000), CircleShape),
            )
        }
    }
}

/** Rounded-square iOS Settings icon badge (`30.dp` default or `48.dp` hero card). */
@Composable
internal fun SettingsIconBadge(
    @DrawableRes iconRes: Int,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    cornerRadius: Dp = 8.dp,
    iconSize: Dp = 18.dp,
    iconTint: Color = Color.White,
) {
    SettingsIconBadge(
        iconRes = iconRes,
        backgroundBrush = Brush.linearGradient(listOf(backgroundColor, backgroundColor)),
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        iconSize = iconSize,
        iconTint = iconTint,
    )
}

@Composable
internal fun SettingsIconBadge(
    @DrawableRes iconRes: Int,
    backgroundBrush: Brush,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    cornerRadius: Dp = 8.dp,
    iconSize: Dp = 18.dp,
    iconTint: Color = Color.White,
) {
    Box(
        modifier =
            modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(backgroundBrush)
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Six shimmer placeholder rows inside an [OledGroupedCard] matching the exact `60.dp` file row
 * geometry to prevent jarring layout jumps while a folder loads.
 */
@Composable
internal fun OledShimmerList(
    loadingDescription: String,
    modifier: Modifier = Modifier,
    rowCount: Int = 6,
) {
    val colors = TeldriveTheme.colors
    val transition = rememberInfiniteTransition(label = "oledShimmer")
    val phase by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "shimmerPhase",
        )
    val shimmerBrush =
        Brush.linearGradient(
            colors = listOf(colors.shimmerBase, colors.shimmerHighlight, colors.shimmerBase),
            start = Offset(x = -300f + phase * 1100f, y = 0f),
            end = Offset(x = phase * 1100f, y = 120f),
        )
    val widths = remember {
        listOf(
            0.58f to 0.34f,
            0.72f to 0.42f,
            0.46f to 0.30f,
            0.66f to 0.38f,
            0.54f to 0.28f,
            0.62f to 0.36f,
        )
    }

    OledGroupedCard(
        modifier =
            modifier.announceChanges().semantics(mergeDescendants = true) {
                contentDescription = loadingDescription
            },
    ) {
        repeat(rowCount) { index ->
            val (titleFraction, subtitleFraction) = widths[index % widths.size]
            ShimmerPlaceholderRow(
                brush = shimmerBrush,
                titleWidthFraction = titleFraction,
                subtitleWidthFraction = subtitleFraction,
            )
            if (index < rowCount - 1) {
                OledInsetDivider(startIndent = 60.dp)
            }
        }
    }
}

@Composable
internal fun ShimmerPlaceholderRow(
    brush: Brush,
    titleWidthFraction: Float,
    subtitleWidthFraction: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 14.dp)
                .clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(brush))
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxWidth(titleWidthFraction)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush),
            )
            Box(
                modifier =
                    Modifier.fillMaxWidth(subtitleFraction)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush),
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(brush))
    }
}
