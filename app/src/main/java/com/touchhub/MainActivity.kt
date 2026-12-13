package com.touchhub

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(28), dp(20), dp(20))

        val title = TextView(this)
        title.text = "Hub de Toques"
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        title.setTextColor(Color.BLACK)
        col.addView(title)

        status = TextView(this)
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        status.setPadding(0, dp(10), 0, dp(14))
        col.addView(status)

        fun button(text: String, onClick: () -> Unit) {
            val b = Button(this)
            b.text = text
            b.isAllCaps = false
            b.setOnClickListener { onClick() }
            col.addView(
                b,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = dp(8) }
            )
        }

        button("1. Activar el servicio (Ajustes de accesibilidad)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        button("2. Editar controles (te lleva de vuelta al juego)") {
            val s = TouchHubService.instance
            if (s == null) {
                Toast.makeText(this, "Primero activá el servicio", Toast.LENGTH_SHORT).show()
            } else {
                s.enterEdit()
                moveTaskToBack(true)
            }
        }
        button("Restablecer disposición inicial") {
            val s = TouchHubService.instance
            if (s == null) {
                ConfigStore.resetAll(this)
            } else {
                s.resetToDefaults()
            }
            Toast.makeText(this, "Restablecido", Toast.LENGTH_SHORT).show()
        }

        val help = TextView(this)
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        help.setTextColor(Color.DKGRAY)
        help.setPadding(0, dp(12), 0, 0)
        help.text = """
Cómo se usa
• Burbuja azul: tócala para abrir un menú (Ocultar/Mostrar y Editar sin salir del juego). Arrástrala para moverla.
• En edición: arrastrá cada control donde quieras y arrastrá su cruz a la zona del juego que debe tocarse.
• El panel de edición es compacto, se mueve arrastrando su título (✥) y se minimiza con «–». Tiene tamaño, color, forma, modo y transparencia.
• Joystick: con «Fijar dirección al soltar» el toque en el juego se mantiene al soltar el dedo (toca el centro para soltarlo).
• Pon las cruces lejos de los controles: si una cruz queda debajo de un botón, el toque lo recibe el botón y no el juego.
• La disposición se guarda por separado en vertical y en horizontal.

Aviso: algunos juegos online ignoran los toques simulados o prohíben herramientas de este tipo. Usalo bajo tu responsabilidad.
        """.trimIndent()
        col.addView(help)

        val scroll = ScrollView(this)
        scroll.addView(col)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val on = TouchHubService.instance != null
        status.text = if (on) "Servicio: ACTIVO" else "Servicio: apagado"
        status.setTextColor(if (on) Color.parseColor("#2E7D32") else Color.parseColor("#C62828"))
    }
}
