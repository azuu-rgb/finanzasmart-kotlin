package mx.finanzasmart.app.metas.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.metas.entities.AportePeticion
import mx.finanzasmart.app.metas.entities.AporteRegistrado
import mx.finanzasmart.app.metas.entities.CrearMetaPeticion
import mx.finanzasmart.app.metas.entities.Meta
import mx.finanzasmart.app.metas.entities.MetaDetalle

class MetasRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun listar(espacioId: String): List<Meta> =
        cache.obtener("metas:$espacioId") { api.get("metas") { parameter("espacioId", espacioId) }.leer() }

    suspend fun detalle(id: String): MetaDetalle = cache.obtener("meta:$id") { api.get("metas/$id").leer() }

    suspend fun crear(peticion: CrearMetaPeticion): Meta = api.post("metas") { setBody(peticion) }.leer()

    suspend fun aportar(id: String, peticion: AportePeticion): AporteRegistrado =
        api.post("metas/$id/aportes") { setBody(peticion) }.leer()
}
