package com.pdfstudio.app

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ── Drag to reorder ─────────────────────────────────────────────────────────

internal class ReorderState<T>(val keyOf: (T) -> Any) {
  val order = mutableStateListOf<T>()
  var dragging by mutableStateOf<Any?>(null)
  var delta by mutableStateOf(Offset.Zero)
  var pointerY = 0f
  val slots = HashMap<Any, Rect>() // each item's slot in the layout, by key

  fun indexOf(k: Any) = order.indexOfFirst { keyOf(it) == k }

  // Moves the dragged item into the slot its centre is over, keeping it under the finger.
  fun settle() {
    val k = dragging ?: return
    val from = indexOf(k)
    val home = slots[k] ?: return
    val centre = home.center + delta
    val target = order.indices.minByOrNull { i -> slots[keyOf(order[i])]?.let { (it.center - centre).getDistanceSquared() } ?: Float.MAX_VALUE } ?: return
    if (target == from) return
    val targetRect = slots[keyOf(order[target])] ?: return
    order.add(target, order.removeAt(from))
    delta -= targetRect.topLeft - home.topLeft
    slots[k] = targetRect // until the next layout pass reports it
  }
}

/**
 * A list or grid whose items can be dragged into a new order: a long press anywhere on an item, or (with `handle`)
 * a drag on the modifier passed to the item's handle. The others slide out of the way.
 */
@Composable
fun <T> Reorderable(
  items: List<T>,
  keyOf: (T) -> Any,
  onReorder: (List<T>) -> Unit,
  modifier: Modifier = Modifier,
  columns: Int = 1,
  gap: Dp = 0.dp,
  handle: Boolean = false,
  item: @Composable (item: T, index: Int, handle: Modifier) -> Unit,
) {
  val state = remember { ReorderState(keyOf) }
  if (state.dragging == null && (state.order.size != items.size || state.order.indices.any { keyOf(state.order[it]) != keyOf(items[it]) })) {
    state.order.clear()
    state.order.addAll(items)
  } else if (state.dragging == null) {
    for (i in items.indices) if (state.order[i] !== items[i]) state.order[i] = items[i] // same keys, newer values
  }
  val reorder by rememberUpdatedState(onReorder)
  val scroll = LocalScreenScroll.current
  val density = LocalDensity.current
  val edge = with(density) { 90.dp.toPx() }

  // Held near the top or bottom of the screen, the page scrolls and the item rides along.
  LaunchedEffect(state.dragging != null) {
    if (state.dragging == null || scroll == null) return@LaunchedEffect
    while (true) {
      withFrameNanos { }
      val win = scroll.window
      val y = state.pointerY
      val speed = when {
        y < win.top + edge -> -(win.top + edge - y) / edge * 22f
        y > win.bottom - edge -> (y - (win.bottom - edge)) / edge * 22f
        else -> 0f
      }
      if (speed != 0f) {
        val used = scroll.state.dispatchRawDelta(speed)
        state.delta += Offset(0f, used)
        state.settle()
      }
    }
  }

  val gapPx = with(density) { gap.roundToPx() }
  Layout(
    modifier = modifier,
    content = {
      state.order.forEachIndexed { index, it ->
        val k = keyOf(it)
        key(k) {
          val dragged = state.dragging == k
          val lift by animateFloatAsState(if (dragged) 1.04f else 1f, tween(90), label = "lift")
          val gesture = Modifier.pointerInput(k) {
            val start = { _: Offset -> state.dragging = k; state.delta = Offset.Zero }
            val end = { if (state.dragging == k) { state.dragging = null; state.delta = Offset.Zero; reorder(state.order.toList()) } }
            val move = { change: androidx.compose.ui.input.pointer.PointerInputChange, amount: Offset ->
              change.consume()
              state.delta += amount
              state.settle()
            }
            if (handle) detectDragGestures(start, end, end, move) else detectDragGesturesAfterLongPress(start, end, end, move)
          }
          Box(
            Modifier
              .zIndex(if (dragged) 1f else 0f)
              .animatePlacement(!dragged)
              .offset { if (dragged) state.delta.round() else IntOffset.Zero }
              // where the lifted item is on screen, for scrolling when it's held near an edge
              .onGloballyPositioned { co -> if (dragged) state.pointerY = co.boundsInWindow().center.y }
              .graphicsLayer { scaleX = lift; scaleY = lift; shadowElevation = if (dragged) 18f else 0f }
              .then(if (handle) Modifier else gesture),
          ) { item(it, index, if (handle) gesture else Modifier) }
        }
      }
    },
  ) { measurables, constraints ->
    val width = constraints.maxWidth
    val cell = (width - gapPx * (columns - 1)) / columns
    val placeables = measurables.map { it.measure(Constraints.fixedWidth(cell.coerceAtLeast(0))) }
    val rows = placeables.chunked(columns)
    val rowH = rows.map { r -> r.maxOf { it.height } }
    val height = rowH.sum() + gapPx * (rows.size - 1).coerceAtLeast(0)
    layout(width, height) {
      var y = 0
      rows.forEachIndexed { r, row ->
        row.forEachIndexed { col, p ->
          val i = r * columns + col
          val x = col * (cell + gapPx)
          state.order.getOrNull(i)?.let { item -> state.slots[keyOf(item)] = Rect(x.toFloat(), y.toFloat(), (x + p.width).toFloat(), (y + p.height).toFloat()) }
          p.place(x, y)
        }
        y += rowH[r] + gapPx
      }
    }
  }
}
