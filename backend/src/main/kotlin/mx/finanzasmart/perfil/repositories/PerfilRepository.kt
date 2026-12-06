package mx.finanzasmart.perfil.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.perfil.entities.Perfil

class PerfilRepository(private val bd: BaseDatos) {

    suspend fun obtener(usuarioId: String): Perfil? = bd.una(
        """SELECT u.correo, p.nombres, p.apellidos, p.telefono, COALESCE(pr.moneda_codigo, 'MXN') AS moneda_codigo
             FROM usuario u
             JOIN perfil_usuario p ON p.usuario_id = u.id
             LEFT JOIN preferencia_usuario pr ON pr.usuario_id = u.id
            WHERE u.id = $1 AND u.eliminado_en IS NULL""",
        usuarioId,
    )?.let { Perfil(it.texto("correo"), it.texto("nombres"), it.texto("apellidos"), it.textoONulo("telefono"), it.texto("moneda_codigo")) }

    suspend fun monedaActiva(codigo: String): Boolean = bd.una("SELECT 1 FROM moneda WHERE codigo = $1 AND activa", codigo) != null

    /** Solo cambia los campos que llegan (COALESCE conserva el valor actual). */
    fun actualizarPerfil(db: Db, usuarioId: String, nombres: String?, apellidos: String?, telefono: String?) {
        db.ejecutar(
            """UPDATE perfil_usuario SET nombres = COALESCE($2, nombres), apellidos = COALESCE($3, apellidos),
                      telefono = COALESCE($4, telefono), actualizado_en = now() WHERE usuario_id = $1""",
            usuarioId, nombres, apellidos, telefono,
        )
    }

    /** La fila de preferencias se crea la primera vez que se guarda una. */
    fun guardarMoneda(db: Db, usuarioId: String, moneda: String) {
        db.ejecutar(
            """INSERT INTO preferencia_usuario (usuario_id, moneda_codigo) VALUES ($1, $2)
               ON CONFLICT (usuario_id) DO UPDATE SET moneda_codigo = EXCLUDED.moneda_codigo, actualizado_en = now()""",
            usuarioId, moneda,
        )
    }

    fun guardarHash(db: Db, usuarioId: String, hash: String) {
        db.ejecutar("UPDATE usuario SET password_hash = $2, actualizado_en = now() WHERE id = $1", usuarioId, hash)
    }

    /** Cierra todas las sesiones de la persona menos la que hace el cambio. */
    fun revocarOtrasSesiones(db: Db, usuarioId: String, sesionActualId: String?) {
        db.ejecutar(
            """UPDATE sesion SET revocada_en = now(), motivo_revocacion = 'CAMBIO_PASSWORD'
                WHERE usuario_id = $1 AND revocada_en IS NULL AND ($2::uuid IS NULL OR id <> $2::uuid)""",
            usuarioId, sesionActualId,
        )
    }
}
