package com.wisenhance.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------- scaffolding

@Composable
fun IosLargeTitleScaffold(
    title: String,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val p = Ios.palette
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val threshold = with(density) { 56.dp.toPx() }
    val collapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / threshold).coerceIn(0f, 1f)
        }
    }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(Modifier.fillMaxSize().background(p.background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset + 4.dp, bottom = 28.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = title,
                        style = IosText.LargeTitle,
                        color = p.label,
                        modifier = Modifier.weight(1f),
                    )
                    trailing?.invoke(this)
                }
            }
            content()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.background.copy(alpha = collapse))
                .statusBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = title,
                    style = IosText.Headline,
                    color = p.label.copy(alpha = collapse),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(p.separator.copy(alpha = p.separator.alpha * collapse)),
            )
        }
    }
}

// --------------------------------------------------------------------- layout

@Composable
fun IosSection(
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = Ios.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(if (header != null) 18.dp else 10.dp))
        if (header != null) {
            Text(
                text = header.uppercase(),
                style = IosText.SectionHeader,
                color = p.secondaryLabel,
                modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.card),
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                style = IosText.Footnote,
                color = p.secondaryLabel,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp),
            )
        }
    }
}

@Composable
fun IosDivider(startIndent: Dp = 16.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(Ios.palette.separator),
    )
}

@Composable
fun IosRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    titleColor: Color? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val p = Ios.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = if (pressed) p.fill else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "rowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint ?: p.blue,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = IosText.Body, color = titleColor ?: p.label)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = IosText.Footnote,
                    color = p.secondaryLabel,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = IosIcons.ChevronRight,
                contentDescription = null,
                tint = p.tertiaryLabel,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

// ------------------------------------------------------------------ controls

@Composable
fun IosSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = Ios.palette
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(p.fill)
            .padding(2.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val offset by animateDpAsState(
            targetValue = segmentWidth * selected,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            label = "segment",
        )
        Box(
            Modifier
                .offset(x = offset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(2.dp, RoundedCornerShape(7.dp))
                .clip(RoundedCornerShape(7.dp))
                .background(p.card),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = IosText.Subhead.copy(
                            fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (index == selected) p.label else p.secondaryLabel,
                    )
                }
            }
        }
    }
}

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val p = Ios.palette
    val knob by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "switch",
    )
    val trackWidth = 51.dp
    val trackHeight = 31.dp
    val knobSize = 27.dp
    val trackColor = lerp(if (p.isDark) p.raised else p.fill, p.green, knob)
    Box(
        modifier = Modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
            ) { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = (trackWidth - knobSize - 2.dp) * knob + 2.dp, y = 2.dp)
                .size(knobSize)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

enum class IosButtonKind { Filled, Tinted, Plain, Destructive }

@Composable
fun IosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    kind: IosButtonKind = IosButtonKind.Filled,
    icon: ImageVector? = null,
    progress: Float? = null,
) {
    val p = Ios.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessHigh),
        label = "btnScale",
    )
    val base = when (kind) {
        IosButtonKind.Filled -> p.blue
        IosButtonKind.Destructive -> p.red
        IosButtonKind.Tinted -> p.blue.copy(alpha = 0.14f)
        IosButtonKind.Plain -> Color.Transparent
    }
    val contentColor = when (kind) {
        IosButtonKind.Filled, IosButtonKind.Destructive -> Color.White
        IosButtonKind.Tinted, IosButtonKind.Plain -> p.blue
    }
    val background = if (enabled) base else base.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = 0.18f)),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = IosText.Headline,
                color = contentColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ------------------------------------------------------------------- progress

@Composable
fun IosProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p = Ios.palette
    val fill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow),
        label = "progress",
    )
    // Nothing measurable yet — the model load and the first tile are silent, so
    // sweep a segment instead of sitting at 0% looking dead.
    val indeterminate = progress <= 0f
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(p.fill),
    ) {
        if (indeterminate) {
            val travel = maxWidth * 0.7f
            val transition = rememberInfiniteTransition(label = "sweep")
            val shift by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100, easing = LinearEasing),
                ),
                label = "sweepShift",
            )
            Box(
                Modifier
                    .width(maxWidth * 0.3f)
                    .fillMaxHeight()
                    .offset(x = travel * shift)
                    .clip(CircleShape)
                    .background(p.blue.copy(alpha = 0.55f)),
            )
        } else {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill)
                    .clip(CircleShape)
                    .background(p.blue),
            )
        }
    }
}

// ------------------------------------------------------------------- tab bar
data class IosTab(val label: String, val icon: ImageVector)

@Composable
fun IosTabBar(
    tabs: List<IosTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val p = Ios.palette
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.card),
    ) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.separator))
        Row(Modifier.fillMaxWidth().height(52.dp)) {
            tabs.forEachIndexed { index, tab ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (active) p.blue else p.secondaryLabel,
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = IosText.Caption,
                        color = if (active) p.blue else p.secondaryLabel,
                    )
                }
            }
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}
