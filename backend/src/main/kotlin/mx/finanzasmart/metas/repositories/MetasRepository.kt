package mx.finanzasmart.metas.repositories

import kotlinx.serialization.json.Json as JsonSerializador
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.compartido.basedatos.Json
import mx.finanzasmart.compartido.basedatos.esViolacion
import mx.finanzasmart.metas.entities.Aporte
import mx.finanzasmart.metas.entities.Meta
import mx.finanzasmart.metas.entities.MetaGuardada
import mx.finanzasmart.metas.entities.PuntoSerie

/** Fila del reporte de metas: una por evento (o una sola sin eventos). */
data class FilaReporteMeta(
    val meta: Meta,
    val creadaEn: String,
    val totalAportado: Double,
    val cantidadAportes: Int,
    val promedioAporte: Double?,
    val ultimoAporte: String?,
    val eventosTotal: Int,
    val eventoId: String?,
    val eventoTipo: String?,
    val eventoFecha: String?,
    val eventoMonto: Double?,
    val integrante: String?,
    val acumuladoDespues: Double?,
    val datosAntes: JsonObject?,
    val datosDespues: JsonObject?,
    val serie: List<PuntoSerie>,
)

class MetasRepository(private val bd: BaseDatos) {
    private val json = JsonSerializador { ignoreUnknownKeys = true }

    private val consulta = """SELECT g.id, g.espacio_id, g.nombre, g.descripcion, g.monto_objetivo, g.moneda_codigo,
              to_char(g.fecha_limite, 'YYYY-MM-DD') AS fecha_limite, g.estado,
              v.aportado, v.porcentaje, v.restante
         FROM meta_ahorro g
         JOIN v_progreso_meta v ON v.meta_id = g.id"""

    private fun meta(f: Fila) = Meta(
        f.texto("id"), f.texto("nombre"), f.textoONulo("descripcion"), f.numero("monto_objetivo"), f.texto("moneda_codigo"),
        f.textoONulo("fecha_limite"), f.texto("estado"), f.numero("aportado"), f.numero("porcentaje"), f.numero("restante"),
    )

    suspend fun listar(espacioId: String): List<Meta> = bd.consultar(
        """$consulta
            WHERE g.espacio_id = $1 AND g.eliminada_en IS NULL
            ORDER BY CASE WHEN g.estado = 'ACTIVA' THEN 0 ELSE 1 END,
                     g.fecha_limite ASC NULLS LAST, g.creada_en ASC""",
        espacioId,
    ).map(::meta)

    fun obtener(db: Db, id: String): MetaGuardada? =
        db.una("$consulta WHERE g.id = $1 AND g.eliminada_en IS NULL", id)?.let { MetaGuardada(meta(it), it.texto("espacio_id")) }

    suspend fun obtener(id: String) = bd.conexion { obtener(it, id) }

    suspend fun aportes(metaId: String): List<Aporte> = bd.consultar(
        """SELECT id, monto, to_char(fecha_aporte, 'YYYY-MM-DD') AS fecha_aporte, nota
             FROM aporte_meta
            WHERE meta_id = $1 AND anulado_en IS NULL
            ORDER BY fecha_aporte DESC, creado_en DESC, id DESC""",
        metaId,
    ).map { Aporte(it.texto("id"), it.numero("monto"), it.texto("fecha_aporte"), it.textoONulo("nota")) }

    /**
     * Bloquea la meta para registrar un aporte. Si otra transacción la tenía bloqueada, espera y lo indica:
     * así un aporte concurrente que llega justo cuando la meta se logró no se rechaza.
     */
    fun bloquearParaAporte(db: Db, id: String): Pair<MetaGuardada?, Boolean> {
        val sql = "SELECT id, espacio_id FROM meta_ahorro WHERE id = $1 AND eliminada_en IS NULL FOR UPDATE"
        val punto = db.conexion.setSavepoint("bloquear_meta_aporte")
        val estabaBloqueada = try {
            db.consultar("$sql NOWAIT", id)
            db.conexion.releaseSavepoint(punto)
            false
        } catch (e: Exception) {
            if (!e.esViolacion("55P03")) throw e
            db.conexion.rollback(punto)
            db.consultar(sql, id)
            true
        }
        return obtener(db, id) to estabaBloqueada
    }

    fun registrarAporte(db: Db, metaId: String, monto: Double, fecha: String, nota: String?, usuarioId: String): Aporte = db.una(
        """INSERT INTO aporte_meta (meta_id, monto, fecha_aporte, registrado_por, nota)
           VALUES ($1, $2, $3::date, $4, $5)
           RETURNING id, monto, to_char(fecha_aporte, 'YYYY-MM-DD') AS fecha_aporte, nota""",
        metaId, monto, fecha, usuarioId, nota,
    )!!.let { Aporte(it.texto("id"), it.numero("monto"), it.texto("fecha_aporte"), it.textoONulo("nota")) }

