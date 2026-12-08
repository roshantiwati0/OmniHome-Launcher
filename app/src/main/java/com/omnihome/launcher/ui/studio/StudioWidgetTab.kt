package com.omnihome.launcher.ui.studio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.WidgyBackgroundStyle
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwitchRow

private val sizePresets = listOf(
    Triple("Small 2×2", 2, 2),
    Triple("Medium 4×2", 4, 2),
    Triple("Large 4×4", 4, 4),
    Triple("Strip 4×1", 4, 1),
    Triple("Tall 2×4", 2, 4)
)

/** Settings of the whole widget: name, size, light and dark look, background, tap, and editing aids. */
@Composable
fun WidgetTab(
    state: WidgyEditorState,
    maxCols: Int,
    wallpaper: List<Long>,
    appName: String?,
    onPickBackgroundPhoto: () -> Unit,
    onPickApp: () -> Unit
) {
    val draft = state.draft
    val look = state.look
    val id = draft.id

    SectionCard("Name and size") {
        Column(Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { v -> state.commit(state.draft.copy(name = v.take(40)), "$id:name") },
                label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }
        StudioPillRow {
            sizePresets.forEach { (title, cols, rows) ->
                val fits = cols <= maxCols
                StudioPill(title, filled = draft.spanCols == cols && draft.spanRows == rows, enabled = fits) {
                    state.commit(state.draft.copy(spanCols = cols, spanRows = rows))
                }
            }
        }
        ChoiceRow("Width in cells", (1..maxCols).toList(), draft.spanCols.coerceIn(1, maxCols), { "$it" }) {
            state.commit(state.draft.copy(spanCols = it))
        }
        ChoiceRow("Height in cells", (1..4).toList(), draft.spanRows.coerceIn(1, 4), { "$it" }) {
            state.commit(state.draft.copy(spanRows = it))
        }
        StudioHint("A widget already on home keeps its size there. Hold it on home to resize it.")
    }

    SectionCard("Light and dark look") {
        if (draft.darkVariant == null) {
            ClickRow("Add a dark look", "Used while the phone is in dark mode. Starts as a copy of this one.") {
                val d = state.draft
                state.commit(d.copy(darkVariant = d.copy(id = d.id + "_dark", darkVariant = null)))
                state.editDark = true
            }
        } else {
            ChoiceRow("Now editing", listOf(false, true), state.editDark, { if (it) "Dark look" else "Light look" }) {
                state.editDark = it
                state.selectedId = null
                state.multi = emptySet()
            }
            ClickRow("Copy the light look onto the dark one", "Then change only what should differ") {
                val d = state.draft
                state.commit(d.copy(darkVariant = d.copy(id = d.id + "_dark", darkVariant = null)))
            }
            ClickRow("Remove the dark look", "The widget then looks the same in both modes") {
                state.editDark = false
                state.commit(state.draft.copy(darkVariant = null))
            }
        }
    }

    SectionCard(if (state.editDark) "Background of the dark look" else "Background") {
        ChoiceRow(null, WidgyBackgroundStyle.entries, look.backgroundStyle, { it.title }) { style ->
            state.editLook { it.copy(backgroundStyle = style) }
        }
        when (look.backgroundStyle) {
            WidgyBackgroundStyle.TRANSPARENT_CROP -> StudioHint("No background: the wallpaper shows through.")
            WidgyBackgroundStyle.PHOTO -> {
                ClickRow("Choose photo", if (look.bgPhotoUri == null) "No photo yet" else "Photo chosen", onClick = onPickBackgroundPhoto)
                SliderRow("Darken photo", "${(look.bgPhotoDim * 100).toInt()}%", look.bgPhotoDim, 0f..0.9f) { v ->
                    state.editLook("$id:dim") { it.copy(bgPhotoDim = v) }
                }
                StudioColorRow("Colour behind the photo", look.bgColorHex, wallpaper) { c -> state.editLook { it.copy(bgColorHex = c) } }
            }
            else -> StudioColorRow("Colour", look.bgColorHex, wallpaper) { c -> state.editLook { it.copy(bgColorHex = c) } }
        }
        if (look.backgroundStyle == WidgyBackgroundStyle.GRADIENT) {
            StudioColorRow("Second colour", look.bgGradientEndHex, wallpaper) { c -> state.editLook { it.copy(bgGradientEndHex = c) } }
            SliderRow("Direction", "${look.bgGradientAngle.toInt()}°", look.bgGradientAngle, 0f..360f) { v ->
                state.editLook("$id:bga") { it.copy(bgGradientAngle = v) }
            }
        }
        if (look.backgroundStyle == WidgyBackgroundStyle.GLASS) {
            SliderRow("Glass strength", "${(look.backgroundOpacity * 100).toInt()}%", look.backgroundOpacity, 0.05f..0.95f) { v ->
                state.editLook("$id:glass") { it.copy(backgroundOpacity = v) }
            }
        }
        SliderRow("Round corners", "${look.cornerRadiusDp.toInt()}", look.cornerRadiusDp, 0f..60f) { v ->
            state.editLook("$id:corner") { it.copy(cornerRadiusDp = v) }
        }
        SliderRow("Border", if (look.bgStrokeWidthDp <= 0f) "Off" else "%.1f".format(look.bgStrokeWidthDp), look.bgStrokeWidthDp, 0f..8f) { v ->
            state.editLook("$id:border") { it.copy(bgStrokeWidthDp = if (v < 0.25f) 0f else v) }
        }
        if (look.bgStrokeWidthDp > 0f) {
            StudioColorRow("Border colour", look.bgStrokeHex, wallpaper) { c -> state.editLook { it.copy(bgStrokeHex = c) } }
        }
    }

    SectionCard("When the widget is tapped") {
        ChoiceRow(null, GestureAction.entries, draft.tapAction, { it.title }) { action ->
            state.commit(state.draft.copy(tapAction = action))
            if (action == GestureAction.OPEN_APP) onPickApp()
        }
        if (draft.tapAction == GestureAction.OPEN_APP) {
            ClickRow("App", value = appName ?: "Choose", onClick = onPickApp)
        }
        StudioHint("A layer with its own tap wins over this where the two overlap.")
    }

    SectionCard("While editing") {
        SwitchRow("Snap and guide lines", state.snap, "Layers click into line with the widget and with each other") { state.snap = it }
    }
}
