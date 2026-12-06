package mx.finanzasmart.app

import android.content.Context
import io.ktor.client.HttpClient
import mx.finanzasmart.app.analisis.repositories.AnalisisRepository
import mx.finanzasmart.app.analisis.services.AnalisisService
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.autenticacion.services.AutenticacionService
import mx.finanzasmart.app.compartido.red.crearClienteApi
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion
import mx.finanzasmart.app.compartido.sesion.GestorSesion
import mx.finanzasmart.app.consejos.repositories.ConsejosRepository
import mx.finanzasmart.app.consejos.services.ConsejosService
import mx.finanzasmart.app.familia.repositories.FamiliaRepository
import mx.finanzasmart.app.familia.services.FamiliaService
import mx.finanzasmart.app.metas.repositories.MetasRepository
import mx.finanzasmart.app.metas.services.MetasService
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.app.movimientos.services.MovimientosService
import mx.finanzasmart.app.notificaciones.repositories.NotificacionesRepository
import mx.finanzasmart.app.notificaciones.services.NotificacionesService
import mx.finanzasmart.app.perfil.repositories.PerfilRepository
import mx.finanzasmart.app.perfil.services.PerfilService
import mx.finanzasmart.app.presupuestos.repositories.PresupuestosRepository
import mx.finanzasmart.app.presupuestos.services.PresupuestosService

/**
 * Inyección de dependencias manual.
 * Flujo de cada funcionalidad: UI -> ViewModel -> Service -> Repository -> API.
 */
class Contenedor(context: Context) {
    val almacen: AlmacenSesion = AlmacenSesion(context)

    private val api: HttpClient = crearClienteApi(BuildConfig.API_URL, almacen) { gestorSesion.cerrarLocal() }

    // Repositories: acceso al API REST.
    private val autenticacionRepository: AutenticacionRepository = AutenticacionRepository(api, almacen)
    private val movimientosRepository: MovimientosRepository = MovimientosRepository(api)
    private val presupuestosRepository: PresupuestosRepository = PresupuestosRepository(api)
    private val metasRepository: MetasRepository = MetasRepository(api)
    private val familiaRepository: FamiliaRepository = FamiliaRepository(api)
    private val notificacionesRepository: NotificacionesRepository = NotificacionesRepository(api)
    private val analisisRepository: AnalisisRepository = AnalisisRepository(api)
    private val consejosRepository: ConsejosRepository = ConsejosRepository(api)
    private val perfilRepository: PerfilRepository = PerfilRepository(api)

    val gestorSesion: GestorSesion = GestorSesion(autenticacionRepository, almacen)

    // Services: reglas de negocio que usan los ViewModels.
    val autenticacion: AutenticacionService = AutenticacionService(autenticacionRepository)
    val movimientos: MovimientosService = MovimientosService(movimientosRepository)
    val presupuestos: PresupuestosService = PresupuestosService(presupuestosRepository, movimientosRepository)
    val metas: MetasService = MetasService(metasRepository)
    val familia: FamiliaService = FamiliaService(familiaRepository)
    val notificaciones: NotificacionesService = NotificacionesService(notificacionesRepository)
    val analisis: AnalisisService = AnalisisService(analisisRepository)
    val consejos: ConsejosService = ConsejosService(consejosRepository)
    val perfil: PerfilService = PerfilService(perfilRepository)
}
