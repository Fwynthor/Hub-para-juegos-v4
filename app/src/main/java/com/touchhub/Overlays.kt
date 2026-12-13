package com.touchhub

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.Button
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.math.hypot
import kotlin.math.min

/** Cruz que marca la zona destino de un control. Se arrastra en modo edición. */
class TargetMarkerView(
    ctx: Context,
    val control: Control,
    private val onSelect: (Control) -> Unit,
    private val onMove: (Control, Float, Float) -> Unit
) : View(ctx) {

    var highlighted = false
        set(v) {
            field = v
            invalidate()
        }

    private val dens = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * dens
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        color = Color.BLACK
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                startX = control.tx
                startY = control.ty
                dragging = false
                onSelect(control)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!dragging && hypot(dx, dy) > slop) dragging = true
                if (dragging) onMove(control, startX + dx, startY + dy)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val r = min(width, height) / 2f
        val color = if (highlighted) Color.YELLOW else Color.WHITE
        fill.color = Color.argb(if (highlighted) 200 else 140, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawCircle(r, r, r * 0.55f, fill)
        line.color = if (highlighted) Color.YELLOW else Color.WHITE
        canvas.drawCircle(r, r, r - line.strokeWidth, line)
        canvas.drawLine(r, 0f, r, height.toFloat(), line)
        canvas.drawLine(0f, r, width.toFloat(), r, line)
        text.textSize = r * 0.7f
        canvas.drawText(
            control.label,
            r,
            r - (text.descent() + text.ascent()) / 2f,
            text
        )
    }
}

/** Anillo que muestra el alcance del joystick en modo edición (no recibe toques). */
class RingView(ctx: Context) : View(ctx) {
    private val dens = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * dens
        color = Color.YELLOW
    }

    override fun onDraw(canvas: Canvas) {
        val r = min(width, height) / 2f
        canvas.drawCircle(r, r, r - p.strokeWidth, p)
    }
}

/** Burbuja flotante: toque = mostrar/ocultar controles, mantener = modo edición, arrastrar = mover. */
class BubbleView(
    ctx: Context,
    private val getCenter: () -> Pair<Float, Float>,
    private val onTap: () -> Unit,
    private val onLong: () -> Unit,
    private val onMove: (Float, Float) -> Unit,
    private val onEnd: () -> Unit
) : View(ctx) {

    var controlsShown = true
        set(v) {
            field = v
            invalidate()
        }

    private val dens = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())
    private var downX = 0f
    private var downY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false
    private var longFired = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * dens
        color = Color.WHITE
    }

    private val longRunnable = Runnable {
        if (!dragging) {
            longFired = true
            onLong()
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                val c = getCenter()
                startX = c.first
                startY = c.second
                dragging = false
                longFired = false
                handler.postDelayed(longRunnable, 700)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!dragging && !longFired && hypot(dx, dy) > slop) {
                    dragging = true
                    handler.removeCallbacks(longRunnable)
                }
                if (dragging) onMove(startX + dx, startY + dy)
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longRunnable)
                if (dragging) onEnd() else if (!longFired) onTap()
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longRunnable)
                if (dragging) onEnd()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val r = min(width, height) / 2f
        fill.color = if (controlsShown) Color.parseColor("#CC1E88E5") else Color.parseColor("#CC546E7A")
        canvas.drawCircle(r, r, r - ring.strokeWidth, fill)
        canvas.drawCircle(r, r, r - ring.strokeWidth, ring)
        // Mini joystick dibujado en el centro.
        fill.color = Color.WHITE
        canvas.drawCircle(r - r * 0.25f, r, r * 0.22f, fill)
        canvas.drawCircle(r + r * 0.35f, r - r * 0.25f, r * 0.12f, fill)
        canvas.drawCircle(r + r * 0.35f, r + r * 0.25f, r * 0.12f, fill)
        if (!controlsShown) {
            ring.color = Color.parseColor("#FFEF5350")
            canvas.drawLine(r * 0.4f, r * 1.6f, r * 1.6f, r * 0.4f, ring)
            ring.color = Color.WHITE
        }
    }
}

