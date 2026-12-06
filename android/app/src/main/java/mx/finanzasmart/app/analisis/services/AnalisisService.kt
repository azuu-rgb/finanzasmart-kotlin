package mx.finanzasmart.app.analisis.services

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import mx.finanzasmart.app.analisis.entities.ArchivoCsv
import mx.finanzasmart.app.analisis.entities.ExportarPeticion
import mx.finanzasmart.app.analisis.entities.PanelAnalisis
import mx.finanzasmart.app.analisis.entities.Recomendacion
import mx.finanzasmart.app.analisis.repositories.AnalisisRepository
import java.time.LocalDate

/** Reportes del mes, proyección de gasto y recomendaciones. */
class AnalisisService(private val repositorio: AnalisisRepository) {

    private fun inicioDeMes(): String = LocalDate.now().withDayOfMonth(1).toString()
    private fun hoy(): String = LocalDate.now().toString()

    /** Carga en paralelo el reporte por categoría del mes, la proyección y las recomendaciones. */
    suspend fun panelDelMes(espacioId: String, tipo: String): PanelAnalisis = coroutineScope {
        val categorias = async { repositorio.categorias(espacioId, tipo, inicioDeMes(), hoy()) }
        val proyeccion = async { repositorio.proyeccion(espacioId) }
        val recomendaciones = async { repositorio.recomendaciones(espacioId) }
        val r = recomendaciones.await()
        PanelAnalisis(categorias.await(), proyeccion.await(), r.recomendaciones, r.mensaje)
    }

    suspend fun descartar(panel: PanelAnalisis, r: Recomendacion): PanelAnalisis {
        repositorio.descartar(r.id)
        return panel.copy(recomendaciones = panel.recomendaciones - r)
    }

    suspend fun exportarMes(espacioId: String, tipo: String): ArchivoCsv =
        repositorio.exportar(ExportarPeticion(espacioId, inicioDeMes(), hoy(), tipo))
}
