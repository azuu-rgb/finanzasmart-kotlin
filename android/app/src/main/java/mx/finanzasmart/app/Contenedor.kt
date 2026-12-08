package mx.finanzasmart.app

import android.content.Context
import io.ktor.client.HttpClient
import mx.finanzasmart.app.analisis.repositories.AnalisisRepository
import mx.finanzasmart.app.analisis.services.AnalisisService
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.autenticacion.services.AutenticacionService
import mx.finanzasmart.app.compartido.cache.BaseDatosLocal
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.red.crearClienteApi
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion
import mx.finanzasmart.app.compartido.red.CanalTiempoReal
import mx.finanzasmart.app.compartido.sesion.CambiosDatos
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
 * Flujo de cada funcionalidad: UI -> ViewModel -> Service -> Repository -> API (caché Room sin conexión).
 */
class Contenedor(context: Context) {
    val almacen: AlmacenSesion = AlmacenSesion(context)

    private val api: HttpClient = crearClienteApi(BuildConfig.API_URL, almacen) { gestorSesion.cerrarLocal() }

    // Caché local con Room: guarda la última respuesta de cada consulta para usarla sin conexión.
    private val cache: CacheOffline = CacheOffline(BaseDatosLocal.crear(context).respuestas())

    // Repositories: acceso al API REST (con respaldo en la caché local).
    private val autenticacionRepository: AutenticacionRepository = AutenticacionRepository(api, almacen, cache)
    private val movimientosRepository: MovimientosRepository = MovimientosRepository(api, cache)
    private val presupuestosRepository: PresupuestosRepository = PresupuestosRepository(api, cache)
    private val metasRepository: MetasRepository = MetasRepository(api, cache)
    private val familiaRepository: FamiliaRepository = FamiliaRepository(api, cache)
    private val notificacionesRepository: NotificacionesRepository = NotificacionesRepository(api, cache)
    private val analisisRepository: AnalisisRepository = AnalisisRepository(api, cache)
    private val consejosRepository: ConsejosRepository = ConsejosRepository(api, cache)
    private val perfilRepository: PerfilRepository = PerfilRepository(api, cache)

    val gestorSesion: GestorSesion = GestorSesion(autenticacionRepository, almacen)

    // Avisa a los paneles (análisis, familia, presupuestos) que un espacio cambió para que se recarguen.
    val cambios: CambiosDatos = CambiosDatos()

    // Avisos del servidor al instante cuando otro integrante cambia datos de un espacio.
    val tiempoReal: CanalTiempoReal = CanalTiempoReal(api, BuildConfig.API_URL, cambios)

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
