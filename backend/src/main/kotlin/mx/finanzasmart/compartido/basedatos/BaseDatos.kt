package mx.finanzasmart.compartido.basedatos

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.postgresql.util.PGobject
import org.postgresql.util.PSQLException
import java.math.BigDecimal
import java.net.URI
import java.net.URLDecoder
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

/** Una fila de resultado: columnas por nombre, con lectores tipados. */
class Fila(private val valores: Map<String, Any?>) {
    operator fun get(columna: String): Any? = valores[columna]
    fun texto(columna: String): String = textoONulo(columna) ?: error("La columna $columna es nula")
    fun textoONulo(columna: String): String? = valores[columna]?.toString()
    fun numero(columna: String): Double = numeroONulo(columna) ?: 0.0
    fun numeroONulo(columna: String): Double? = when (val v = valores[columna]) {
        null -> null
        is Number -> v.toDouble()
        else -> v.toString().toDouble()
    }
    fun entero(columna: String): Int = (valores[columna] as Number).toInt()
    fun booleano(columna: String): Boolean = valores[columna] as? Boolean ?: false
    fun instante(columna: String): OffsetDateTime = valores[columna] as OffsetDateTime
    fun instanteONulo(columna: String): OffsetDateTime? = valores[columna] as OffsetDateTime?
}

/** Acceso a SQL sobre una conexión (dentro o fuera de transacción). Los parámetros se escriben como $1, $2... */
class Db(val conexion: Connection) {
    private val alConfirmar = mutableListOf<() -> Unit>()

    /** Registra [accion] para después del COMMIT (avisos en tiempo real); fuera de transacción corre al instante. */
    fun despuesDeConfirmar(accion: () -> Unit) {
        if (conexion.autoCommit) accion() else alConfirmar += accion
    }

    internal fun confirmado() {
        alConfirmar.forEach { runCatching(it) }
        alConfirmar.clear()
    }
    fun consultar(sql: String, vararg parametros: Any?): List<Fila> = preparar(sql, parametros).use { ps ->
        ps.executeQuery().use { leer(it) }
    }

    fun una(sql: String, vararg parametros: Any?): Fila? = consultar(sql, *parametros).firstOrNull()

    fun ejecutar(sql: String, vararg parametros: Any?): Int = preparar(sql, parametros).use { it.executeUpdate() }

    /** Ejecuta un guion con varias sentencias (migraciones). */
    fun guion(sql: String) {
        conexion.createStatement().use { it.execute(sql) }
    }

    private fun preparar(sql: String, parametros: Array<out Any?>): PreparedStatement {
        val orden = mutableListOf<Int>()
        val convertido = MARCADOR.replace(sql) { m ->
            orden += m.groupValues[1].toInt()
            "?"
        }
        val ps = conexion.prepareStatement(convertido)
        orden.forEachIndexed { i, n ->
            val v = parametros.getOrElse(n - 1) { error("Falta el parámetro \$$n") }
            val pos = i + 1
            when (v) {
                null -> ps.setNull(pos, Types.OTHER)
                is String -> ps.setString(pos, v)
                is Int -> ps.setInt(pos, v)
                is Long -> ps.setLong(pos, v)
                is Double -> ps.setBigDecimal(pos, BigDecimal.valueOf(v))
                is BigDecimal -> ps.setBigDecimal(pos, v)
                is Boolean -> ps.setBoolean(pos, v)
                is UUID -> ps.setObject(pos, v)
                is LocalDate -> ps.setObject(pos, v)
                is Json -> ps.setObject(pos, PGobject().apply { type = "jsonb"; value = v.texto })
                else -> ps.setObject(pos, v)
            }
        }
        return ps
    }

