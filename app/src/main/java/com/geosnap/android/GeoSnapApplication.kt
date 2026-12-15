package com.geosnap.android

import android.app.Application
import com.geosnap.android.di.AppContainer

/**
 * [ARRANQUE DE LA APP] Punto de entrada global de la aplicación (equivalente a @SpringBootApplication).
 *
 * Mantiene vivo el AppContainer durante todo el ciclo de vida del proceso Android para compartir
 * SessionManager, clientes HTTP y repositorios entre pantallas y ViewModels.
 */
class GeoSnapApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(applicationContext)
    }
}
