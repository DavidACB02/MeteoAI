package es.cordoba.alertas.datos

import androidx.room.*
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo

/**
 * DAO (Data Access Object) para acceso a alertas en la base de datos local.
 */
@Dao
interface DaoAlertas {
    
    /**
     * Inserta o actualiza una lista de alertas.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarAlertas(alertas: List<Alerta>)
    
    /**
     * Inserta o actualiza una alerta individual.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarAlerta(alerta: Alerta)
    
    /**
     * Obtiene todas las alertas activas de la caché.
     */
    @Query("SELECT * FROM alertas WHERE activa = 1 ORDER BY fechaEmision DESC")
    suspend fun obtenerAlertasActivas(): List<Alerta>
    
    /**
     * Obtiene una alerta por su ID.
     */
    @Query("SELECT * FROM alertas WHERE idAlerta = :idAlerta")
    suspend fun obtenerAlertaPorId(idAlerta: Long): Alerta?
    
    /**
     * Obtiene alertas por municipio.
     */
    @Query("SELECT * FROM alertas WHERE municipio = :municipio AND activa = 1")
    suspend fun obtenerAlertasPorMunicipio(municipio: String): List<Alerta>
    
    /**
     * Elimina todas las alertas de la caché.
     */
    @Query("DELETE FROM alertas")
    suspend fun limpiarAlertas()
    
    /**
     * Elimina alertas expiradas (más de 24 horas).
     */
    @Query("DELETE FROM alertas WHERE horasRestantes <= 0")
    suspend fun eliminarAlertasExpiradas()
    
    /**
     * Inserta zonas de riesgo.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarZonas(zonas: List<ZonaRiesgo>)
    
    /**
     * Obtiene todas las zonas de riesgo activas.
     */
    @Query("SELECT * FROM zonas_riesgo WHERE activa = 1")
    suspend fun obtenerZonasRiesgo(): List<ZonaRiesgo>
    
    /**
     * Obtiene una zona por su ID.
     */
    @Query("SELECT * FROM zonas_riesgo WHERE idZona = :idZona")
    suspend fun obtenerZonaPorId(idZona: Int): ZonaRiesgo?
    
    /**
     * Obtiene zonas por municipio.
     */
    @Query("SELECT * FROM zonas_riesgo WHERE municipio = :municipio AND activa = 1")
    suspend fun obtenerZonasPorMunicipio(municipio: String): List<ZonaRiesgo>
}


// ============================================================================

package es.cordoba.alertas.datos

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo

/**
 * Base de datos local Room para caché offline.
 */
@Database(
    entities = [Alerta::class, ZonaRiesgo::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(ConvertidoresTipos::class)
abstract class BaseDatosLocal : RoomDatabase() {
    
    abstract fun daoAlertas(): DaoAlertas
    
    companion object {
        private const val NOMBRE_BD = "alertas_cordoba.db"
        
        @Volatile
        private var INSTANCIA: BaseDatosLocal? = null
        
        /**
         * Obtiene la instancia única de la base de datos (Singleton).
         */
        fun obtenerBaseDatos(contexto: Context): BaseDatosLocal {
            return INSTANCIA ?: synchronized(this) {
                val instancia = Room.databaseBuilder(
                    contexto.applicationContext,
                    BaseDatosLocal::class.java,
                    NOMBRE_BD
                )
                    .fallbackToDestructiveMigration()
                    .build()
                
                INSTANCIA = instancia
                instancia
            }
        }
    }
}


// ============================================================================

package es.cordoba.alertas.datos

import androidx.room.TypeConverter
import es.cordoba.alertas.modelo.enumeracion.*

/**
 * Convertidores de tipos para Room Database.
 */
class ConvertidoresTipos {
    
    @TypeConverter
    fun desdeNivelRiesgo(nivel: NivelRiesgo): String {
        return nivel.name
    }
    
    @TypeConverter
    fun aNivelRiesgo(valor: String): NivelRiesgo {
        return NivelRiesgo.valueOf(valor)
    }
    
    @TypeConverter
    fun desdeTipoAlerta(tipo: TipoAlerta): String {
        return tipo.name
    }
    
    @TypeConverter
    fun aTipoAlerta(valor: String): TipoAlerta {
        return TipoAlerta.valueOf(valor)
    }
    
    @TypeConverter
    fun desdeNivelRiesgoBase(nivel: NivelRiesgoBase): String {
        return nivel.name
    }
    
    @TypeConverter
    fun aNivelRiesgoBase(valor: String): NivelRiesgoBase {
        return NivelRiesgoBase.valueOf(valor)
    }
    
    @TypeConverter
    fun desdeTipoZona(tipo: TipoZona): String {
        return tipo.name
    }
    
    @TypeConverter
    fun aTipoZona(valor: String): TipoZona {
        return TipoZona.valueOf(valor)
    }
}


// ============================================================================

package es.cordoba.alertas.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import es.cordoba.alertas.datos.BaseDatosLocal
import es.cordoba.alertas.datos.DaoAlertas
import javax.inject.Singleton

/**
 * Módulo de Hilt para proveer la base de datos local.
 */
@Module
@InstallIn(SingletonComponent::class)
object ModuloBaseDatos {
    
    @Provides
    @Singleton
    fun proveerBaseDatos(
        @ApplicationContext contexto: Context
    ): BaseDatosLocal {
        return Room.databaseBuilder(
            contexto,
            BaseDatosLocal::class.java,
            "alertas_cordoba.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }
    
    @Provides
    fun proveerDaoAlertas(baseDatos: BaseDatosLocal): DaoAlertas {
        return baseDatos.daoAlertas()
    }
}
