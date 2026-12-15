package com.geosnap.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import com.geosnap.android.navigation.GeoSnapNavHost
import com.geosnap.android.ui.theme.GeosnapandroidTheme

/**
 * [ACTIVITY PRINCIPAL] Única Activity de la app (arquitectura Single-Activity con Jetpack Compose).
 *
 * Al crearse obtiene el AppContainer de GeoSnapApplication, dispara la restauración de sesión
 * cifrada y delega toda la UI y navegación en GeoSnapNavHost.
 */
class MainActivity : ComponentActivity() {

    private val localNetworkPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* El sistema actualiza el acceso a 10.0.2.2 inmediatamente al concederlo. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestDebugLocalNetworkPermissionIfNeeded()

        val appContainer = (application as GeoSnapApplication).appContainer

        setContent {
            GeosnapandroidTheme {
                // Restaura tokens cifrados una sola vez al entrar en la composición raíz.
                LaunchedEffect(Unit) {
                    appContainer.sessionManager.restoreSession()
                }
                GeoSnapNavHost(appContainer = appContainer)
            }
        }
    }

    /**
     * En Android 17 (API 37+), el acceso a 10.0.2.2 exige el permiso en tiempo de ejecución
     * ACCESS_LOCAL_NETWORK. Solo se solicita en compilaciones debug.
     */
    private fun requestDebugLocalNetworkPermissionIfNeeded() {
        if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < 37) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_LOCAL_NETWORK,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }
}
