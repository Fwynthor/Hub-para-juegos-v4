package com.touchhub

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot
import kotlin.math.min

interface ControlListener {
    fun onDown(c: Control)
    fun onUp(c: Control)
    fun onStickStart(c: Control)
    fun onStick(c: Control, vx: Float, vy: Float)
    fun onStickEnd(c: Control, vx: Float, vy: Float)
    fun onSelect(c: Control)
    fun onDragged(c: Control, cx: Float, cy: Float)
}

/** Base de botón y joystick. En modo edición se arrastra y selecciona; en juego se "toca". */
fun lighten(c: Int, f: Float): Int = Color.rgb(
    Color.red(c) + ((255 - Color.red(c)) * f).toInt(),
    Color.green(c) + ((255 - Color.green(c)) * f).toInt(),
    Color.blue(c) + ((255 - Color.blue(c)) * f).toInt()
)

fun isLight(c: Int): Boolean =
    0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c) > 170

abstract class BaseControlView(
    ctx: Context,
    val control: Control,
    protected val listener: ControlListener
) : View(ctx) {

    var editMode = false
        set(value) {
            field = value
            invalidate()
        }

    var selectedInEditor = false
        set(value) {
            field = value
            invalidate()
        }

    private val dens = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var startCx = 0f
    private var startCy = 0f
    private var dragging = false

    protected val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * dens
        color = Color.WHITE
    }
    protected val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * dens
        color = Color.YELLOW
    }

    override fun onTouchEvent(e: MotionEvent): Boolean =
        if (editMode) editTouch(e) else playTouch(e)

    private fun editTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                startCx = control.cx
                startCy = control.cy
                dragging = false
                listener.onSelect(control)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!dragging && hypot(dx, dy) > slop) dragging = true
                if (dragging) listener.onDragged(control, startCx + dx, startCy + dy)
            }
        }
        return true
    }

    protected abstract fun playTouch(e: MotionEvent): Boolean

    protected fun drawSelection(canvas: Canvas) {
        if (editMode && selectedInEditor) {
            val r = min(width, height) / 2f
            canvas.drawCircle(r, r, r - ringPaint.strokeWidth / 2f, ringPaint)
        }
    }
}

class HubButtonView(
    ctx: Context,
    control: Control,
    listener: ControlListener
) : BaseControlView(ctx, control, listener) {

    private var down = false
    private val path = Path()
    private val rect = RectF()

    override fun playTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                down = true
                invalidate()
                listener.onDown(control)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (down) {
                    down = false
                    invalidate()
                    listener.onUp(control)
                }
            }
        }
        return true
    }

    private fun drawShape(canvas: Canvas, r: Float, rr: Float, p: Paint) {
        when (control.shape) {
            1 -> {
                rect.set(r - rr, r - rr, r + rr, r + rr)
                canvas.drawRoundRect(rect, rr * 0.3f, rr * 0.3f, p)
            }
            2 -> {
                path.reset()
                path.moveTo(r, r - rr)
                path.lineTo(r + rr, r)
                path.lineTo(r, r + rr)
                path.lineTo(r - rr, r)
                path.close()
                canvas.drawPath(path, p)
            }
            else -> canvas.drawCircle(r, r, rr, p)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val r = min(width, height) / 2f
        val rr = r - strokePaint.strokeWidth
        val base = control.color
        val light = isLight(base)
        fillPaint.color = if (down) lighten(base, 0.3f) else base
        strokePaint.color = if (light) Color.DKGRAY else Color.WHITE
        textPaint.color = if (light) Color.BLACK else Color.WHITE
        drawShape(canvas, r, rr, fillPaint)
        drawShape(canvas, r, rr, strokePaint)
        textPaint.textSize = r * (if (control.shape == 2) 0.6f else 0.8f)
        val ty = r - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(control.label, r, ty, textPaint)
        drawSelection(canvas)
    }
}

class JoystickView(
    ctx: Context,
    control: Control,
    listener: ControlListener
) : BaseControlView(ctx, control, listener) {

    private var sx = 0f
    private var sy = 0f
    private var vx = 0f
    private var vy = 0f
    private var active = false

    override fun playTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) listener.onStickStart(control)
                val r = width / 2f
                val maxD = r - r * 0.40f
                var dx = e.x - r
                var dy = e.y - r
                val d = hypot(dx, dy)
                if (d > maxD) {
                    dx = dx / d * maxD
                    dy = dy / d * maxD
                }
                sx = dx
                sy = dy
                active = true
                vx = dx / maxD
                vy = dy / maxD
                if (hypot(vx, vy) < 0.08f) {
                    vx = 0f
                    vy = 0f
                }
                invalidate()
                listener.onStick(control, vx, vy)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val fx = vx
                val fy = vy
                active = false
                // Modo "fijar": la palanca se queda donde la soltaste hasta que toques el centro.
                if (!(control.sticky && hypot(fx, fy) >= 0.08f)) {
                    sx = 0f
                    sy = 0f
                }
                vx = 0f
                vy = 0f
                invalidate()
                listener.onStickEnd(control, fx, fy)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val r = width / 2f
        val rr = r - strokePaint.strokeWidth
        strokePaint.color = Color.WHITE
        fillPaint.color = Color.parseColor("#37474F")
        canvas.drawCircle(r, r, rr, fillPaint)
        canvas.drawCircle(r, r, rr, strokePaint)
        val stickR = r * 0.40f
        val base = control.color
        fillPaint.color = if (active) lighten(base, 0.3f) else base
        strokePaint.color = if (isLight(base)) Color.DKGRAY else Color.WHITE
        canvas.drawCircle(r + sx, r + sy, stickR, fillPaint)
        canvas.drawCircle(r + sx, r + sy, stickR, strokePaint)
        drawSelection(canvas)
    }
}
