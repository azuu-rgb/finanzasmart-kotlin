package mx.finanzasmart.app.compartido.cache

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/** Última respuesta del API para una consulta, guardada como JSON para mostrarla sin conexión. */
@Entity(tableName = "respuestas_cache")
data class RespuestaCache(
    @PrimaryKey val clave: String,
    val json: String,
    val guardadoEn: Long,
)

@Dao
interface RespuestaCacheDao {
    @Query("SELECT * FROM respuestas_cache WHERE clave = :clave")
    suspend fun buscar(clave: String): RespuestaCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(respuesta: RespuestaCache)

    @Query("DELETE FROM respuestas_cache")
    suspend fun borrarTodo()
}

/** Base de datos local (Room). Solo funciona como caché: la fuente de verdad sigue siendo el API. */
@Database(entities = [RespuestaCache::class], version = 1, exportSchema = false)
abstract class BaseDatosLocal : RoomDatabase() {
    abstract fun respuestas(): RespuestaCacheDao

    companion object {
        fun crear(context: Context): BaseDatosLocal =
            Room.databaseBuilder(context.applicationContext, BaseDatosLocal::class.java, "finanzasmart-cache.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
