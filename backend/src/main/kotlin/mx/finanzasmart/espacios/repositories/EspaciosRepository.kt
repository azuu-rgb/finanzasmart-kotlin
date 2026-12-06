package mx.finanzasmart.espacios.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.espacios.entities.AccesoEspacio
import mx.finanzasmart.espacios.entities.Categoria
import mx.finanzasmart.espacios.entities.Cuenta

/** Acceso de una persona a un espacio financiero (personal o familiar) y sus catálogos. */
class EspaciosRepository(private val bd: BaseDatos) {

    /**
     * Devuelve el espacio si la persona tiene acceso. En el espacio personal tiene todos los permisos;
     * en el familiar, los de su rol (rol_permiso).
     */
    fun acceso(db: Db, usuarioId: String, espacioId: String): AccesoEspacio? {
        val f = db.una(
            """SELECT e.id, e.tipo, e.moneda_codigo, m.rol_codigo,
                      COALESCE((SELECT array_agg(rp.permiso_codigo) FROM rol_permiso rp WHERE rp.rol_codigo = m.rol_codigo), '{}'::varchar[]) AS permisos
                 FROM espacio_financiero e
                 LEFT JOIN familia f ON f.id = e.familia_id AND f.eliminada_en IS NULL
                 LEFT JOIN miembro_familia m ON m.familia_id = f.id AND m.usuario_id = $1 AND m.estado = 'ACTIVO'
                WHERE e.id = $2
                  AND ((e.tipo = 'PERSONAL' AND e.usuario_id = $1)
                    OR (e.tipo = 'FAMILIAR' AND m.id IS NOT NULL))""",
            usuarioId, espacioId,
        ) ?: return null
        val permisos = (f["permisos"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        return AccesoEspacio(
            id = f.texto("id"),
            tipo = f.texto("tipo"),
            monedaCodigo = f.texto("moneda_codigo"),
            rol = f.textoONulo("rol_codigo"),
            permisos = permisos.toSet(),
        )
    }

    suspend fun acceso(usuarioId: String, espacioId: String): AccesoEspacio? = bd.conexion { acceso(it, usuarioId, espacioId) }

    suspend fun cuentas(espacioId: String): List<Cuenta> = bd.consultar(
        """SELECT c.id, c.nombre, c.tipo, c.moneda_codigo,
                  COALESCE(v.saldo_actual, c.saldo_inicial) AS saldo_actual, c.activa
             FROM cuenta_financiera c
             LEFT JOIN v_saldo_cuenta v ON v.cuenta_id = c.id
            WHERE c.espacio_id = $1 AND c.activa AND c.archivada_en IS NULL
            ORDER BY c.creada_en, c.nombre""",
        espacioId,
    ).map {
        Cuenta(it.texto("id"), it.texto("nombre"), it.texto("tipo"), it.texto("moneda_codigo"), it.numero("saldo_actual"), it.booleano("activa"))
    }

    suspend fun categorias(espacioId: String, tipo: String): List<Categoria> = bd.consultar(
        """SELECT id, nombre, tipo FROM categoria
            WHERE espacio_id = $1 AND tipo = $2 AND activa
            ORDER BY nombre""",
        espacioId, tipo,
    ).map { Categoria(it.texto("id"), it.texto("nombre"), it.texto("tipo")) }
}
