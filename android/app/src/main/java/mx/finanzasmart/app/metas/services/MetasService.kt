package mx.finanzasmart.app.metas.services

import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla
import mx.finanzasmart.app.metas.entities.AportePeticion
import mx.finanzasmart.app.metas.entities.CrearMetaPeticion
import mx.finanzasmart.app.metas.entities.Meta
import mx.finanzasmart.app.metas.repositories.MetasRepository
import java.time.LocalDate

/** Reglas de negocio de las metas de ahorro y sus aportes. */
class MetasService(private val repositorio: MetasRepository) {

    /** Primero las metas activas, luego las logradas y al final las demás. */
    suspend fun listar(espacioId: String): List<Meta> =
        repositorio.listar(espacioId).sortedBy { listOf("ACTIVA", "LOGRADA", "PAUSADA", "CANCELADA").indexOf(it.estado) }

    /** Crea la meta y devuelve el mensaje para la persona. */
    suspend fun crear(espacioId: String, nombre: String, montoTexto: String, fechaTexto: String): String {
        val monto = Reglas.monto(montoTexto)
        val fecha = Reglas.fecha(fechaTexto)
        regla(nombre.isNotBlank(), "Ponle un nombre a la meta.")
        regla(monto != null, "Escribe el monto objetivo, con máximo 2 decimales.")
        regla(fecha != null && fecha.isAfter(LocalDate.now()), "La fecha límite debe ser futura (AAAA-MM-DD).")
        val meta = repositorio.crear(CrearMetaPeticion(espacioId, nombre.trim(), null, monto!!, fecha.toString()))
        return "Meta «${meta.nombre}» creada."
    }

    /** Registra un aporte y devuelve el mensaje para la persona. */
    suspend fun aportar(meta: Meta, montoTexto: String, nota: String): String {
        val monto = Reglas.monto(montoTexto)
        regla(monto != null, "Escribe un monto mayor a cero, con máximo 2 decimales.")
        regla(meta.estado == "ACTIVA", "Solo se puede aportar a metas activas.")
        val r = repositorio.aportar(meta.id, AportePeticion(monto!!, nota = nota.trim().ifEmpty { null }))
        return if (r.lograda) {
            "¡Felicidades! Lograste la meta «${r.meta.nombre}»."
        } else {
            "Aporte registrado: llevas ${"%.0f".format(r.meta.porcentaje)} %."
        }
    }
}
