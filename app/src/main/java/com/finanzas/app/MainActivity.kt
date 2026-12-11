package com.finanzas.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import com.finanzas.app.notif.TransactionListenerService
import com.finanzas.app.ui.FinanzasApp
import com.finanzas.app.ui.FinanzasTheme

class MainActivity : ComponentActivity() {
    private var listenerEnabled by mutableStateOf(false)
    /** Movimiento a abrir para clasificar (cuando tocas el aviso "Gasto registrado"). */
    private var openMovementId by mutableStateOf<Long?>(null)
    private var themeMode by mutableStateOf("system")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        readIntent(intent)
        themeMode = com.finanzas.app.data.Prefs.themeMode(this)
        setContent {
            FinanzasTheme(themeMode) {
                // Íconos de la barra de estado claros u oscuros según el modo elegido
                val dark = com.finanzas.app.ui.LocalDarkTheme.current
                androidx.compose.runtime.LaunchedEffect(dark) {
                    val style = if (dark) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                FinanzasApp(
                    themeMode = themeMode,
                    onThemeChange = { themeMode = it; com.finanzas.app.data.Prefs.setThemeMode(this, it) },
                    listenerEnabled = listenerEnabled,
                    openMovementId = openMovementId,
                    onMovementOpened = { openMovementId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_MOVEMENT_ID, -1L) ?: -1L
        if (id > 0) openMovementId = id
    }

    override fun onResume() {
        super.onResume()
        listenerEnabled = isListenerEnabled(this)
        // Algunos celulares (p. ej. TECNO/Xiaomi) desconectan el lector tras actualizar o cerrar la app.
        if (listenerEnabled) {
            NotificationListenerService.requestRebind(ComponentName(this, TransactionListenerService::class.java))
        }
    }

    companion object {
        const val EXTRA_MOVEMENT_ID = "movement_id"

        fun isListenerEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}
