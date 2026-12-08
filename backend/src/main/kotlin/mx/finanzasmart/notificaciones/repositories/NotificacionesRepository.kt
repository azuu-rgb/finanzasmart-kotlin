package mx.finanzasmart.notificaciones.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.notificaciones.entities.Notificacion
import mx.finanzasmart.notificaciones.entities.PresupuestoAfectado

class NotificacionesRepository(private val bd: BaseDatos) {

    private val consultaConsumo = """SELECT v.presupuesto_id, c.nombre AS categoria_nombre, p.umbral_alerta_pct, v.gastado, v.porcentaje_consumo
             FROM v_consumo_presupuesto v
             JOIN presupuesto p ON p.id = v.presupuesto_id
             JOIN categoria c ON c.id = p.categoria_id"""

    /** Presupuestos activos del espacio en los meses de las fechas dadas (YYYY-MM-DD), con su consumo actual. */
    fun presupuestosDelPeriodo(db: Db, espacioId: String, fechas: Collection<String>) = db.consultar(
        """$consultaConsumo
            WHERE p.espacio_id = $1 AND p.activo
              AND v.periodo_inicio IN (SELECT date_trunc('month', f)::date FROM unnest(string_to_array($2, ',')::date[]) AS f)""",
        espacioId, fechas.joinToString(","),
    ).map(::presupuestoAfectado)

    fun presupuesto(db: Db, presupuestoId: String) =
        db.consultar("$consultaConsumo WHERE p.id = $1 AND p.activo", presupuestoId).map(::presupuestoAfectado)

    private fun presupuestoAfectado(it: Fila) =
        PresupuestoAfectado(
            it.texto("presupuesto_id"), it.texto("categoria_nombre"), it.entero("umbral_alerta_pct"),
            it.numero("gastado"), it.numero("porcentaje_consumo"),
        )

    /** Borra las alertas de los niveles que ya no se cumplen, para que vuelvan a dispararse si se alcanzan otra vez. */
    fun retirarAlertas(db: Db, presupuestoId: String, niveles: List<String>) {
        if (niveles.isEmpty()) return
        db.ejecutar(
            "DELETE FROM alerta_presupuesto WHERE presupuesto_id = $1 AND nivel = ANY(string_to_array($2, ','))",
            presupuestoId, niveles.joinToString(","),
        )
    }

    /** Devuelve el id de la alerta, o null si ese nivel ya se había alertado (sin duplicados). */
    fun crearAlerta(db: Db, presupuestoId: String, nivel: String, porcentaje: Double, gastado: Double): String? = db.una(
        """INSERT INTO alerta_presupuesto (presupuesto_id, nivel, porcentaje_consumo, gasto_acumulado)
           VALUES ($1, $2, $3, $4)
           ON CONFLICT (presupuesto_id, nivel) DO NOTHING
           RETURNING id""",
        presupuestoId, nivel, porcentaje, gastado,
    )?.texto("id")

    /**
     * Personas del espacio que deben recibir el aviso: la dueña del espacio personal o los integrantes activos
     * de la familia, sin quienes desactivaron ese tipo de aviso en [preferencia] (columna de preferencia_usuario).
     */
    fun destinatarios(db: Db, espacioId: String, preferencia: String): List<String> {
        require(preferencia in PREFERENCIAS) { "Preferencia desconocida: $preferencia" }
        return db.consultar(
            """SELECT d.id
                 FROM (SELECT e.usuario_id AS id
                         FROM espacio_financiero e
                        WHERE e.id = $1 AND e.tipo = 'PERSONAL'
                       UNION
                       SELECT m.usuario_id AS id
                         FROM espacio_financiero e
                         JOIN miembro_familia m ON m.familia_id = e.familia_id AND m.estado = 'ACTIVO'
                        WHERE e.id = $1 AND e.tipo = 'FAMILIAR') d
                 JOIN usuario u ON u.id = d.id AND u.eliminado_en IS NULL
                 LEFT JOIN preferencia_usuario pu ON pu.usuario_id = d.id
                WHERE COALESCE(pu.$preferencia, true)""",
            espacioId,
        ).map { it.texto("id") }
    }

    fun crearNotificacion(db: Db, usuarioId: String, tipo: String, titulo: String, mensaje: String, entidadTipo: String, entidadId: String) {
        db.ejecutar(
            """INSERT INTO notificacion (usuario_id, tipo, titulo, mensaje, entidad_tipo, entidad_id)
               VALUES ($1, $2, $3, $4, $5, $6)""",
            usuarioId, tipo, titulo, mensaje, entidadTipo, entidadId,
        )
    }

    private companion object {
        val PREFERENCIAS = setOf("notif_alerta_presupuesto", "notif_meta")
    }

    suspend fun listar(usuarioId: String): List<Notificacion> = bd.consultar(
        """SELECT id, tipo, titulo, mensaje, entidad_tipo, entidad_id,
                  to_char(creada_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS creada_en,
                  (leida_en IS NOT NULL) AS leida
             FROM notificacion
            WHERE usuario_id = $1
            ORDER BY creada_en DESC, id DESC
            LIMIT 50""",
        usuarioId,
    ).map {
        Notificacion(
            it.texto("id"), it.texto("tipo"), it.texto("titulo"), it.texto("mensaje"), it.textoONulo("entidad_tipo"),
            it.textoONulo("entidad_id"), it.texto("creada_en"), it.booleano("leida"),
        )
    }

    suspend fun noLeidas(usuarioId: String): Int =
        bd.una("SELECT count(*)::int AS total FROM notificacion WHERE usuario_id = $1 AND leida_en IS NULL", usuarioId)!!.entero("total")

    suspend fun pertenece(usuarioId: String, id: String): Boolean =
        bd.una("SELECT 1 FROM notificacion WHERE id = $1 AND usuario_id = $2", id, usuarioId) != null

    suspend fun marcarLeida(usuarioId: String, id: String) {
        bd.ejecutar("UPDATE notificacion SET leida_en = now() WHERE id = $1 AND usuario_id = $2 AND leida_en IS NULL", id, usuarioId)
    }
}
