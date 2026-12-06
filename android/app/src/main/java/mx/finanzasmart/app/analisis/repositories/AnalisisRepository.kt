package mx.finanzasmart.app.analisis.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.analisis.entities.ArchivoCsv
import mx.finanzasmart.app.analisis.entities.ExportarPeticion
import mx.finanzasmart.app.analisis.entities.Proyeccion
import mx.finanzasmart.app.analisis.entities.Recomendaciones
import mx.finanzasmart.app.analisis.entities.ReporteCategorias
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.exigirExito
import mx.finanzasmart.app.compartido.red.leer

/** Reportes, proyección de gasto y recomendaciones basadas en el historial. */
class AnalisisRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun categorias(espacioId: String, tipo: String, desde: String?, hasta: String?): ReporteCategorias =
        cache.obtener("reporte-categorias:$espacioId:$tipo:$desde:$hasta") {
            api.get("reportes/categorias") {
                parameter("espacioId", espacioId)
                parameter("tipo", tipo)
                parameter("desde", desde)
                parameter("hasta", hasta)
            }.leer()
        }

    suspend fun exportar(peticion: ExportarPeticion): ArchivoCsv =
        api.post("reportes/exportar") { setBody(peticion) }.leer()

    suspend fun proyeccion(espacioId: String, meses: Int = 3): Proyeccion =
        cache.obtener("proyeccion:$espacioId:$meses") {
            api.get("analisis/proyeccion") {
                parameter("espacioId", espacioId)
                parameter("meses", meses)
            }.leer()
        }

    suspend fun recomendaciones(espacioId: String): Recomendaciones =
        cache.obtener("recomendaciones:$espacioId") {
            api.get("analisis/recomendaciones") { parameter("espacioId", espacioId) }.leer()
        }

    suspend fun descartar(id: String): Unit = api.patch("analisis/recomendaciones/$id/descartar").exigirExito()
}