    private fun leer(rs: ResultSet): List<Fila> {
        val meta = rs.metaData
        val filas = mutableListOf<Fila>()
        while (rs.next()) {
            val mapa = HashMap<String, Any?>(meta.columnCount)
            for (i in 1..meta.columnCount) {
                val nombre = meta.getColumnLabel(i)
                mapa[nombre] = when (meta.getColumnTypeName(i)) {
                    "timestamptz" -> rs.getObject(i, OffsetDateTime::class.java)
                    "date" -> rs.getString(i)
                    "json", "jsonb" -> rs.getString(i)?.let { Json(it) }
                    "uuid", "bpchar", "inet" -> rs.getString(i)
                    "_text", "_varchar", "_uuid" -> (rs.getArray(i)?.array as Array<*>?)?.map { it?.toString() }
                    else -> rs.getObject(i)
                }
            }
            filas += Fila(mapa)
        }
        return filas
    }

    companion object {
        private val MARCADOR = Regex("""\$(\d+)""")
    }
}

/** Valor JSON que se guarda en columnas jsonb o se lee de ellas. */
@JvmInline
value class Json(val texto: String)

/** Pool de conexiones a PostgreSQL (Neon en la nube) y transacciones. */
class BaseDatos(databaseUrl: String) : AutoCloseable {
    val fuente: HikariDataSource = HikariDataSource(configurar(databaseUrl))

    suspend fun <T> conexion(bloque: (Db) -> T): T = withContext(Dispatchers.IO) {
        fuente.connection.use { bloque(Db(it)) }
    }

    suspend fun consultar(sql: String, vararg parametros: Any?): List<Fila> = conexion { it.consultar(sql, *parametros) }

    suspend fun una(sql: String, vararg parametros: Any?): Fila? = consultar(sql, *parametros).firstOrNull()

    suspend fun ejecutar(sql: String, vararg parametros: Any?): Int = conexion { it.ejecutar(sql, *parametros) }

    /** Ejecuta [bloque] en una transacción; [usuarioId] queda disponible para la bitácora (fn_auditar). */
    suspend fun <T> tx(usuarioId: String? = null, bloque: (Db) -> T): T = withContext(Dispatchers.IO) {
        fuente.connection.use { c ->
            c.autoCommit = false
            try {
                val db = Db(c)
                if (usuarioId != null) db.consultar("SELECT set_config('app.usuario_id', $1, true)", usuarioId)
                val r = bloque(db)
                c.commit()
                db.confirmado()
                r
            } catch (e: Throwable) {
                runCatching { c.rollback() }
                throw e
            } finally {
                c.autoCommit = true
            }
        }
    }

    override fun close() = fuente.close()

    companion object {
        /** Convierte una URL postgres://usuario:clave@host/bd?sslmode=require en configuración JDBC. */
        fun configurar(databaseUrl: String): HikariConfig {
            val uri = URI(databaseUrl)
            val query = (uri.rawQuery ?: "").split('&').filter { it.isNotBlank() }.associate {
                val (k, v) = (it.split('=', limit = 2) + "").take(2)
                k to URLDecoder.decode(v, Charsets.UTF_8)
            }
            val (usuario, clave) = (uri.rawUserInfo ?: "").split(':', limit = 2).map { URLDecoder.decode(it, Charsets.UTF_8) }
                .let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
            val puerto = if (uri.port > 0) uri.port else 5432
            val sslmode = query["sslmode"]
            val tls = sslmode != null && sslmode != "disable"
            val params = buildList {
                // Los parámetros de texto se envían sin tipo: PostgreSQL infiere uuid, date, etc.
                add("stringtype=unspecified")
                if (tls) {
                    add("sslmode=verify-full")
                    add("sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory")
                }
            }.joinToString("&")
            return HikariConfig().apply {
                jdbcUrl = "jdbc:postgresql://${uri.host}:$puerto${uri.path}?$params"
                username = usuario
                password = clave
                maximumPoolSize = 5
                connectionTimeout = 15_000
                poolName = "finanzasmart"
            }
        }
    }
}

/** Código SQLSTATE y restricción de una excepción de PostgreSQL. */
fun Throwable.violacion(): Pair<String?, String?>? =
    (this as? PSQLException)?.let { it.sqlState to it.serverErrorMessage?.constraint }

fun Throwable.esViolacion(codigo: String, vararg restricciones: String): Boolean {
    val (estado, restriccion) = violacion() ?: return false
    return estado == codigo && (restricciones.isEmpty() || restriccion in restricciones)
}
