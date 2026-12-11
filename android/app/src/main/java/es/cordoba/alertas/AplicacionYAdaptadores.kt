package es.cordoba.alertas

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.*
import dagger.hilt.android.HiltAndroidApp
import es.cordoba.alertas.modelo.Constantes
import es.cordoba.alertas.worker.TrabajadorActualizacion
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * Clase Application principal de la aplicación.
 * 
 * Se ejecuta cuando la aplicación inicia y configura componentes globales
 * como Timber, canales de notificación y WorkManager.
 */
@HiltAndroidApp
class AplicacionAlertas : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // Inicializar Timber para logging
        if (BuildConfig.DEBUG_MODE) {
            Timber.plant(Timber.DebugTree())
        }
        
        Timber.d("Aplicación iniciada")
        
        // Crear canales de notificación
        crearCanalesNotificacion()
        
        // Programar trabajo periódico de actualización
        programarActualizacionPeriodica()
    }
    
    /**
     * Crea los canales de notificación para Android O+.
     */
    private fun crearCanalesNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            
            // Canal para alertas generales
            val canalGeneral = NotificationChannel(
                Constantes.CANAL_NOTIFICACIONES_GENERAL,
                "Alertas Generales",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alertas de nivel amarillo y naranja"
                enableVibration(true)
                setShowBadge(true)
            }
            
            // Canal para alertas críticas
            val canalCritico = NotificationChannel(
                Constantes.CANAL_NOTIFICACIONES_CRITICAS,
                "Alertas Críticas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas de nivel rojo - Riesgo extremo"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
                enableLights(true)
                lightColor = android.graphics.Color.RED
                setShowBadge(true)
            }
            
            notificationManager.createNotificationChannel(canalGeneral)
            notificationManager.createNotificationChannel(canalCritico)
            
            Timber.d("Canales de notificación creados")
        }
    }
    
    /**
     * Programa un trabajo periódico para actualizar alertas en segundo plano.
     */
    private fun programarActualizacionPeriodica() {
        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        
        val trabajoPeriodicо = PeriodicWorkRequestBuilder<TrabajadorActualizacion>(
            Constantes.INTERVALO_ACTUALIZACION_MINUTOS,
            TimeUnit.MINUTES
        )
            .setConstraints(restricciones)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()
        
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "actualizacion_alertas",
            ExistingPeriodicWorkPolicy.KEEP,
            trabajoPeriodicо
        )
        
        Timber.d("Trabajo periódico de actualización programado")
    }
}


// ============================================================================

package es.cordoba.alertas.adaptador

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import es.cordoba.alertas.databinding.ItemAlertaBinding
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo

/**
 * Adaptador de RecyclerView para mostrar lista de alertas.
 */
class AdaptadorAlertas(
    private val alClickAlerta: (Alerta) -> Unit
) : ListAdapter<Alerta, AdaptadorAlertas.ViewHolderAlerta>(DiferenciaAlertas) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolderAlerta {
        val binding = ItemAlertaBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolderAlerta(binding)
    }
    
    override fun onBindViewHolder(holder: ViewHolderAlerta, position: Int) {
        holder.vincular(getItem(position))
    }
    
    inner class ViewHolderAlerta(
        private val binding: ItemAlertaBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun vincular(alerta: Alerta) {
            binding.apply {
                // Título y municipio
                textViewTitulo.text = alerta.titulo
                textViewMunicipio.text = alerta.municipio
                
                // Nivel de riesgo
                textViewNivel.text = alerta.nivelRiesgo.obtenerNombre()
                textViewNivel.setBackgroundColor(
                    android.graphics.Color.parseColor(alerta.codigoColor)
                )
                
                // Tipo de alerta
                textViewTipo.text = alerta.tipoAlerta.obtenerNombre()
                
                // Mensaje (resumen)
                textViewMensaje.text = when {
                    alerta.mensaje.length > 100 -> alerta.mensaje.take(100) + "..."
                    else -> alerta.mensaje
                }
                
                // Horas restantes
                textViewHorasRestantes.text = when {
                    alerta.horasRestantes <= 0 -> "Expirada"
                    alerta.horasRestantes == 1L -> "1 hora restante"
                    alerta.horasRestantes < 24 -> "${alerta.horasRestantes} horas restantes"
                    else -> "${alerta.horasRestantes / 24} días restantes"
                }
                
                // Indicador de criticidad
                indicadorCritico.visibility = if (alerta.esCritica()) {
                    android.view.View.VISIBLE
                } else {
                    android.view.View.GONE
                }
                
                // Click listener
                root.setOnClickListener {
                    alClickAlerta(alerta)
                }
            }
        }
    }
    
    /**
     * DiffUtil para calcular diferencias entre listas de alertas.
     */
    object DiferenciaAlertas : DiffUtil.ItemCallback<Alerta>() {
        override fun areItemsTheSame(oldItem: Alerta, newItem: Alerta): Boolean {
            return oldItem.idAlerta == newItem.idAlerta
        }
        
        override fun areContentsTheSame(oldItem: Alerta, newItem: Alerta): Boolean {
            return oldItem == newItem
        }
    }
    
    /**
     * Actualiza la lista de alertas.
     */
    fun actualizarAlertas(alertas: List<Alerta>) {
        submitList(alertas)
    }
}


// ============================================================================

package es.cordoba.alertas.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import es.cordoba.alertas.repositorio.RepositorioAlertas
import es.cordoba.alertas.repositorio.PreferenciasUsuario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Worker de WorkManager para actualizar alertas en segundo plano.
 */
@HiltWorker
class TrabajadorActualizacion @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repositorioAlertas: RepositorioAlertas,
    private val preferencias: PreferenciasUsuario
) : CoroutineWorker(appContext, workerParams) {
    
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            Timber.d("Iniciando actualización en segundo plano")
            
            // Obtener ubicación guardada
            val ubicacion = preferencias.obtenerUbicacion()
            
            if (ubicacion != null) {
                // Actualizar alertas cercanas
                val alertas = repositorioAlertas.obtenerAlertasCercanas(
                    ubicacion.first ?: 0.0,
                    ubicacion.second ?: 0.0,
                    10
                )
                
                Timber.d("${alertas.size} alertas actualizadas en segundo plano")
            } else {
                // Actualizar todas las alertas activas
                val alertas = repositorioAlertas.obtenerAlertasActivas()
                Timber.d("${alertas.size} alertas activas actualizadas")
            }
            
            // Actualizar zonas de riesgo
            repositorioAlertas.obtenerZonasRiesgo()
            
            Result.success()
            
        } catch (e: Exception) {
            Timber.e(e, "Error en actualización en segundo plano")
            
            // Reintentar si hay error
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
