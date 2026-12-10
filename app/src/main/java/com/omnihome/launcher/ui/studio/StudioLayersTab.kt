package com.omnihome.launcher.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.WidgyCondition
import com.omnihome.launcher.data.model.WidgyLayer
import com.omnihome.launcher.data.model.WidgyLayerType
import com.omnihome.launcher.data.model.WidgyShape
import com.omnihome.launcher.ui.components.SectionCard

/** Add layers, and manage the stack: order, hide, lock, copy, delete, group and line up. */
@Composable
fun LayersTab(state: WidgyEditorState, onEdit: () -> Unit) {
    SectionCard("Add a layer") {
        StudioPillRow {
            StudioPill("+ Text") { state.addLayer(newWidgyLayer(WidgyLayerType.TEXT)); onEdit() }
            WidgyShape.entries.forEach { shape ->
                StudioPill("+ ${shape.title}") { state.addLayer(newWidgyLayer(WidgyLayerType.SHAPE, shape)); onEdit() }
            }
        }
        StudioPillRow {
            listOf(
                WidgyLayerType.ICON, WidgyLayerType.PHOTO, WidgyLayerType.RING_PROGRESS, WidgyLayerType.ARC_PROGRESS,
                WidgyLayerType.BAR_PROGRESS, WidgyLayerType.ANALOG_CLOCK, WidgyLayerType.BAR_CHART, WidgyLayerType.TAP_AREA
            ).forEach { type ->
                StudioPill("+ ${type.title}") { state.addLayer(newWidgyLayer(type)); onEdit() }
            }
        }
    }

    val layers = state.layers
    SectionCard("Layers, the top one is in front") {
        StudioPillRow {
            if (!state.multiMode) {
                StudioPill("Select several", enabled = layers.size > 1) {
                    state.multi = emptySet()
                    state.multiMode = true
                }
            } else {
                StudioPill("Done", filled = true) {
                    state.multiMode = false
                    state.multi = emptySet()
                }
                StudioPill("All") { state.multi = layers.map { it.id }.toSet() }
            }
        }
        if (state.multiMode) MultiActions(state)
        if (layers.isEmpty()) {
            Text("No layers yet. Add one above.", color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        }
        val groupNumbers = layers.mapNotNull { it.groupId }.distinct()
        layers.asReversed().forEach { layer ->
            val groupNumber = layer.groupId?.let { groupNumbers.indexOf(it) + 1 } ?: 0
            LayerRow(state, layer, layers.indexOf(layer), layers.lastIndex, groupNumber, onEdit)
        }
    }
}

@Composable
private fun MultiActions(state: WidgyEditorState) {
    val picked = state.multi
    val chosen = state.layers.filter { it.id in picked }
    val some = chosen.isNotEmpty()
    val two = chosen.size >= 2
    val three = chosen.size >= 3
    StudioHint(
        if (some) "${chosen.size} selected. Drag one on the preview to move them all."
        else "Tick layers below, or tap them on the preview."
    )
    StudioPillRow {
        StudioPill("Group", enabled = two) {
            val gid = LayoutSeeder.newId("g")
            state.editLayers(picked) { it.copy(groupId = gid) }
        }
        StudioPill("Ungroup", enabled = chosen.any { it.groupId != null }) { state.editLayers(picked) { it.copy(groupId = null) } }
        StudioPill("Duplicate", enabled = some) { state.duplicate(picked) }
        StudioPill("Paste style", enabled = some && state.copiedStyle != null) { state.pasteLayerStyle(picked) }
        StudioPill("Hide", enabled = some) { state.editLayers(picked) { it.copy(visible = false) } }
        StudioPill("Show", enabled = some) { state.editLayers(picked) { it.copy(visible = true) } }
        StudioPill("Lock", enabled = some) { state.editLayers(picked) { it.copy(locked = true) } }
        StudioPill("Unlock", enabled = some) { state.editLayers(picked) { it.copy(locked = false) } }
        StudioPill("Delete", enabled = some) { state.delete(picked) }
    }
    StudioPillRow {
        StudioPill("Same left-right", enabled = two) {
            val x = chosen.map { it.xFraction }.average().toFloat()
            state.editLayers(picked) { it.copy(xFraction = x) }
        }
        StudioPill("Same up-down", enabled = two) {
            val y = chosen.map { it.yFraction }.average().toFloat()
            state.editLayers(picked) { it.copy(yFraction = y) }
        }
        StudioPill("Spread across", enabled = three) {
            val sorted = chosen.sortedBy { it.xFraction }
            val from = sorted.first().xFraction
            val step = (sorted.last().xFraction - from) / (sorted.size - 1)
            val places = sorted.mapIndexed { i, l -> l.id to from + step * i }.toMap()
            state.editLayers(picked) { it.copy(xFraction = places[it.id] ?: it.xFraction) }
        }
        StudioPill("Spread down", enabled = three) {
            val sorted = chosen.sortedBy { it.yFraction }
            val from = sorted.first().yFraction
            val step = (sorted.last().yFraction - from) / (sorted.size - 1)
            val places = sorted.mapIndexed { i, l -> l.id to from + step * i }.toMap()
            state.editLayers(picked) { it.copy(yFraction = places[it.id] ?: it.yFraction) }
        }
    }
}

@Composable
private fun LayerRow(state: WidgyEditorState, layer: WidgyLayer, index: Int, lastIndex: Int, groupNumber: Int, onEdit: () -> Unit) {
    val id = layer.id
    val ticked = id in state.multi
    val isSelected = if (state.multiMode) ticked else id == state.selectedId
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) Color(0x330A84FF) else Color.Transparent)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (state.multiMode) state.multi = if (ticked) state.multi - id else state.multi + id
                    else state.selectedId = id
                }
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            if (state.multiMode) {
                Icon(
                    if (ticked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = if (ticked) Color(0xFF0A84FF) else Color(0xFF64748B),
                    modifier = Modifier.padding(end = 10.dp).size(22.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(layer.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val notes = buildList {
                    add(if (layer.type == WidgyLayerType.SHAPE) layer.shape.title else layer.type.title)
                    if (groupNumber > 0) add("Group $groupNumber")
                    if (layer.visibleWhen != WidgyCondition.ALWAYS) add("When: ${layer.visibleWhen.title}")
                }
                Text(notes.joinToString("  •  "), color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StudioIconButton(
                if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                if (layer.visible) "Hide" else "Show"
            ) { state.editLayer(id) { it.copy(visible = !it.visible) } }
            StudioIconButton(
                if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                if (layer.locked) "Unlock" else "Lock",
                tint = if (layer.locked) Color(0xFFFFD60A) else Color.White
            ) { state.editLayer(id) { it.copy(locked = !it.locked) } }
        }
        if (isSelected && !state.multiMode) {
            StudioPillRow {
                StudioPill("Edit", filled = true, onClick = onEdit)
                StudioPill("Copy style") { state.copyLayerStyle(layer) }
                if (state.copiedStyle != null) {
                    StudioPill("Paste style") { state.pasteLayerStyle(setOf(id)) }
                }
                StudioPill("Forward", enabled = index < lastIndex) { state.reorder(id, index + 1) }
                StudioPill("Back", enabled = index > 0) { state.reorder(id, index - 1) }
                StudioPill("To front", enabled = index < lastIndex) { state.reorder(id, lastIndex) }
                StudioPill("To back", enabled = index > 0) { state.reorder(id, 0) }
                StudioPill("Duplicate") { state.duplicate(setOf(id)) }
                StudioPill("Delete") { state.delete(setOf(id)) }
            }
        }
    }
}
