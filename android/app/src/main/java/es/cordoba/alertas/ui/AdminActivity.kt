package es.cordoba.alertas.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import es.cordoba.alertas.R
import es.cordoba.alertas.data.api.RetrofitClient
import es.cordoba.alertas.databinding.ActivityAdminBinding
import es.cordoba.alertas.util.PreferenciasManager
import es.cordoba.alertas.util.toast
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private lateinit var preferencias: PreferenciasManager
    private val adminApi = RetrofitClient.adminApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        preferencias = PreferenciasManager(this)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Panel de Administración"
        binding.toolbar.setNavigationOnClickListener { finish() }

        configurarBotones()
        cargarEstado()
    }

    // Devuelve el token con el prefijo Bearer listo para enviar
    private fun obtenerToken(): String {
        val token = preferencias.getToken() ?: ""
        return if (token.startsWith("Bearer ")) token else "Bearer $token"
    }

    private fun configurarBotones() {
        binding.btnRefrescar.setOnClickListener { cargarEstado() }
        binding.btnForzarCiclo.setOnClickListener { forzarCiclo() }
        binding.btnSimularAlertas.setOnClickListener { confirmarSimulacion() }
        binding.btnLimpiarAlertas.setOnClickListener { confirmarLimpiarAlertas() }
        binding.btnVerLogs.setOnClickListener { verLogs() }
    }

    private fun cargarEstado() {
        mostrarCargando(true)

        lifecycleScope.launch {
            try {
                val estado = adminApi.obtenerEstado()

                if (estado.ok) {
                    val detalle = estado.estado
                    val resultado = detalle?.ultimo_resultado

                    binding.txtVersion.text       = "Versión: ${estado.version ?: "N/A"}"
                    binding.txtIntervalo.text     = "Intervalo: ${estado.intervalo_minutos ?: 0} min"
                    binding.txtTotalMunicipios.text = "Municipios: ${estado.total_municipios ?: 75}"
                    binding.txtCiclosTotales.text  = "Ciclos: ${detalle?.ciclos_totales ?: 0}"
                    binding.txtAlertasCreadas.text = "Alertas creadas: ${detalle?.alertas_creadas_total ?: 0}"
                    binding.txtMunicipiosOk.text   = "Último ciclo: ${detalle?.municipios_ok ?: 0} OK, ${detalle?.municipios_error ?: 0} errores"

                    val ultimoCiclo = detalle?.ultimo_ciclo
                    if (ultimoCiclo != null) {
                        try {
                            val formatoEntrada = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                            val formatoSalida  = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
                            val fecha = formatoEntrada.parse(ultimoCiclo.split(".")[0])
                            binding.txtUltimoCiclo.text = "Último: ${formatoSalida.format(fecha!!)}"
                        } catch (e: Exception) {
                            binding.txtUltimoCiclo.text = "Último: $ultimoCiclo"
                        }
                    }

                    val activas = resultado?.alertas
                    binding.txtAlertasRojo.text     = "${activas?.rojo ?: 0}"
                    binding.txtAlertasNaranja.text  = "${activas?.naranja ?: 0}"
                    binding.txtAlertasAmarillo.text = "${activas?.amarillo ?: 0}"

                    val conAlerta = resultado?.municipios_con_alerta
                    binding.txtMunicipiosAlerta.text = if (!conAlerta.isNullOrEmpty())
                        conAlerta.joinToString(", ")
                    else
                        "Sin alertas activas"
                    binding.txtMunicipiosAlerta.visibility = View.VISIBLE

                    binding.cardEstado.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                toast("Error al cargar estado: ${e.message}")
            } finally {
                mostrarCargando(false)
            }
        }
    }

    private fun forzarCiclo() {
        mostrarCargando(true)
        binding.btnForzarCiclo.isEnabled = false

        lifecycleScope.launch {
            try {
                toast("Ejecutando ciclo… (puede tardar ~10 min)")
                val respuesta = adminApi.forzarCiclo()
                if (respuesta.ok) {
                    toast("✅ Ciclo completado")
                    cargarEstado()
                } else {
                    toast("Error: ${respuesta.error ?: respuesta.mensaje}")
                }
            } catch (e: Exception) {
                toast("Error: ${e.message}")
            } finally {
                mostrarCargando(false)
                binding.btnForzarCiclo.isEnabled = true
            }
        }
    }

    private fun confirmarSimulacion() {
        AlertDialog.Builder(this)
            .setTitle("🧪 Simular Alertas")
            .setMessage(
                "Esto creará alertas de prueba en varios municipios.\n\n¿Continuar?"
            )
            .setPositiveButton("Simular") { _, _ -> simularAlertas() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun simularAlertas() {
        mostrarCargando(true)

        lifecycleScope.launch {
            try {
                val respuesta = adminApi.simularAlertas(obtenerToken())

                if (respuesta.ok) {
                    val alertas = respuesta.alertas?.joinToString("\n") {
                        val emoji = when (it.nivel?.lowercase()) {
                            "rojo"     -> "🔴"
                            "naranja"  -> "🟠"
                            "amarillo" -> "🟡"
                            else       -> "🟢"
                        }
                        "$emoji ${it.municipio}"
                    } ?: "Sin alertas generadas"

                    AlertDialog.Builder(this@AdminActivity)
                        .setTitle("✅ Simulación completada")
                        .setMessage("Alertas creadas:\n\n$alertas\n\nAbre la pantalla principal para verlas.")
                        .setPositiveButton("OK", null)
                        .show()

                    cargarEstado()
                } else {
                    toast("Error: ${respuesta.error ?: respuesta.mensaje}")
                }
            } catch (e: Exception) {
                toast("Error: ${e.message}")
            } finally {
                mostrarCargando(false)
            }
        }
    }

    private fun confirmarLimpiarAlertas() {
        AlertDialog.Builder(this)
            .setTitle("🗑️ Limpiar alertas")
            .setMessage("¿Desactivar todas las alertas activas?")
            .setPositiveButton("Sí") { _, _ -> limpiarAlertas() }
            .setNegativeButton("No", null)
            .show()
    }

    private fun limpiarAlertas() {
        mostrarCargando(true)

        lifecycleScope.launch {
            try {
                val respuesta = adminApi.limpiarAlertas(obtenerToken())

                if (respuesta.ok) {
                    toast("✅ ${respuesta.desactivadas ?: 0} alertas desactivadas")
                    cargarEstado()
                } else {
                    toast("Error: ${respuesta.error ?: respuesta.mensaje}")
                }
            } catch (e: Exception) {
                toast("Error: ${e.message}")
            } finally {
                mostrarCargando(false)
            }
        }
    }

    private fun verLogs() {
        mostrarCargando(true)

        lifecycleScope.launch {
            try {
                val respuesta = adminApi.obtenerLogs()

                if (respuesta.ok && respuesta.logs != null) {
                    val logs = respuesta.logs.takeLast(40).joinToString("\n")
                    AlertDialog.Builder(this@AdminActivity)
                        .setTitle("📋 Últimos logs")
                        .setMessage(logs)
                        .setPositiveButton("Cerrar", null)
                        .show()
                } else {
                    toast("Error obteniendo logs")
                }
            } catch (e: Exception) {
                toast("Error: ${e.message}")
            } finally {
                mostrarCargando(false)
            }
        }
    }

    private fun mostrarCargando(mostrar: Boolean) {
        binding.progressBar.visibility = if (mostrar) View.VISIBLE else View.GONE
    }
}
