package mx.finanzasmart.app

import android.app.Application

class FinanzaSmartApp : Application() {
    lateinit var contenedor: Contenedor
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = Contenedor(this)
    }
}