    fun marcarLograda(db: Db, id: String) {
        db.ejecutar("UPDATE meta_ahorro SET estado = 'LOGRADA', lograda_en = now() WHERE id = $1 AND estado = 'ACTIVA'", id)
    }

    fun nombreDuplicado(db: Db, espacioId: String, nombre: String, excluirId: String? = null): Boolean = db.una(
        """SELECT 1 FROM meta_ahorro
            WHERE espacio_id = $1 AND lower(nombre) = lower($2) AND eliminada_en IS NULL
              AND ($3::uuid IS NULL OR id <> $3::uuid)
            LIMIT 1""",
        espacioId, nombre, excluirId,
    ) != null

    fun crear(
        db: Db, espacioId: String, nombre: String, descripcion: String?, montoObjetivo: Double, moneda: String, fechaLimite: String, usuarioId: String,
    ): String = db.una(
        """INSERT INTO meta_ahorro (espacio_id, nombre, descripcion, monto_objetivo, moneda_codigo, fecha_limite, creada_por)
           VALUES ($1, $2, $3, $4, $5, $6::date, $7)
           RETURNING id""",
        espacioId, nombre, descripcion, montoObjetivo, moneda, fechaLimite, usuarioId,
    )!!.texto("id")

    fun actualizar(db: Db, id: String, nombre: String?, descripcion: String?, montoObjetivo: Double?, fechaLimite: String?, estado: String?) {
        db.ejecutar(
            """UPDATE meta_ahorro
                  SET nombre = CASE WHEN $2::boolean THEN $3 ELSE nombre END,
                      descripcion = CASE WHEN $4::boolean THEN $5 ELSE descripcion END,
                      monto_objetivo = CASE WHEN $6::boolean THEN $7 ELSE monto_objetivo END,
                      fecha_limite = CASE WHEN $8::boolean THEN $9::date ELSE fecha_limite END,
                      estado = CASE WHEN $10::boolean THEN $11 ELSE estado END
                WHERE id = $1""",
            id, nombre != null, nombre, descripcion != null, descripcion, montoObjetivo != null, montoObjetivo,
            fechaLimite != null, fechaLimite, estado != null, estado,
        )
    }

