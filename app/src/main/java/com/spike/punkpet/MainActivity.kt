package com.spike.punkpet

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Real interactions can be previewed explicitly in addition to autonomous Life Mode. */
class MainActivity : Activity() {
    private lateinit var status: TextView
    private val purple = Color.rgb(35, 24, 46)
    private val pink = Color.rgb(246, 61, 151)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = purple
        window.navigationBarColor = purple
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(26), dp(24), dp(24))
            setBackgroundColor(purple)
        }
        setContentView(ScrollView(this).apply { addView(root) })
        label(root, "SPIKE", 40f, pink)
        label(root, "EL ERIZO PUNK · v5.0 · ARTICULADO", 15f, Color.LTGRAY)
        root.addView(SpikeRigView(this).apply { state = SpikeRigView.State.WAVE }, LinearLayout.LayoutParams(-1, dp(200)))
        label(root, "Nuevo motor físico: movimiento continuo, contacto con los bordes, agarrarse, trepar, saltar y aterrizar.", 17f, Color.WHITE)
        label(root, "Mantén pulsado a Spike 0,65 segundos para abrir su menú: Volver, Ocultar o Cerrar. Desde la notificación también puedes mostrarlo, ocultarlo y cerrarlo.", 14f, Color.LTGRAY)
        status = label(root, "", 14f, pink)
        button(root, "1 · PERMITIR SUPERPOSICIÓN") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        button(root, "2 · SOLTAR A SPIKE") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Permite primero mostrar sobre otras aplicaciones", Toast.LENGTH_LONG).show()
            } else {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 8)
                }
                try {
                    startForegroundService(Intent(this, SpikeService::class.java))
                    Toast.makeText(this, "¡Spike ya está por aquí!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
        button(root, "DETENER A SPIKE") { stopService(Intent(this, SpikeService::class.java)) }
        label(root, "PRUEBA CADA ANIMACIÓN", 19f, Color.WHITE)
        label(root, "Inicia primero a Spike. Estos botones permiten comprobar sus acciones sin depender del azar.", 14f, Color.LTGRAY)
        listOf(
            "Trepar hasta el borde" to "climb",
            "Saltar y aterrizar" to "jump",
            "Caer y aterrizar" to "land",
            "Esconderse en el lateral" to "hide",
            "Enfadarse" to "angry",
            "Celebrar la carga" to "charge"
        ).forEach { (name, behavior) ->
            button(root, name) {
                sendBroadcast(Intent(SpikeService.ACTION_DEMO).setPackage(packageName).putExtra(SpikeService.EXTRA_DEMO, behavior))
                Toast.makeText(this, "Acción: $name", Toast.LENGTH_SHORT).show()
            }
        }
        val prefs = getSharedPreferences("spike", MODE_PRIVATE)
        label(root, "TAMAÑO", 16f, Color.WHITE)
        root.addView(SeekBar(this).apply {
            max = 100; progress = prefs.getInt("size", 50)
            setOnSeekBarChangeListener(change { prefs.edit().putInt("size", it).apply(); notifySettings() })
        })
        label(root, "VELOCIDAD", 16f, Color.WHITE)
        root.addView(SeekBar(this).apply {
            max = 100; progress = prefs.getInt("speed", 50)
            setOnSeekBarChangeListener(change { prefs.edit().putInt("speed", it).apply(); notifySettings() })
        })
        label(root, "Toca a Spike para sorprenderlo, tres veces para enfadarlo o arrástralo. MANTÉN PULSADO PARA CERRARLO.", 13f, Color.LTGRAY)
    }
    private fun notifySettings() { sendBroadcast(Intent(SpikeService.ACTION_SETTINGS).setPackage(packageName)) }
    private fun change(action: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { if (user) action(v) }
        override fun onStartTrackingTouch(s: SeekBar) {}
        override fun onStopTrackingTouch(s: SeekBar) {}
    }
    private fun label(root: LinearLayout, value: String, size: Float, color: Int): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); setPadding(0, dp(9), 0, dp(9)); root.addView(this)
    }
    private fun button(root: LinearLayout, value: String, action: () -> Unit) {
        root.addView(Button(this).apply {
            text = value
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(pink)
            setOnClickListener { action() }
        })
    }
    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) status.text = if (Settings.canDrawOverlays(this)) "Permiso concedido" else "Falta permiso de superposición"
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}