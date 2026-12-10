package com.omnihome.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.ui.theme.LocalOmniTokens

/** Full-screen panel with a title, optional back arrow, and a close button, used by settings, studio and the widget screens. */
@Composable
fun FullSheet(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xF7090B12))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (onBack != null) 8.dp else 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
        ) {
            if (onBack != null) {
                Icon(
                    Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                        .padding(10.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
            Icon(
                Icons.Rounded.Close, "Close", tint = Color.White,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(10.dp)
            )
        }
        content()
    }
}

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title.uppercase(),
                color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF151824))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                .padding(vertical = 4.dp),
            content = content
        )
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ClickRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    titleColor: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = titleColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (value != null) {
            Text(value, color = Color(0xFF94A3B8), fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF64748B), modifier = Modifier.size(20.dp))
    }
}

/** A title with a row of pills to choose one value from. */
@Composable
fun <T> ChoiceRow(title: String?, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val tokens = LocalOmniTokens.current
    Column(Modifier.padding(vertical = 8.dp)) {
        if (title != null) {
            Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            options.forEach { option ->
                val active = option == selected
                Text(
                    label(option),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color(0x1FFFFFFF))
                        .clickable { onSelect(option) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onFinished: () -> Unit = {},
    onChange: (Float) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row {
            Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = Color(0xFF94A3B8), fontSize = 13.sp)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps, onValueChangeFinished = onFinished)
    }
}

@Composable
fun PillTabs(tabs: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val tokens = LocalOmniTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        tabs.forEachIndexed { i, tab ->
            val active = i == selected
            Text(
                tab,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color(0x1FFFFFFF))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    }
}

val SwatchColors: List<Long> = listOf(
    0xFFFFFFFF, 0xFFF5F5F0, 0xFF8E8E93, 0xFF1C1F2E, 0xFF1C1C1E, 0xFF000000,
    0xFFFF3B30, 0xFFFF9500, 0xFFFFD60A, 0xFF34C759, 0xFF00C7BE, 0xFF22D3EE,
    0xFF0A84FF, 0xFF2563EB, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF2D55, 0xFFA2845E
)

@Composable
fun SwatchRow(title: String, selected: Long, colors: List<Long> = SwatchColors, onPick: (Long) -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            colors.forEach { c ->
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(if (c == selected) 3.dp else 1.dp, if (c == selected) Color(0xFF0A84FF) else Color(0x55FFFFFF), CircleShape)
                        .clickable { onPick(c) }
                )
            }
        }
    }
}
