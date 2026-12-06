package mx.finanzasmart.consejos.repositories

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json as JsonSerializador
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Json
import mx.finanzasmart.consejos.entities.Consejo
import mx.finanzasmart.consejos.entities.DatosFinancieros
import mx.finanzasmart.consejos.entities.GastoCategoria
import mx.finanzasmart.consejos.entities.MesFinanciero
import mx.finanzasmart.consejos.entities.MetaResumen
import mx.finanzasmart.consejos.entities.PresupuestoResumen
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.math.round

data class ConsejosGuardados(val modelo: String, val consejos: List<Consejo>, val generadoEn: OffsetDateTime)

class ConsejosRepository(private val bd: BaseDatos) {
    private val json = JsonSerializador { ignoreUnknownKeys = true }
    private val serializadorLista = ListSerializer(Consejo.serializer())

    /** Resumen de los últimos 3 meses hasta [hoy]. Solo totales y nombres de categorías y metas. */
    suspend fun datos(espacioId: String, moneda: String, hoy: String, soloPropios: Boolean, usuarioId: String): DatosFinancieros = bd.conexion { db ->
        val rango = """m.espacio_id = $1 AND m.eliminado_en IS NULL
          AND m.fecha_operacion >= (date_trunc('month', $2::date) - interval '2 months')::date
          AND m.fecha_operacion <= $2::date
          AND (NOT $3::boolean OR m.registrado_por = $4::uuid)"""
        val porMes = db.consultar(
            """SELECT to_char(date_trunc('month', m.fecha_operacion), 'YYYY-MM') AS mes, m.tipo, SUM(m.monto) AS total
                 FROM movimiento m WHERE $rango AND m.tipo IN ('INGRESO','GASTO') GROUP BY 1, 2""",
            espacioId, hoy, soloPropios, usuarioId,
        )
        val porCategoria = db.consultar(
            """SELECT COALESCE(c.nombre, 'Sin categoría') AS categoria,
                      SUM(CASE WHEN m.fecha_operacion >= date_trunc('month', $2::date)::date THEN m.monto ELSE 0 END) AS mes_actual,
                      SUM(CASE WHEN m.fecha_operacion <  date_trunc('month', $2::date)::date THEN m.monto ELSE 0 END) / 2.0 AS promedio_anteriores
                 FROM movimiento m LEFT JOIN categoria c ON c.id = m.categoria_id
                WHERE $rango AND m.tipo = 'GASTO'
                GROUP BY 1 ORDER BY mes_actual DESC, promedio_anteriores DESC LIMIT 8""",
            espacioId, hoy, soloPropios, usuarioId,
        )
        val presupuestos = db.consultar(
            """SELECT COALESCE(c.nombre, 'General') AS categoria, v.limite, v.gastado, v.porcentaje_consumo, v.umbral_alerta_pct
                 FROM v_consumo_presupuesto v
                 JOIN presupuesto p ON p.id = v.presupuesto_id AND p.activo
                 LEFT JOIN categoria c ON c.id = v.categoria_id
                WHERE v.espacio_id = $1 AND v.periodo_inicio = date_trunc('month', $2::date)::date
                ORDER BY v.porcentaje_consumo DESC""",
            espacioId, hoy,
        )
        val metas = db.consultar(
            """SELECT g.nombre, g.monto_objetivo, p.aportado, to_char(g.fecha_limite, 'YYYY-MM-DD') AS fecha_limite
                 FROM meta_ahorro g JOIN v_progreso_meta p ON p.meta_id = g.id
                WHERE g.espacio_id = $1 AND g.estado = 'ACTIVA' AND g.eliminada_en IS NULL
                ORDER BY g.fecha_limite NULLS LAST, g.creada_en""",
            espacioId,
        )
        val inicioMes = LocalDate.parse(hoy).withDayOfMonth(1)
        val meses = listOf(2L, 1L, 0L).map { atras ->
            val clave = inicioMes.minusMonths(atras).toString().take(7)
            fun total(tipo: String) = porMes.firstOrNull { it.texto("mes") == clave && it.texto("tipo") == tipo }?.numero("total") ?: 0.0
            MesFinanciero(clave, total("INGRESO"), total("GASTO"))
        }
        DatosFinancieros(
            moneda = moneda,
            hoy = hoy,
            alcance = if (soloPropios) "SOLO_PROPIOS" else "ESPACIO",
            meses = meses,
            gastoPorCategoria = porCategoria.map {
                GastoCategoria(it.texto("categoria"), it.numero("mes_actual"), round(it.numero("promedio_anteriores") * 100) / 100)
            },
            presupuestos = presupuestos.map {
                PresupuestoResumen(it.texto("categoria"), it.numero("limite"), it.numero("gastado"), it.numero("porcentaje_consumo"), it.entero("umbral_alerta_pct"))
            },
            metas = metas.map { MetaResumen(it.texto("nombre"), it.numero("monto_objetivo"), it.numero("aportado"), it.textoONulo("fecha_limite")) },
        )
    }

    /** Se guarda una respuesta del modelo por espacio y por día para no llamarlo en cada visita. */
    suspend fun consejosDelDia(espacioId: String, usuarioId: String?, fecha: String): ConsejosGuardados? = bd.una(
        """SELECT modelo, consejos, generado_en FROM consejo_ia
            WHERE espacio_id = $1 AND usuario_id IS NOT DISTINCT FROM $2::uuid AND fecha = $3::date""",
        espacioId, usuarioId, fecha,
    )?.let {
        ConsejosGuardados(it.texto("modelo"), json.decodeFromString(serializadorLista, (it["consejos"] as Json).texto), it.instante("generado_en"))
    }

    fun guardar(db: Db, espacioId: String, usuarioId: String?, fecha: String, modelo: String, consejos: List<Consejo>) {
        db.ejecutar(
            """INSERT INTO consejo_ia (espacio_id, usuario_id, fecha, modelo, consejos)
               VALUES ($1, $2, $3::date, $4, $5)
               ON CONFLICT (espacio_id, COALESCE(usuario_id, '00000000-0000-0000-0000-000000000000'::uuid), fecha) DO NOTHING""",
            espacioId, usuarioId, fecha, modelo, Json(json.encodeToString(serializadorLista, consejos)),
        )
    }
}
