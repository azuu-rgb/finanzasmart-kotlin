package mx.finanzasmart.actividad.repositories

import com.mongodb.ErrorCategory
import com.mongodb.MongoWriteException
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.Sorts
import com.mongodb.kotlin.client.coroutine.MongoClient
import kotlinx.coroutines.flow.toList
import mx.finanzasmart.actividad.entities.EventoActividad
import java.util.concurrent.TimeUnit

/** Almacén NoSQL de la bitácora de actividad. */
interface ActividadRepository {
    val nombre: String
    suspend fun preparar() {}
    suspend fun guardar(evento: EventoActividad)
    suspend fun listar(usuarioId: String, limite: Int): List<EventoActividad>
    fun cerrar() {}
}

/** MongoDB (por ejemplo MongoDB Atlas, nivel gratuito) con la colección "actividad". */
class ActividadMongoRepository(uri: String, baseDatos: String) : ActividadRepository {
    override val nombre = "mongodb"
    private val cliente = MongoClient.create(uri)
    private val coleccion = cliente.getDatabase(baseDatos).getCollection<EventoActividad>("actividad")

    override suspend fun preparar() {
        coleccion.createIndex(
            Indexes.compoundIndex(Indexes.ascending("usuarioId"), Indexes.descending("marcaTiempo")),
            IndexOptions().name("usuario_fecha"),
        )
    }

    override suspend fun guardar(evento: EventoActividad) {
        try {
            coleccion.insertOne(evento)
        } catch (e: MongoWriteException) {
            // Idempotente: si RabbitMQ entrega el mismo mensaje dos veces, el _id repetido se ignora.
            if (e.error.category != ErrorCategory.DUPLICATE_KEY) throw e
        }
    }

    override suspend fun listar(usuarioId: String, limite: Int): List<EventoActividad> =
        coleccion.find(Filters.eq("usuarioId", usuarioId))
            .sort(Sorts.descending("marcaTiempo"))
            .limit(limite)
            .maxTime(5, TimeUnit.SECONDS)
            .toList()

    override fun cerrar() = cliente.close()
}

/** Sin MONGODB_URI: la bitácora queda deshabilitada y el resto del API funciona igual. */
class ActividadDeshabilitada : ActividadRepository {
    override val nombre = "deshabilitado"
    override suspend fun guardar(evento: EventoActividad) {}
    override suspend fun listar(usuarioId: String, limite: Int): List<EventoActividad> = emptyList()
}

/** Para pruebas y desarrollo local. */
class ActividadEnMemoria : ActividadRepository {
    override val nombre = "memoria"
    private val eventos = java.util.concurrent.ConcurrentHashMap<String, EventoActividad>()
    override suspend fun guardar(evento: EventoActividad) { eventos.putIfAbsent(evento.id, evento) }
    override suspend fun listar(usuarioId: String, limite: Int) =
        eventos.values.filter { it.usuarioId == usuarioId }.sortedByDescending { it.marcaTiempo }.take(limite)
}
