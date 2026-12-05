/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import com.xiaomi.settings.R
import kotlin.math.max

/**
 * Full screen touch surface that measures the input report rate while a finger is dragged and
 * plots it over time.
 */
class TouchTestView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val windowSamples = ArrayDeque<Long>()
    private val recentDeltas = ArrayDeque<Long>()
    private val history = FloatArray(HISTORY_SIZE)
    private var historyCount = 0
    private var historyHead = 0
    private var lastSampleTime = 0L

    private var instantRate = 0
    private var avgRate = 0
    private var peakRate = 0
    private var touchX = -1f
    private var touchY = -1f
    private var tracking = false

    /** Space reserved at the bottom for the control panel. */
    var bottomInset = 0f
        set(value) {
            field = value
            invalidate()
        }

    var topInset = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val accent = context.getColor(android.R.color.system_accent1_200)
    private val muted = context.getColor(android.R.color.system_neutral1_400)

    private val ratePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dp(88f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
    private val unitPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = dp(28f)
        }
    private val labelPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = dp(14f)
            letterSpacing = 0.08f
        }
    private val statPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dp(20f)
        }
    private val gridPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            alpha = 90
            strokeWidth = dp(1f)
            pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(4f)), 0f)
        }
    private val graphPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = dp(2.5f)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    private val crossPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            alpha = 120
            strokeWidth = dp(1f)
        }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val graphPath = Path()

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                reset()
                consume(event.eventTime)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.historySize) consume(event.getHistoricalEventTime(i))
                consume(event.eventTime)
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> tracking = false
        }
        touchX = event.x
        touchY = event.y
        recompute(event.eventTime)
        invalidate()
        return true
    }

    private fun reset() {
        tracking = true
        windowSamples.clear()
        recentDeltas.clear()
        lastSampleTime = 0L
        peakRate = 0
        historyCount = 0
        historyHead = 0
    }

    private fun consume(time: Long) {
        if (lastSampleTime in 1 until time) {
            val delta = time - lastSampleTime
            if (delta in MIN_DELTA_MS..MAX_DELTA_MS) {
                recentDeltas.addLast(delta)
                while (recentDeltas.size > SMOOTH_SAMPLES) recentDeltas.removeFirst()
            }
        }
        lastSampleTime = time
        windowSamples.addLast(time)
    }

    private fun recompute(now: Long) {
        while (windowSamples.isNotEmpty() && now - windowSamples.first() > WINDOW_MS) {
            windowSamples.removeFirst()
        }
        avgRate = windowSamples.size

        val deltaSum = recentDeltas.sum()
        instantRate = if (deltaSum > 0) (1000L * recentDeltas.size / deltaSum).toInt() else 0
        if (tracking) {
            peakRate = max(peakRate, instantRate)
            history[historyHead] = instantRate.toFloat()
            historyHead = (historyHead + 1) % HISTORY_SIZE
            historyCount = minOf(historyCount + 1, HISTORY_SIZE)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val pad = dp(24f)

        if (tracking && touchX >= 0f) {
            canvas.drawLine(touchX, 0f, touchX, height.toFloat(), crossPaint)
            canvas.drawLine(0f, touchY, width.toFloat(), touchY, crossPaint)
            canvas.drawCircle(touchX, touchY, dp(6f), dotPaint)
        }

        // Readout.
        var y = topInset + pad + dp(14f)
        canvas.drawText(context.getString(R.string.touch_test_rate_label), pad, y, labelPaint)
        y += dp(88f)
        val rateText = instantRate.toString()
        canvas.drawText(rateText, pad, y, ratePaint)
        canvas.drawText(" Hz", pad + ratePaint.measureText(rateText), y, unitPaint)
        y += dp(36f)
        canvas.drawText(
            context.getString(R.string.touch_test_stats, peakRate, avgRate),
            pad,
            y,
            statPaint,
        )

        // Graph between the readout and the control panel.
        val graphTop = y + dp(40f)
        val graphBottom = height - bottomInset - dp(56f)
        if (graphBottom - graphTop > dp(80f)) {
            drawGraph(canvas, pad, graphTop, width - pad, graphBottom)
        }

        val hint =
            context.getString(
                if (tracking) R.string.touch_test_hint_tracking else R.string.touch_test_hint_idle
            )
        canvas.drawText(hint, pad, height - bottomInset - dp(20f), labelPaint)
    }

    private fun drawGraph(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val scaleMax = max(GRAPH_MIN_SCALE, peakRate * 1.15f)
        fun yFor(rate: Float) = bottom - (rate / scaleMax).coerceIn(0f, 1f) * (bottom - top)

        GRID_LINES.filter { it < scaleMax }.forEach { rate ->
            val gy = yFor(rate.toFloat())
            canvas.drawLine(left, gy, right, gy, gridPaint)
            canvas.drawText("$rate", right - labelPaint.measureText("$rate"), gy - dp(4f), labelPaint)
        }

        if (historyCount < 2) return
        val step = (right - left) / (HISTORY_SIZE - 1)
        val start = (historyHead - historyCount + HISTORY_SIZE) % HISTORY_SIZE
        graphPath.reset()
        for (i in 0 until historyCount) {
            val x = left + i * step
            val gy = yFor(history[(start + i) % HISTORY_SIZE])
            if (i == 0) graphPath.moveTo(x, gy) else graphPath.lineTo(x, gy)
        }
        canvas.drawPath(graphPath, graphPaint)
    }

    companion object {
        private const val WINDOW_MS = 1000L
        private const val MIN_DELTA_MS = 1L
        private const val MAX_DELTA_MS = 100L
        private const val SMOOTH_SAMPLES = 8
        private const val HISTORY_SIZE = 240
        private const val GRAPH_MIN_SCALE = 300f
        private val GRID_LINES = listOf(120, 240, 360, 480)
    }
}
