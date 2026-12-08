package mx.finanzasmart.app.familia.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.exigirExito
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.familia.entities.CodigoFamilia
import mx.finanzasmart.app.familia.entities.ConsultaInvitacion
import mx.finanzasmart.app.familia.entities.CrearFamiliaPeticion
import mx.finanzasmart.app.familia.entities.CrearInvitacionPeticion
import mx.finanzasmart.app.familia.entities.Familia
import mx.finanzasmart.app.familia.entities.FamiliaCreada
import mx.finanzasmart.app.familia.entities.InvitacionCreada
import mx.finanzasmart.app.familia.entities.ResumenFamiliar
import mx.finanzasmart.app.familia.entities.UnionFamilia
import mx.finanzasmart.app.familia.entities.UnirseFamiliaPeticion

class FamiliaRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun crear(nombre: String): FamiliaCreada = api.post("familias") { setBody(CrearFamiliaPeticion(nombre)) }.leer()

    suspend fun unirse(codigo: String): UnionFamilia = api.post("familias/unirse") { setBody(UnirseFamiliaPeticion(codigo)) }.leer()

    suspend fun detalle(id: String): Familia = cache.obtener("familia:$id") { api.get("familias/$id").leer() }

    suspend fun resumen(id: String): ResumenFamiliar =
        cache.obtener("familia-resumen:$id") { api.get("familias/$id/resumen").leer() }

    suspend fun regenerarCodigo(id: String): CodigoFamilia = api.post("familias/$id/codigo").leer()

    suspend fun invitar(id: String, correo: String, rol: String): InvitacionCreada =
        api.post("familias/$id/invitaciones") { setBody(CrearInvitacionPeticion(correo, rol)) }.leer()

    suspend fun cancelarInvitacion(id: String, invitacionId: String): Unit =
        api.post("familias/$id/invitaciones/$invitacionId/cancelar").exigirExito()

    suspend fun consultarInvitacion(token: String): ConsultaInvitacion = api.get("invitaciones/$token").leer()

    suspend fun aceptarInvitacion(token: String): UnionFamilia = api.post("invitaciones/$token/aceptar").leer()
}
