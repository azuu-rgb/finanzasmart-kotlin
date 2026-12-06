package mx.finanzasmart.compartido.basedatos

import org.slf4j.LoggerFactory

/**
 * Aplica en orden los .sql de resources/db/migraciones que aún no se hayan ejecutado.
 * Usa la misma tabla schema_migrations y el mismo candado que la versión anterior de la API,
 * así la base de datos que ya existe en la nube se reutiliza sin cambios.
 */
object Migraciones {
    private val log = LoggerFactory.getLogger("Migraciones")
    private const val CARPETA = "db/migraciones"
    private val ARCHIVOS = listOf(
        "0001_esquema_inicial.sql",
        "0002_auth_registro_y_codigo_familia.sql",
        "0003_sesion_motivo_revocacion.sql",
        "0004_categorias_predeterminadas.sql",
        "0005_consejos_ia.sql",
    )

    fun aplicar(bd: BaseDatos): List<String> = bd.fuente.connection.use { c ->
        val db = Db(c)
        db.consultar("SELECT pg_advisory_lock($1, $2)", 1_146_711_890, 1)
        try {
            db.ejecutar(
                """CREATE TABLE IF NOT EXISTS schema_migrations (
                   nombre text PRIMARY KEY, aplicada_en timestamptz NOT NULL DEFAULT now())""",
            )
            val hechas = db.consultar("SELECT nombre FROM schema_migrations").map { it.texto("nombre") }.toSet()
            val aplicadas = mutableListOf<String>()
            for (archivo in ARCHIVOS.sorted()) {
                if (archivo in hechas) continue
                val sql = Migraciones::class.java.classLoader.getResource("$CARPETA/$archivo")?.readText()
                    ?: error("No se encontró la migración $archivo")
                c.autoCommit = false
                try {
                    db.guion(sql)
                    db.ejecutar("INSERT INTO schema_migrations(nombre) VALUES ($1)", archivo)
                    c.commit()
                    aplicadas += archivo
                    log.info("Migración aplicada: {}", archivo)
                } catch (e: Exception) {
                    runCatching { c.rollback() }
                    throw IllegalStateException("Migración $archivo falló: ${e.message}", e)
                } finally {
                    c.autoCommit = true
                }
            }
            aplicadas
        } finally {
            db.consultar("SELECT pg_advisory_unlock($1, $2)", 1_146_711_890, 1)
        }
    }
}
