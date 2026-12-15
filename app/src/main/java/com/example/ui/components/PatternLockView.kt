package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VaultThemeColors
import kotlin.math.hypot

@Composable
fun PatternLockView(
  onPatternComplete: (List<Int>) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isError: Boolean = false,
  maxGridSize: Dp = 288.dp,
) {
  val customColors = VaultThemeColors.current
  val latestOnComplete by rememberUpdatedState(onPatternComplete)
  val selectedNodes = remember { mutableStateListOf<Int>() }
  var currentPointer by remember { mutableStateOf<Offset?>(null) }

  val activeColor =
    if (isError) MaterialTheme.colorScheme.error else customColors.primaryButton
  val idleDotColor =
    if (enabled) customColors.icon.copy(alpha = 0.55f)
    else customColors.secondaryText.copy(alpha = 0.25f)
  val idleRingColor =
    if (enabled) customColors.border
    else customColors.border.copy(alpha = 0.35f)

  val safeMinSize = minOf(196.dp, maxGridSize)
  Box(
    modifier =
      modifier
        .sizeIn(minWidth = safeMinSize, minHeight = safeMinSize, maxWidth = maxGridSize, maxHeight = maxGridSize)
        .aspectRatio(1f)
        .testTag("pattern_lock_grid"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val nodeCenters = computePatternNodeCenters(size.width.toFloat(), size.height.toFloat())
            val hitRadius = size.width.toFloat() * 0.145f

            detectDragGestures(
              onDragStart = { startOffset ->
                selectedNodes.clear()
                currentPointer = startOffset
                val hit = findHitNode(startOffset, nodeCenters, hitRadius)
                if (hit != null) {
                  selectedNodes.add(hit)
                }
              },
              onDrag = { change, _ ->
                change.consume()
                val pos = change.position
                currentPointer = pos
                val hit = findHitNode(pos, nodeCenters, hitRadius)
                if (hit != null && hit !in selectedNodes) {
                  val last = selectedNodes.lastOrNull()
                  if (last != null) {
                    val mid = intermediatePatternNode(last, hit)
                    if (mid != null && mid !in selectedNodes) {
                      selectedNodes.add(mid)
                    }
                  }
                  selectedNodes.add(hit)
                }
              },
              onDragEnd = {
                val result = selectedNodes.toList()
                selectedNodes.clear()
                currentPointer = null
                if (result.isNotEmpty()) {
                  latestOnComplete(result)
                }
              },
              onDragCancel = {
                selectedNodes.clear()
                currentPointer = null
              },
            )
          },
    ) {
      val centers = computePatternNodeCenters(size.width, size.height)
      val lineColor = activeColor.copy(alpha = 0.8f)
      val lineStrokePx = 5.5.dp.toPx()

      for (i in 0 until selectedNodes.size - 1) {
        val from = centers[selectedNodes[i]]
        val to = centers[selectedNodes[i + 1]]
        drawLine(
          color = lineColor,
          start = from,
          end = to,
          strokeWidth = lineStrokePx,
          cap = StrokeCap.Round,
        )
      }

      val lastSelected = selectedNodes.lastOrNull()
      val pointer = currentPointer
      if (lastSelected != null && pointer != null) {
        drawLine(
          color = lineColor.copy(alpha = 0.45f),
          start = centers[lastSelected],
          end = pointer,
          strokeWidth = lineStrokePx,
          cap = StrokeCap.Round,
        )
      }

      centers.forEachIndexed { index, center ->
        val isSelected = index in selectedNodes
        val outerRadius = if (isSelected) 22.dp.toPx() else 17.dp.toPx()
        val innerRadius = if (isSelected) 8.5.dp.toPx() else 6.dp.toPx()

        if (isSelected) {
          drawCircle(
            color = activeColor.copy(alpha = 0.14f),
            radius = outerRadius,
            center = center,
          )
          drawCircle(
            color = activeColor,
            radius = outerRadius,
            center = center,
            style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round),
          )
        } else {
          drawCircle(
            color = idleRingColor,
            radius = outerRadius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
          )
        }

        drawCircle(
          color = if (isSelected) activeColor else idleDotColor,
          radius = innerRadius,
          center = center,
        )
      }
    }
  }
}

private fun computePatternNodeCenters(width: Float, height: Float): List<Offset> {
  val paddingX = width * 0.17f
  val paddingY = height * 0.17f
  val stepX = (width - paddingX * 2f) / 2f
  val stepY = (height - paddingY * 2f) / 2f
  val centers = ArrayList<Offset>(9)
  for (row in 0..2) {
    for (col in 0..2) {
      centers.add(Offset(paddingX + col * stepX, paddingY + row * stepY))
    }
  }
  return centers
}

private fun findHitNode(point: Offset, centers: List<Offset>, hitRadius: Float): Int? {
  centers.forEachIndexed { index, center ->
    val distance = hypot((point.x - center.x).toDouble(), (point.y - center.y).toDouble())
    if (distance <= hitRadius) return index
  }
  return null
}

private fun intermediatePatternNode(from: Int, to: Int): Int? {
  val r1 = from / 3
  val c1 = from % 3
  val r2 = to / 3
  val c2 = to % 3
  return if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
    val midR = (r1 + r2) / 2
    val midC = (c1 + c2) / 2
    midR * 3 + midC
  } else {
    null
  }
}
