package mx.finanzasmart.app.presupuestos.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.presupuestos.entities.ActualizarPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.CrearPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.Presupuesto

class PresupuestosRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun listar(espacioId: String, periodo: String): List<Presupuesto> =
        cache.obtener("presupuestos:$espacioId:$periodo") {
            api.get("presupuestos") {
                parameter("espacioId", espacioId)
                parameter("periodo", periodo)
            }.leer()
        }

    suspend fun crear(peticion: CrearPresupuestoPeticion): Presupuesto =
        api.post("presupuestos") { setBody(peticion) }.leer()

    suspend fun actualizar(id: String, peticion: ActualizarPresupuestoPeticion): Presupuesto =
        api.patch("presupuestos/$id") { setBody(peticion) }.leer()
}
