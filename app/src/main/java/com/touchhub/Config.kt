package com.touchhub

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class Kind { BUTTON, JOYSTICK }

/**
 * Un control en pantalla (botón o joystick).
 * cx/cy: centro del control en la pantalla (px). size: diámetro (px).
 * tx/ty: zona destino donde se envía el toque (px).
 * hold: (botones) mantiene el toque mientras el dedo siga apoyado.
 * reach: (joystick) distancia máxima que se mueve el toque desde tx/ty (px).
 */
class Control(
    val id: Int,
    val kind: Kind,
    var label: String,
    var enabled: Boolean,
    var cx: Float,
    var cy: Float,
    var size: Float,
    var tx: Float,
    var ty: Float,
    var hold: Boolean = false,
    var reach: Float = 150f,
    var color: Int = Palette.DEFAULT,
    var shape: Int = 0,
    var sticky: Boolean = true
) {
    val displayName: String
        get() = if (kind == Kind.JOYSTICK) "Joystick" else "Botón $label"
}

class HubConfig(
    val controls: MutableList<Control>,
    var opacity: Float = 0.7f,
    var bubbleX: Float = 0f,
    var bubbleY: Float = 0f
) {
    fun toJson(): String {
        val arr = JSONArray()
        for (c in controls) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("kind", c.kind.name)
            o.put("label", c.label)
            o.put("enabled", c.enabled)
            o.put("cx", c.cx.toDouble())
            o.put("cy", c.cy.toDouble())
            o.put("size", c.size.toDouble())
            o.put("tx", c.tx.toDouble())
            o.put("ty", c.ty.toDouble())
            o.put("hold", c.hold)
            o.put("reach", c.reach.toDouble())
            o.put("color", c.color)
            o.put("shape", c.shape)
            o.put("sticky", c.sticky)
            arr.put(o)
        }
        val root = JSONObject()
        root.put("opacity", opacity.toDouble())
        root.put("bx", bubbleX.toDouble())
        root.put("by", bubbleY.toDouble())
        root.put("controls", arr)
        return root.toString()
    }

    companion object {
        const val CONTROL_COUNT = 11 // 1 joystick + 10 botones

        fun fromJson(s: String): HubConfig? {
            return try {
                val root = JSONObject(s)
                val arr = root.getJSONArray("controls")
                val list = mutableListOf<Control>()
                for (i in 0 until arr.length()) {
                    val j = arr.getJSONObject(i)
                    list.add(
                        Control(
                            id = j.getInt("id"),
                            kind = Kind.valueOf(j.getString("kind")),
                            label = j.getString("label"),
                            enabled = j.getBoolean("enabled"),
                            cx = j.getDouble("cx").toFloat(),
                            cy = j.getDouble("cy").toFloat(),
                            size = j.getDouble("size").toFloat(),
                            tx = j.getDouble("tx").toFloat(),
                            ty = j.getDouble("ty").toFloat(),
                            hold = j.optBoolean("hold", false),
                            reach = j.optDouble("reach", 150.0).toFloat(),
                            color = j.optInt("color", Palette.DEFAULT),
                            shape = j.optInt("shape", 0),
                            sticky = j.optBoolean("sticky", true)
                        )
                    )
                }
                if (list.size != CONTROL_COUNT) {
                    null
                } else {
                    HubConfig(
                        list,
                        root.optDouble("opacity", 0.7).toFloat(),
                        root.optDouble("bx", 0.0).toFloat(),
                        root.optDouble("by", 0.0).toFloat()
                    )
                }
            } catch (e: Exception) {
                null
            }
        }

        /** Disposición inicial. Las zonas destino son solo marcadores: hay que moverlas al juego. */
        fun defaults(w: Int, h: Int, d: Float): HubConfig {
            val list = mutableListOf<Control>()

            val joySize = 150f * d
            list.add(
                Control(
                    id = 0, kind = Kind.JOYSTICK, label = "J", enabled = true,
                    cx = 24f * d + joySize / 2f,
                    cy = h - 24f * d - joySize / 2f,
                    size = joySize,
                    tx = w * 0.40f,
                    ty = h * 0.62f,
                    reach = 70f * d
                )
            )

            val bs = 52f * d
            val gap = 10f * d
            val margin = 16f * d
            for (i in 0 until 10) {
                val col = i / 5
                val row = i % 5
                list.add(
                    Control(
                        id = i + 1, kind = Kind.BUTTON, label = (i + 1).toString(), enabled = true,
                        cx = w - margin - bs / 2f - col * (bs + gap),
                        cy = h / 2f + (row - 2) * (bs + gap),
                        size = bs,
                        tx = w * 0.15f + (i % 5) * 44f * d,
                        ty = h * 0.15f + (i / 5) * 44f * d
                    )
                )
            }
            return HubConfig(list, 0.7f, w / 2f, 30f * d)
        }
    }
}

object ConfigStore {
    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("touchhub", Context.MODE_PRIVATE)

    private fun key(landscape: Boolean) = if (landscape) "cfg_land" else "cfg_port"

    fun load(ctx: Context, landscape: Boolean, w: Int, h: Int, density: Float): HubConfig {
        val s = prefs(ctx).getString(key(landscape), null)
        return (if (s != null) HubConfig.fromJson(s) else null)
            ?: HubConfig.defaults(w, h, density)
    }

    fun save(ctx: Context, landscape: Boolean, cfg: HubConfig) {
        prefs(ctx).edit().putString(key(landscape), cfg.toJson()).apply()
    }

    fun resetAll(ctx: Context) {
        prefs(ctx).edit().remove("cfg_land").remove("cfg_port").apply()
    }
}

object Palette {
    val DEFAULT: Int = Color.parseColor("#1E88E5")
    val COLORS = intArrayOf(
        Color.parseColor("#1E88E5"), Color.parseColor("#E53935"), Color.parseColor("#43A047"),
        Color.parseColor("#FB8C00"), Color.parseColor("#8E24AA"), Color.parseColor("#FDD835"),
        Color.parseColor("#00ACC1"), Color.parseColor("#EC407A"), Color.parseColor("#FAFAFA"),
        Color.parseColor("#607D8B"), Color.parseColor("#212121"), Color.parseColor("#C0CA33")
    )
}