/** Panel de edición compacto: se mueve libremente (arrastrando el título) y se puede minimizar. */
class EditPanel(ctx: Context, private val cb: Callbacks) {

    interface Callbacks {
        fun onSizeChanged(c: Control, sizePx: Float)
        fun onReachChanged(c: Control, reachPx: Float)
        fun onEnabledChanged(c: Control, enabled: Boolean)
        fun onHoldChanged(c: Control, hold: Boolean)
        fun onStickyChanged(c: Control, sticky: Boolean)
        fun onColorChanged(c: Control, color: Int)
        fun onShapeChanged(c: Control, shape: Int)
        fun onOpacityChanged(opacity: Float)
        fun onSave()
        fun onCancel()
        fun onReset()
        fun getPanelPos(): Pair<Int, Int>
        fun onPanelMoved(x: Int, y: Int)
        fun onPanelDropped()
    }

    private val c0: Context = ctx
    private val d = ctx.resources.displayMetrics.density
    private var current: Control? = null
    private var binding = false
    private var collapsed = false

    private val sizeMin = 32
    private val sizeMax = 220
    private val reachMin = 20
    private val reachMax = 200

    val view = LinearLayout(ctx)
    private val title = TextView(ctx)
    private val toggle = TextView(ctx)
    private val body = LinearLayout(ctx)
    private val pages = ArrayList<LinearLayout>()
    private val tabs = ArrayList<TextView>()

    private val sizeLabel = TextView(ctx)
    private val sizeBar = SeekBar(ctx)
    private val reachLabel = TextView(ctx)
    private val reachBar = SeekBar(ctx)
    private val shapeLabel = TextView(ctx)
    private val shapeRow = LinearLayout(ctx)
    private val shapeBtns = ArrayList<TextView>()
    private val swatches = ArrayList<Pair<View, Int>>()
    private val holdBox = CheckBox(ctx)
    private val stickyBox = CheckBox(ctx)
    private val enabledSwitch = Switch(ctx)
    private val opacityLabel = TextView(ctx)
    private val opacityBar = SeekBar(ctx)

    private fun dp(v: Int) = (v * d).toInt()

    private fun txt(s: String, sp: Float = 12f, color: Int = Color.WHITE): TextView {
        val t = TextView(c0)
        t.text = s
        t.setTextColor(color)
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        return t
    }

    private fun btn(text: String, onClick: () -> Unit): TextView {
        val b = txt(text, 12f)
        b.gravity = Gravity.CENTER
        b.setPadding(dp(4), dp(8), dp(4), dp(8))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#455A64"))
        bg.cornerRadius = 8f * d
        b.background = bg
        b.setOnClickListener { onClick() }
        return b
    }

    private fun setLabel(t: TextView, s: String) {
        t.text = s
    }

