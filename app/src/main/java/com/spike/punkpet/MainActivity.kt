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

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val purple = Color.rgb(35,24,46)
    private val pink = Color.rgb(246,61,151)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = purple
        window.navigationBarColor = purple
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24),dp(26),dp(24),dp(24))
            setBackgroundColor(purple)
        }
        setContentView(ScrollView(this).apply { addView(root) })
        label(root,"SPIKE",40f,pink)
        label(root,"EL ERIZO PUNK · v3.1 · VIDA PROPIA",15f,Color.LTGRAY)
        val preview = SpikeView(this).apply { state = SpikeView.State.WAVE }
        root.addView(preview, LinearLayout.LayoutParams(-1, dp(220)))
        label(root,"¡Tu gamberro digital anda suelto!",19f,Color.WHITE)
        label(root,"Modo Travieso 3.1: ¡nuevas animaciones ilustradas! Spike salta, aterriza, trepa, se esconde, protesta cuando le molestas y reacciona a la batería y al cargador. Puedes acariciarlo, tocarlo o arrastrarlo.",15f,Color.LTGRAY)
        status=label(root,"",14f,pink)
        button(root,"1 · DAR PERMISO DE SUPERPOSICIÓN") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
        }
        button(root,"2 · SOLTAR A SPIKE") {
            if(!Settings.canDrawOverlays(this)) {
                Toast.makeText(this,"Primero permite mostrar sobre otras apps",Toast.LENGTH_LONG).show()
            } else {
                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),8)
                }
                try {
                    startForegroundService(Intent(this,SpikeService::class.java))
                    Toast.makeText(this,"¡Spike anda suelto!",Toast.LENGTH_SHORT).show()
                } catch(e: Exception) { Toast.makeText(this,"Error: ${e.message}",Toast.LENGTH_LONG).show() }
            }
        }
        button(root,"DETENER A SPIKE") { stopService(Intent(this,SpikeService::class.java)) }
        val prefs=getSharedPreferences("spike",MODE_PRIVATE)
        label(root,"TAMAÑO",17f,Color.WHITE)
        root.addView(SeekBar(this).apply {
            max=100;progress=prefs.getInt("size",50)
            setOnSeekBarChangeListener(change { prefs.edit().putInt("size",it).apply();notifySettings() })
        })
        label(root,"VELOCIDAD / ENERGÍA",17f,Color.WHITE)
        root.addView(SeekBar(this).apply {
            max=100;progress=prefs.getInt("speed",50)
            setOnSeekBarChangeListener(change { prefs.edit().putInt("speed",it).apply();notifySettings() })
        })
        label(root,"Modo Travieso activado. Una pulsación lo sorprende; tres pulsaciones seguidas lo enfadan; una pulsación larga lo mima. También puedes arrastrarlo. Spike solo detecta interacciones dentro de su propia ventana, nunca lee otras aplicaciones.",14f,Color.LTGRAY)
    }
    private fun notifySettings() { sendBroadcast(Intent(SpikeService.ACTION_SETTINGS).setPackage(packageName)) }
    private fun change(action:(Int)->Unit)=object:SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s:SeekBar,v:Int,fromUser:Boolean){if(fromUser)action(v)}
        override fun onStartTrackingTouch(s:SeekBar){}
        override fun onStopTrackingTouch(s:SeekBar){}
    }
    private fun label(root:LinearLayout,value:String,size:Float,color:Int):TextView {
        return TextView(this).apply {
            text=value;textSize=size;setTextColor(color);setPadding(0,dp(9),0,dp(9))
            root.addView(this)
        }
    }
    private fun button(root:LinearLayout,value:String,action:()->Unit) {
        root.addView(Button(this).apply {
            text=value;setTextColor(Color.WHITE)
            backgroundTintList=android.content.res.ColorStateList.valueOf(pink)
            setOnClickListener{action()}
        })
    }
    override fun onResume(){super.onResume();if(::status.isInitialized)status.text=if(Settings.canDrawOverlays(this))"Permiso concedido" else "Falta permiso de superposición"}
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
}