    /** Historial por meta: aportes (con acumulado) y cambios registrados en la bitácora de auditoría. */
    suspend fun reportes(espacioId: String, metaId: String?, desde: String?, hasta: String?, estado: String, limite: Int): List<FilaReporteMeta> =
        bd.consultar(
            """WITH metas AS (
                 SELECT g.id, g.espacio_id, g.nombre, g.descripcion, g.monto_objetivo, g.moneda_codigo,
                        to_char(g.fecha_limite, 'YYYY-MM-DD') AS fecha_limite,
                        g.fecha_limite AS fecha_limite_orden,
                        to_char(g.creada_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS creada_en,
                        g.estado, v.aportado, v.porcentaje, v.restante
                   FROM meta_ahorro g
                   JOIN v_progreso_meta v ON v.meta_id = g.id
                  WHERE g.espacio_id = $1 AND g.eliminada_en IS NULL
                    AND ($2::uuid IS NULL OR g.id = $2::uuid)
                    AND ($5::text = 'TODAS'
                      OR ($5::text = 'ACTIVAS' AND g.estado = 'ACTIVA')
                      OR ($5::text = 'LOGRADAS' AND g.estado = 'LOGRADA'))
               ),
               aportes_base AS (
                 SELECT a.meta_id, a.id::text AS evento_id, 'APORTE'::text AS evento_tipo,
                        to_char(a.fecha_aporte, 'YYYY-MM-DD') AS evento_fecha,
                        a.fecha_aporte::timestamp AS orden_fecha, a.monto AS evento_monto,
                        concat_ws(' ', p.nombres, p.apellidos) AS integrante,
                        SUM(a.monto) OVER (
                          PARTITION BY a.meta_id ORDER BY a.fecha_aporte, a.creado_en, a.id
                          ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                        ) AS acumulado_despues
                   FROM aporte_meta a
                   JOIN metas m ON m.id = a.meta_id
                   LEFT JOIN perfil_usuario p ON p.usuario_id = a.registrado_por
                  WHERE a.anulado_en IS NULL
               ),
               aportes_filtrados AS (
                 SELECT a.* FROM aportes_base a
                  WHERE ($3::date IS NULL OR a.evento_fecha::date >= $3::date)
                    AND ($4::date IS NULL OR a.evento_fecha::date <= $4::date)
               ),
               auditoria_filtrada AS (
                 SELECT a.entidad_id AS meta_id, a.id::text AS evento_id,
                        CASE WHEN a.datos_despues ->> 'estado' = 'LOGRADA' THEN 'LOGRADA' ELSE 'ACTUALIZADA' END AS evento_tipo,
                        to_char(a.ocurrido_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS evento_fecha,
                        a.ocurrido_en AS orden_fecha, NULL::numeric AS evento_monto,
                        concat_ws(' ', p.nombres, p.apellidos) AS integrante,
                        a.datos_antes, a.datos_despues,
                        CASE WHEN a.accion = 'CREAR' THEN 'CREADA' ELSE NULL END AS evento_creado
                   FROM auditoria a
                   JOIN metas m ON m.id = a.entidad_id
                   LEFT JOIN perfil_usuario p ON p.usuario_id = a.usuario_id
                  WHERE a.entidad = 'meta_ahorro'
                    AND ($3::date IS NULL OR a.ocurrido_en::date >= $3::date)
                    AND ($4::date IS NULL OR a.ocurrido_en::date <= $4::date)
               ),
               eventos AS (
                 SELECT meta_id, evento_id, evento_tipo, evento_fecha, orden_fecha, evento_monto,
                        integrante, acumulado_despues, NULL::jsonb AS datos_antes, NULL::jsonb AS datos_despues
                   FROM aportes_filtrados
                 UNION ALL
                 SELECT meta_id, evento_id, COALESCE(evento_creado, evento_tipo), evento_fecha, orden_fecha, evento_monto,
                        integrante, NULL::numeric, datos_antes, datos_despues
                   FROM auditoria_filtrada
               ),
               eventos_rankeados AS (
                 SELECT e.*, row_number() OVER (PARTITION BY meta_id ORDER BY orden_fecha DESC, evento_id DESC) AS numero,
                        count(*) OVER (PARTITION BY meta_id) AS total_eventos
                   FROM eventos e
               ),
               resumen AS (
                 SELECT meta_id, SUM(evento_monto) AS total_aportado, COUNT(*)::int AS cantidad_aportes,
                        AVG(evento_monto) AS promedio_aporte, MAX(evento_fecha) AS ultimo_aporte
                   FROM aportes_filtrados GROUP BY meta_id
               ),
               aportes_diarios AS (
                 SELECT meta_id, evento_fecha AS fecha, MAX(acumulado_despues) AS acumulado
                   FROM aportes_base
                  WHERE ($3::date IS NULL OR evento_fecha::date >= $3::date)
                    AND ($4::date IS NULL OR evento_fecha::date <= $4::date)
                  GROUP BY meta_id, evento_fecha
               ),
               series AS (
                 SELECT meta_id, json_agg(json_build_object('fecha', fecha, 'acumulado', acumulado) ORDER BY fecha) AS serie_aportes
                   FROM aportes_diarios GROUP BY meta_id
               )
               SELECT m.*, COALESCE(s.total_aportado, 0) AS total_aportado,
                      COALESCE(s.cantidad_aportes, 0) AS cantidad_aportes, s.promedio_aporte, s.ultimo_aporte,
                      COALESCE(e.total_eventos, 0)::int AS eventos_total, e.evento_id, e.evento_tipo,
                      e.evento_fecha, e.evento_monto, e.integrante, e.acumulado_despues,
                      e.datos_antes, e.datos_despues, se.serie_aportes
                 FROM metas m
                 LEFT JOIN resumen s ON s.meta_id = m.id
                 LEFT JOIN series se ON se.meta_id = m.id
                 LEFT JOIN eventos_rankeados e ON e.meta_id = m.id AND e.numero <= $6
                ORDER BY m.fecha_limite_orden ASC NULLS LAST, m.nombre ASC, e.orden_fecha DESC NULLS LAST""",
            espacioId, metaId, desde, hasta, estado, limite,
        ).map { f ->
            fun objeto(columna: String) = (f[columna] as Json?)?.let { json.parseToJsonElement(it.texto) as? JsonObject }
            FilaReporteMeta(
                meta = meta(f),
                creadaEn = f.texto("creada_en"),
                totalAportado = f.numero("total_aportado"),
                cantidadAportes = f.entero("cantidad_aportes"),
                promedioAporte = f.numeroONulo("promedio_aporte"),
                ultimoAporte = f.textoONulo("ultimo_aporte"),
                eventosTotal = f.entero("eventos_total"),
                eventoId = f.textoONulo("evento_id"),
                eventoTipo = f.textoONulo("evento_tipo"),
                eventoFecha = f.textoONulo("evento_fecha"),
                eventoMonto = f.numeroONulo("evento_monto"),
                integrante = f.textoONulo("integrante")?.ifBlank { null },
                acumuladoDespues = f.numeroONulo("acumulado_despues"),
                datosAntes = objeto("datos_antes"),
                datosDespues = objeto("datos_despues"),
                serie = (f["serie_aportes"] as Json?)?.let { s ->
                    (json.parseToJsonElement(s.texto) as JsonArray).map {
                        val o = it.jsonObject
                        PuntoSerie(o["fecha"]!!.jsonPrimitive.content, o["acumulado"]?.jsonPrimitive?.doubleOrNull ?: 0.0)
                    }
                } ?: emptyList(),
            )
        }
}