    private fun showTab(i: Int) {
        for (k in pages.indices) {
            pages[k].visibility = if (k == i) View.VISIBLE else View.GONE
            tabs[k].setTextColor(if (k == i) Color.YELLOW else Color.LTGRAY)
            tabs[k].setTypeface(null, if (k == i) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun page(): LinearLayout {
        val p = LinearLayout(c0)
        p.orientation = LinearLayout.VERTICAL
        pages.add(p)
        return p
    }

    private fun refreshSwatches(selected: Int) {
        for ((v, col) in swatches) {
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(col)
            g.setStroke(if (col == selected) dp(3) else dp(1), if (col == selected) Color.WHITE else Color.parseColor("#78909C"))
            v.background = g
        }
    }

    private fun refreshShapes(selected: Int) {
        for (k in shapeBtns.indices) {
            val g = GradientDrawable()
            g.setColor(Color.parseColor(if (k == selected) "#1E88E5" else "#455A64"))
            g.cornerRadius = 8f * d
            shapeBtns[k].background = g
        }
    }

    init {
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#F2263238"))
        bg.cornerRadius = 12f * d
        view.background = bg
        view.orientation = LinearLayout.VERTICAL
        view.setPadding(dp(8), dp(4), dp(8), dp(6))

        // ---- barra de título (arrastrable)
        title.setTextColor(Color.YELLOW)
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        title.typeface = Typeface.DEFAULT_BOLD
        title.setSingleLine(true)
        val handle = txt("✥", 16f, Color.YELLOW)
        handle.setPadding(0, 0, dp(6), 0)
        toggle.text = "–"
        toggle.setTextColor(Color.WHITE)
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        toggle.gravity = Gravity.CENTER
        toggle.setPadding(dp(12), dp(2), dp(4), dp(2))
        toggle.setOnClickListener {
            collapsed = !collapsed
            body.visibility = if (collapsed) View.GONE else View.VISIBLE
            toggle.text = if (collapsed) "+" else "–"
        }
        val titleRow = LinearLayout(c0)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL
        titleRow.minimumHeight = dp(36)
        titleRow.addView(handle)
        titleRow.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(toggle)
        var dx0 = 0f
        var dy0 = 0f
        var sx = 0
        var sy = 0
        titleRow.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx0 = e.rawX
                    dy0 = e.rawY
                    val p = cb.getPanelPos()
                    sx = p.first
                    sy = p.second
                }
                MotionEvent.ACTION_MOVE ->
                    cb.onPanelMoved(sx + (e.rawX - dx0).toInt(), sy + (e.rawY - dy0).toInt())
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> cb.onPanelDropped()
            }
            true
        }
        view.addView(titleRow)

        // ---- cuerpo
        body.orientation = LinearLayout.VERTICAL
        view.addView(body)

        val tabRow = LinearLayout(c0)
        tabRow.orientation = LinearLayout.HORIZONTAL
        for ((i, name) in listOf("Tamaño", "Estilo", "Ajustes").withIndex()) {
            val t = txt(name, 12f)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(6), 0, dp(6))
            t.setOnClickListener { showTab(i) }
            tabs.add(t)
            tabRow.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        body.addView(tabRow)

        // Página 1: tamaño y alcance
        val p1 = page()
        sizeBar.max = sizeMax - sizeMin
        reachBar.max = reachMax - reachMin
        p1.addView(sizeLabel)
        p1.addView(sizeBar)
        p1.addView(reachLabel)
        p1.addView(reachBar)

        // Página 2: color y forma
        val p2 = page()
        p2.addView(txt("Color", 11f, Color.parseColor("#B0BEC5")))
        for (rowStart in intArrayOf(0, 6)) {
            val row = LinearLayout(c0)
            row.orientation = LinearLayout.HORIZONTAL
            for (k in rowStart until rowStart + 6) {
                val col = Palette.COLORS[k]
                val sw = View(c0)
                sw.setOnClickListener {
                    val c = current
                    if (c != null) {
                        cb.onColorChanged(c, col)
                        refreshSwatches(col)
                    }
                }
                swatches.add(Pair(sw, col))
                row.addView(sw, LinearLayout.LayoutParams(dp(28), dp(28)).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
            }
            p2.addView(row)
        }
        shapeLabel.text = "Forma"
        shapeLabel.setTextColor(Color.parseColor("#B0BEC5"))
        shapeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        p2.addView(shapeLabel)
        shapeRow.orientation = LinearLayout.HORIZONTAL
        for ((k, sym) in listOf("●", "■", "◆").withIndex()) {
            val b = btn(sym) {
                val c = current
                if (c != null) {
                    cb.onShapeChanged(c, k)
                    refreshShapes(k)
                }
            }
            shapeBtns.add(b)
            shapeRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        p2.addView(shapeRow)
        refreshSwatches(-1)

        // Página 3: ajustes
        val p3 = page()
        enabledSwitch.text = "Activo  "
        enabledSwitch.setTextColor(Color.WHITE)
        enabledSwitch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        holdBox.text = "Mantener apoyado"
        holdBox.setTextColor(Color.WHITE)
        holdBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        stickyBox.text = "Fijar dirección al soltar"
        stickyBox.setTextColor(Color.WHITE)
        stickyBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        opacityBar.max = 80
        p3.addView(enabledSwitch)
        p3.addView(holdBox)
        p3.addView(stickyBox)
        p3.addView(opacityLabel)
        p3.addView(opacityBar)

        for (p in pages) body.addView(p)
        showTab(0)

        val actions = LinearLayout(c0)
        actions.orientation = LinearLayout.HORIZONTAL
        for (b in listOf(
            btn("Guardar") { cb.onSave() },
            btn("Cancelar") { cb.onCancel() },
            btn("Reset") { cb.onReset() }
        )) {
            actions.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(6), dp(2), 0) })
        }
        body.addView(actions)

