package mx.finanzasmart.reportes.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.services.EspaciosService
import mx.finanzasmart.reportes.entities.ArchivoCsv
import mx.finanzasmart.reportes.entities.ReporteCategorias
import mx.finanzasmart.reportes.entities.TotalCategoria
import mx.finanzasmart.reportes.repositories.ReportesRepository
import java.util.Locale
import kotlin.math.round

class ReportesService(private val repo: ReportesRepository, private val espacios: EspaciosService) {

    suspend fun categorias(usuarioId: String, espacioId: String?, desde: String?, hasta: String?, tipo: String?): ReporteCategorias {
        validar {
            regla(desde == null || Reglas.esFecha(desde), "desde debe tener formato YYYY-MM-DD")
            regla(hasta == null || Reglas.esFecha(hasta), "hasta debe tener formato YYYY-MM-DD")
            regla(tipo == null || tipo == "GASTO" || tipo == "INGRESO", "tipo debe ser GASTO o INGRESO")
        }
        val espacio = espacios.exigirAcceso(usuarioId, espacioId)
        if (desde != null && hasta != null && desde > hasta) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "RANGO_FECHAS_INVALIDO", "La fecha inicial no puede ser posterior a la fecha final")
        }
        val t = tipo ?: "GASTO"
        val filas = repo.porCategoria(espacio.id, t, desde, hasta, espacio.soloPropios, usuarioId)
        val total = filas.sumOf { it.third }
        return ReporteCategorias(
            desde, hasta, t, total,
            filas.map { (id, nombre, monto) ->
                TotalCategoria(id, nombre ?: "Sin categoría", monto, if (total > 0) round(monto / total * 10_000) / 100 else 0.0)
            },
        )
    }

    suspend fun exportar(usuarioId: String, espacioId: String?, desde: String?, hasta: String?, tipo: String?): ArchivoCsv {
        val r = categorias(usuarioId, espacioId, desde, hasta, tipo)
        fun csv(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
        fun dos(v: Double) = String.format(Locale.ROOT, "%.2f", v)
        val lineas = buildList {
            add("Categoría,Total,Porcentaje")
            r.categorias.forEach { add("${csv(it.categoriaNombre)},${dos(it.total)},${dos(it.porcentaje)}") }
            add("\"Total\",${dos(r.total)},100.00")
        }
        val nombre = "reporte-${r.tipo.lowercase()}-${r.desde ?: "inicio"}-${r.hasta ?: "hoy"}.csv"
        return ArchivoCsv(nombre, "﻿" + lineas.joinToString("\n"))
    }
}
