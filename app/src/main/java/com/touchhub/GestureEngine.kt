package com.touchhub

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper

/**
 * Convierte los toques de los controles en gestos inyectados con dispatchGesture().
 *
 * Todos los contactos activos (joystick sostenido, botones en modo hold, taps pendientes)
 * viajan juntos en UN solo gesto por ciclo, y los trazos que siguen apoyados se continúan
 * con continueStroke() en el ciclo siguiente. Así se pueden usar joystick y botones a la vez.
 */
class GestureEngine(private val service: AccessibilityService) {

    companion object {
        private const val TICK_MS = 50L
    }

    private class Contact(var x: Float, var y: Float) {
        var lastX = x
        var lastY = y
        var stroke: GestureDescription.StrokeDescription? = null
        var releasing = false
        var oneShot = false
        var tries = 0
    }

    private val handler = Handler(Looper.getMainLooper())
    private val contacts = LinkedHashMap<Int, Contact>()
    private var inFlight = false
    private val oneShotBatch = mutableListOf<Pair<Int, Contact>>()
    private var destroyed = false

    private val callback = object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
            inFlight = false
            for ((k, c) in oneShotBatch) if (contacts[k] === c) contacts.remove(k)
            oneShotBatch.clear()
            pump()
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
            inFlight = false
            // Un toque cancelado (p. ej. por el dedo real) se reintenta hasta 3 veces.
            for ((k, c) in oneShotBatch) {
                c.tries++
                if (c.tries >= 3 && contacts[k] === c) contacts.remove(k)
            }
            oneShotBatch.clear()
            // Los trazos apoyados se perdieron: se reinician desde su posición actual.
            for (c in contacts.values) c.stroke = null
            handler.postDelayed({ pump() }, 30)
        }
    }

    fun isActive(key: Int): Boolean {
        val c = contacts[key] ?: return false
        return !c.releasing
    }

    /** Toque corto (50 ms) en x,y. */
    fun tap(key: Int, x: Float, y: Float) {
        val c = Contact(x, y)
        c.oneShot = true
        contacts[key] = c
        pump()
    }

    /** Apoya un dedo en x,y y lo mantiene hasta release(). */
    fun press(key: Int, x: Float, y: Float) {
        val c = contacts[key]
        if (c != null) {
            c.releasing = false
            c.x = x
            c.y = y
        } else {
            contacts[key] = Contact(x, y)
        }
        pump()
    }

    /** Mueve el dedo apoyado (se aplica en el próximo ciclo). */
    fun move(key: Int, x: Float, y: Float) {
        val c = contacts[key] ?: return
        if (c.releasing) return
        c.x = x
        c.y = y
    }

    fun release(key: Int) {
        val c = contacts[key] ?: return
        c.releasing = true
        pump()
    }

    /** Olvida el contacto sin enviar nada (el sistema ya lo canceló al tocar el dedo real). */
    fun drop(key: Int) {
        contacts.remove(key)
    }

    fun releaseAll() {
        for (c in contacts.values) c.releasing = true
        pump()
    }

    fun destroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        contacts.clear()
    }

    private fun pump() {
        if (destroyed || inFlight || contacts.isEmpty()) return

        val builder = GestureDescription.Builder()
        val maxStrokes = GestureDescription.getMaxStrokeCount()
        var count = 0
        val finished = mutableListOf<Int>()
        oneShotBatch.clear()

        for ((key, c) in contacts) {
            if (count >= maxStrokes) break
            val path = Path()
            val prev = c.stroke
            val sd: GestureDescription.StrokeDescription

            if (c.oneShot) {
                path.moveTo(c.x, c.y)
                sd = GestureDescription.StrokeDescription(path, 0, TICK_MS, false)
                oneShotBatch.add(Pair(key, c))
            } else if (prev == null) {
                path.moveTo(c.x, c.y)
                sd = GestureDescription.StrokeDescription(path, 0, TICK_MS, !c.releasing)
                if (c.releasing) finished.add(key)
            } else {
                path.moveTo(c.lastX, c.lastY)
                if (c.x != c.lastX || c.y != c.lastY) path.lineTo(c.x, c.y)
                sd = prev.continueStroke(path, 0, TICK_MS, !c.releasing)
                if (c.releasing) finished.add(key)
            }

            builder.addStroke(sd)
            c.stroke = sd
            c.lastX = c.x
            c.lastY = c.y
            count++
        }

        if (count == 0) return
        for (k in finished) contacts.remove(k)

        val ok = try {
            service.dispatchGesture(builder.build(), callback, handler)
        } catch (e: Exception) {
            false
        }

        if (ok) {
            inFlight = true
        } else {
            for ((k, c) in oneShotBatch) {
                c.tries++
                if (c.tries >= 3 && contacts[k] === c) contacts.remove(k)
            }
            oneShotBatch.clear()
            for (c in contacts.values) c.stroke = null
            if (contacts.isNotEmpty()) handler.postDelayed({ pump() }, 100)
        }
    }
}