        // ---- listeners
        sizeBar.setOnSeekBarChangeListener(seek { p ->
            val c = current ?: return@seek
            val v = sizeMin + p
            setLabel(sizeLabel, "Tamaño: $v dp")
            cb.onSizeChanged(c, v * d)
        })
        reachBar.setOnSeekBarChangeListener(seek { p ->
            val c = current ?: return@seek
            val v = reachMin + p
            setLabel(reachLabel, "Alcance: $v dp")
            cb.onReachChanged(c, v * d)
        })
        opacityBar.setOnSeekBarChangeListener(seek { p ->
            val v = 20 + p
            setLabel(opacityLabel, "Visibilidad: $v%")
            cb.onOpacityChanged(v / 100f)
        })
        holdBox.setOnCheckedChangeListener { _: CompoundButton, checked ->
            val c = current
            if (!binding && c != null) cb.onHoldChanged(c, checked)
        }
        stickyBox.setOnCheckedChangeListener { _: CompoundButton, checked ->
            val c = current
            if (!binding && c != null) cb.onStickyChanged(c, checked)
        }
        enabledSwitch.setOnCheckedChangeListener { _: CompoundButton, checked ->
            val c = current
            if (!binding && c != null) cb.onEnabledChanged(c, checked)
        }
        for (t in listOf(sizeLabel, reachLabel, opacityLabel)) {
            t.setTextColor(Color.WHITE)
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
    }

    private fun seek(f: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
            if (!binding && fromUser) f(p)
        }

        override fun onStartTrackingTouch(sb: SeekBar) {}
        override fun onStopTrackingTouch(sb: SeekBar) {}
    }

    fun bind(c: Control?, opacity: Float) {
        binding = true
        current = c
        if (c == null) {
            title.text = "Toca un control"
        } else {
            title.text = c.displayName
            val sizeDp = (c.size / d).toInt().coerceIn(sizeMin, sizeMax)
            sizeBar.progress = sizeDp - sizeMin
            setLabel(sizeLabel, "Tamaño: $sizeDp dp")

            val isJoy = c.kind == Kind.JOYSTICK
            val joyVis = if (isJoy) View.VISIBLE else View.GONE
            val btnVis = if (isJoy) View.GONE else View.VISIBLE
            reachLabel.visibility = joyVis
            reachBar.visibility = joyVis
            stickyBox.visibility = joyVis
            holdBox.visibility = btnVis
            shapeLabel.visibility = btnVis
            shapeRow.visibility = btnVis
            if (isJoy) {
                val r = (c.reach / d).toInt().coerceIn(reachMin, reachMax)
                reachBar.progress = r - reachMin
                setLabel(reachLabel, "Alcance: $r dp")
                stickyBox.isChecked = c.sticky
            } else {
                holdBox.isChecked = c.hold
                refreshShapes(c.shape)
            }
            refreshSwatches(c.color)
            enabledSwitch.isChecked = c.enabled
        }
        val op = (opacity * 100).toInt().coerceIn(20, 100)
        opacityBar.progress = op - 20
        setLabel(opacityLabel, "Visibilidad: $op%")
        binding = false
    }
}
