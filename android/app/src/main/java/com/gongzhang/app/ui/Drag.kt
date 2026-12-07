package com.gongzhang.app.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex

/** Long-press an item and drag it over another to take its place. Works for a list or a grid; the new order is reported on release. */
class DragOrder<T> {
    var keys by mutableStateOf(emptyList<T>())
    var dragging by mutableStateOf<T?>(null)
    var area: LayoutCoordinates? = null
    val items = HashMap<T, LayoutCoordinates>()
}

@Composable
fun <T> rememberDragOrder(keys: List<T>): DragOrder<T> {
    val state = remember { DragOrder<T>() }
    if (state.dragging == null && state.keys != keys) state.keys = keys
    return state
}

/** On the container of the items. */
@Composable
fun <T> Modifier.dragArea(state: DragOrder<T>, onDrop: (List<T>) -> Unit): Modifier {
    val drop by rememberUpdatedState(onDrop)
    val haptic = LocalHapticFeedback.current
    return onGloballyPositioned { state.area = it }.pointerInput(state) {
        var last: T? = null
        fun at(p: androidx.compose.ui.geometry.Offset): T? {
            val area = state.area ?: return null
            return state.keys.firstOrNull { k -> state.items[k]?.let { it.isAttached && area.localBoundingBoxOf(it).contains(p) } == true }
        }
        fun end() {
            if (state.dragging != null) drop(state.keys)
            state.dragging = null
        }
        detectDragGesturesAfterLongPress(
            onDragStart = { p -> state.dragging = at(p); last = state.dragging; if (state.dragging != null) haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDrag = { change, _ ->
                change.consume()
                val held = state.dragging ?: return@detectDragGesturesAfterLongPress
                val over = at(change.position)
                if (over != null && over != last && over != held) {
                    val to = state.keys.indexOf(over)
                    state.keys = state.keys.toMutableList().also { it.remove(held); it.add(to, held) }
                }
                last = over
            },
            onDragEnd = { end() }, onDragCancel = { end() },
        )
    }
}

/** On each item: remembers where it is and lifts it while held. */
fun <T> Modifier.dragItem(state: DragOrder<T>, key: T): Modifier =
    zIndex(if (state.dragging == key) 1f else 0f)
        .graphicsLayer { if (state.dragging == key) { scaleX = 1.05f; scaleY = 1.05f; alpha = .75f } }
        .onGloballyPositioned { state.items[key] = it }
