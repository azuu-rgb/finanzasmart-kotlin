package mx.finanzasmart.app.movimientos.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.movimientos.entities.ActualizarMovimientoPeticion
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.entities.CrearMovimientoPeticion
import mx.finanzasmart.app.movimientos.entities.Cuenta
import mx.finanzasmart.app.movimientos.entities.Movimiento
import mx.finanzasmart.app.movimientos.entities.MovimientoEliminado
import mx.finanzasmart.app.movimientos.entities.PaginaMovimientos

class MovimientosRepository(private val api: HttpClient, private val cache: CacheOffline) {

    suspend fun listar(espacioId: String, tipo: String? = null, pagina: Int = 1, limite: Int = 50): PaginaMovimientos =
        cache.obtener("movimientos:$espacioId:$tipo:$pagina:$limite") {
            api.get("movimientos") {
                parameter("espacioId", espacioId)
                parameter("tipo", tipo)
                parameter("pagina", pagina)
                parameter("limite", limite)
            }.leer()
        }

    suspend fun crear(peticion: CrearMovimientoPeticion): Movimiento =
        api.post("movimientos") { setBody(peticion) }.leer()

    suspend fun actualizar(id: String, peticion: ActualizarMovimientoPeticion): Movimiento =
        api.patch("movimientos/$id") { setBody(peticion) }.leer()

    suspend fun eliminar(id: String): MovimientoEliminado =
        api.delete("movimientos/$id").leer()

    suspend fun cuentas(espacioId: String): List<Cuenta> =
        cache.obtener("cuentas:$espacioId") {
            api.get("cuentas") { parameter("espacioId", espacioId) }.leer()
        }

    suspend fun categorias(espacioId: String, tipo: String): List<Categoria> =
        cache.obtener("categorias:$espacioId:$tipo") {
            api.get("categorias") {
                parameter("espacioId", espacioId)
                parameter("tipo", tipo)
            }.leer()
        }
}
