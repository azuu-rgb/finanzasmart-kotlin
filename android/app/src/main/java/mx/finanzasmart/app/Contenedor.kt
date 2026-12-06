package mx.finanzasmart.app

import android.content.Context
import io.ktor.client.HttpClient
import mx.finanzasmart.app.analisis.repositories.AnalisisRepository
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.compartido.red.crearClienteApi
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion
import mx.finanzasmart.app.compartido.sesion.GestorSesion
import mx.finanzasmart.app.consejos.repositories.ConsejosRepository
import mx.finanzasmart.app.familia.repositories.FamiliaRepository
import mx.finanzasmart.app.metas.repositories.MetasRepository
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.app.notificaciones.repositories.NotificacionesRepository
import mx.finanzasmart.app.perfil.repositories.PerfilRepository
import mx.finanzasmart.app.presupuestos.repositories.PresupuestosRepository

/** Inyección de dependencias manual: una sola instancia de cada repositorio por proceso. */
class Contenedor(context: Context) {
    val almacen: AlmacenSesion = AlmacenSesion(context)

    private val api: HttpClient = crearClienteApi(BuildConfig.API_URL, almacen) { gestorSesion.cerrarLocal() }

    val autenticacion: AutenticacionRepository = AutenticacionRepository(api, almacen)
    val gestorSesion: GestorSesion = GestorSesion(autenticacion, almacen)
    val movimientos: MovimientosRepository = MovimientosRepository(api)
    val presupuestos: PresupuestosRepository = PresupuestosRepository(api)
    val metas: MetasRepository = MetasRepository(api)
    val familia: FamiliaRepository = FamiliaRepository(api)
    val notificaciones: NotificacionesRepository = NotificacionesRepository(api)
    val analisis: AnalisisRepository = AnalisisRepository(api)
    val consejos: ConsejosRepository = ConsejosRepository(api)
    val perfil: PerfilRepository = PerfilRepository(api)
}
