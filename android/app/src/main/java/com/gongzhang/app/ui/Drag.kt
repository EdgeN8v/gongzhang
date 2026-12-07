package com.gongzhang.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** The scroll of the page or dialog around a draggable list, so carrying something to its edge scrolls it. */
val LocalDragScroll = compositionLocalOf<ScrollState?> { null }

// Same feel as the HomeHub cards: the others glide aside, the carried one floats, and settles into the gap on release.
private val Glide = CubicBezierEasing(.2f, .8f, .25f, 1f)
private const val GLIDE_MS = 280

/** Where one item sits, and how far from there it is drawn. */
class DragSlot {
    var rect by mutableStateOf<Rect?>(null)
    val shift = Animatable(Offset.Zero, Offset.VectorConverter)
    val lift = Animatable(0f)
}

class DragOrder<T> {
    var keys by mutableStateOf(emptyList<T>())
    var dragging by mutableStateOf<T?>(null)
    var settling by mutableStateOf<T?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var grab = Offset.Zero
    var area: LayoutCoordinates? = null
    lateinit var scope: CoroutineScope
    private var lockUntil = 0L
    private val slots = HashMap<T, DragSlot>()

    fun slot(key: T) = slots.getOrPut(key) { DragSlot() }
    fun onTop(key: T) = dragging == key || settling == key

    /** An item was laid out somewhere (possibly new): draw it where it was and let it glide over. */
    fun placed(key: T, rect: Rect) {
        val s = slot(key)
        val old = s.rect
        s.rect = rect
        val moved = (old ?: return).topLeft - rect.topLeft
        if (moved.getDistance() < 1f || dragging == key) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            s.shift.snapTo(s.shift.value + moved)
            s.shift.animateTo(Offset.Zero, tween(GLIDE_MS, easing = Glide))
        }
    }

    private fun at(p: Offset) = keys.firstOrNull { slot(it).rect?.contains(p) == true }

    fun start(p: Offset): Boolean {
        val key = at(p) ?: return false
        dragging = key
        finger = p
        grab = p - slot(key).rect!!.topLeft
        scope.launch { slot(key).lift.animateTo(1f, tween(150)) }
        return true
    }

    /** The finger is at [finger]: whatever is under it gives up its place. */
    fun reorder() {
        val held = dragging ?: return
        val over = at(finger) ?: return
        val now = System.currentTimeMillis()
        if (over == held || now < lockUntil) return
        lockUntil = now + 220            // let the slide get going, else two items keep swapping under the finger
        val to = keys.indexOf(over)
        keys = keys.toMutableList().also { it.remove(held); it.add(to, held) }
    }

    fun end(drop: (List<T>) -> Unit) {
        val held = dragging ?: return
        val s = slot(held)
        val from = finger - grab - (s.rect?.topLeft ?: Offset.Zero)
        settling = held
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            s.shift.snapTo(from)
            dragging = null
            launch { s.lift.animateTo(0f, tween(200)) }
            s.shift.animateTo(Offset.Zero, tween(200, easing = Glide))
            if (settling == held) settling = null
        }
        drop(keys)
    }
}

@Composable
fun <T> rememberDragOrder(keys: List<T>): DragOrder<T> {
    val state = remember { DragOrder<T>() }
    state.scope = rememberCoroutineScope()
    if (state.dragging == null && state.keys != keys) state.keys = keys
    return state
}

/** On the container of the items. */
@Composable
fun <T> Modifier.dragArea(state: DragOrder<T>, onDrop: (List<T>) -> Unit): Modifier {
    val drop by rememberUpdatedState(onDrop)
    val haptic = LocalHapticFeedback.current
    val scroll = LocalDragScroll.current
    val edge = with(LocalDensity.current) { 64.dp.toPx() }
    // Carried to the top or bottom of what can be seen: scroll, the faster the closer.
    LaunchedEffect(state.dragging != null) {
        while (state.dragging != null && scroll != null) {
            withFrameNanos { }
            val area = state.area?.takeIf { it.isAttached } ?: continue
            val seen = area.boundsInWindow()
            val top = area.positionInWindow().y
            val y = top + state.finger.y
            val speed = when {
                y < seen.top + edge && seen.top > top + 1 -> -(seen.top + edge - y) / 5
                y > seen.bottom - edge && seen.bottom < top + area.size.height - 1 -> (y - seen.bottom + edge) / 5
                else -> 0f
            }
            if (speed != 0f) {
                state.finger += Offset(0f, scroll.scrollBy(speed))
                state.reorder()
            }
        }
    }
    return onGloballyPositioned { state.area = it }.pointerInput(state) {
        detectDragGesturesAfterLongPress(
            onDragStart = { p -> if (state.start(p)) haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDrag = { change, amount -> change.consume(); state.finger += amount; state.reorder() },
            onDragEnd = { state.end(drop) }, onDragCancel = { state.end(drop) },
        )
    }
}

/** On each item: a dashed gap where it will land, the item itself floating or gliding above it. */
@Composable
fun <T> Modifier.dragItem(state: DragOrder<T>, key: T): Modifier {
    val slot = state.slot(key)
    val gap = MaterialTheme.colorScheme.primary.copy(alpha = .45f)
    val paper = MaterialTheme.colorScheme.surface
    // The gap is drawn first, and zIndex sits between it and the layer, so the gap stays put while the layer moves.
    return drawBehind {
            if (state.dragging == key) drawRoundRect(gap, cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
        }
        .zIndex(if (state.onTop(key)) 1f else 0f)
        .onGloballyPositioned { c -> state.area?.let { a -> if (a.isAttached) state.placed(key, Rect(a.localPositionOf(c, Offset.Zero), c.size.toSize())) } }
        .graphicsLayer {
            val t = if (state.dragging == key) state.finger - state.grab - (slot.rect?.topLeft ?: Offset.Zero) else slot.shift.value
            val up = slot.lift.value
            translationX = t.x; translationY = t.y
            scaleX = 1f + .06f * up; scaleY = 1f + .06f * up
            shadowElevation = 14.dp.toPx() * up
            shape = RoundedCornerShape(10.dp)
        }
        .drawBehind { if (slot.lift.value > 0f) drawRoundRect(paper, cornerRadius = CornerRadius(10.dp.toPx())) }
}
