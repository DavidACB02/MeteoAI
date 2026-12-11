package es.cordoba.alertas.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import es.cordoba.alertas.R
import es.cordoba.alertas.data.model.Alerta
import es.cordoba.alertas.data.repository.AlertasRepository
import es.cordoba.alertas.databinding.ActivityMainBinding
import es.cordoba.alertas.ui.adapter.AlertaAdapter
import es.cordoba.alertas.util.*
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var preferencias: PreferenciasManager
    private lateinit var repository: AlertasRepository
    private lateinit var adapter: AlertaAdapter
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val permisoUbicacion = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        if (permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            obtenerUbicacionYCargarAlertas()
        } else {
            cargarTodasLasAlertas()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        preferencias = PreferenciasManager(this)
        repository = AlertasRepository()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        configurarToolbar()
        configurarRecyclerView()
        configurarSwipeRefresh()
        configurarFab()

        if (preferencias.esAdmin()) {
            cargarTodasLasAlertas()
        } else {
            verificarPermisos()
        }
    }

    private fun configurarToolbar() {
        setSupportActionBar(binding.toolbar)
        val titulo = if (preferencias.esAdmin()) "Alertas Córdoba (Admin)" else "Alertas Córdoba"
        supportActionBar?.title = titulo
    }

    private fun configurarRecyclerView() {
        adapter = AlertaAdapter { alerta ->
            val intent = Intent(this, DetalleAlertaActivity::class.java)
            intent.putExtra(Constantes.EXTRA_ALERTA, alerta)
            startActivity(intent)
        }

        binding.recyclerAlertas.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
    }

    private fun configurarSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeColors(
            ContextCompat.getColor(this, R.color.rojo_alerta),
            ContextCompat.getColor(this, R.color.naranja_alerta),
            ContextCompat.getColor(this, R.color.amarillo_alerta)
        )

        binding.swipeRefresh.setOnRefreshListener {
            if (preferencias.esAdmin()) {
                cargarTodasLasAlertas()
            } else {
                verificarPermisos()
            }
        }
    }

    private fun configurarFab() {
        binding.fabMapa.setOnClickListener {
            startActivity(Intent(this, MapaActivity::class.java))
        }
    }

    private fun verificarPermisos() {
        when {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                obtenerUbicacionYCargarAlertas()
            }
            else -> {
                permisoUbicacion.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    private fun obtenerUbicacionYCargarAlertas() {
        if (preferencias.esAdmin()) {
            cargarTodasLasAlertas()
            return
        }

        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    preferencias.guardarUbicacion(location.latitude, location.longitude)
                    cargarAlertasCercanas(location.latitude, location.longitude)
                } else {
                    cargarAlertasCercanas(
                        preferencias.getLatitud(),
                        preferencias.getLongitud()
                    )
                }
            }.addOnFailureListener {
                cargarTodasLasAlertas()
            }
        } catch (e: SecurityException) {
            cargarTodasLasAlertas()
        }
    }

    private fun cargarAlertasCercanas(latitud: Double, longitud: Double) {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            val resultado = repository.obtenerAlertasCercanas(
                latitud, longitud, Constantes.RADIO_ALERTAS_DEFAULT
            )
            binding.swipeRefresh.isRefreshing = false
            resultado.onSuccess { alertas ->
                mostrarAlertas(alertas)
                actualizarResumen()
            }.onFailure { error ->
                toast("Error: ${error.message}")
                binding.textoVacio.visible()
                binding.recyclerAlertas.gone()
            }
        }
    }

    private fun cargarTodasLasAlertas() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            val resultado = repository.obtenerAlertasActivas()
            binding.swipeRefresh.isRefreshing = false
            resultado.onSuccess { alertas ->
                mostrarAlertas(alertas)
                actualizarResumen()
            }.onFailure { error ->
                toast("Error: ${error.message}")
                binding.textoVacio.visible()
                binding.recyclerAlertas.gone()
            }
        }
    }

    private fun mostrarAlertas(alertas: List<Alerta>) {
        if (alertas.isEmpty()) {
            binding.textoVacio.visible()
            binding.recyclerAlertas.gone()
        } else {
            binding.textoVacio.gone()
            binding.recyclerAlertas.visible()
            adapter.submitList(alertas)
        }
    }

    private fun actualizarResumen() {
        lifecycleScope.launch {
            repository.obtenerResumen().onSuccess { resumen ->
                binding.cardResumen.visible()
                binding.textoResumen.text = buildString {
                    append("Total: ${resumen.total}")
                    if (resumen.rojo > 0)     append(" | 🔴 ${resumen.rojo}")
                    if (resumen.naranja > 0)  append(" | 🟠 ${resumen.naranja}")
                    if (resumen.amarillo > 0) append(" | 🟡 ${resumen.amarillo}")
                    if (resumen.verde > 0)    append(" | 🟢 ${resumen.verde}")
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {

            R.id.action_mapa -> {
                startActivity(Intent(this, MapaActivity::class.java))
                true
            }

            R.id.action_configuracion -> {
                startActivity(Intent(this, ConfiguracionActivity::class.java))
                true
            }

            R.id.action_actualizar -> {
                if (preferencias.esAdmin()) {
                    cargarTodasLasAlertas()
                } else {
                    verificarPermisos()
                }
                true
            }

            // ══ NUEVOS ══
            R.id.action_chat -> {
                startActivity(Intent(this, ChatActivity::class.java))
                true
            }

            R.id.action_favoritos -> {
                startActivity(Intent(this, FavoritosActivity::class.java))
                true
            }
            // ════════════

            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onResume() {
        super.onResume()
        if (preferencias.esAdmin()) {
            cargarTodasLasAlertas()
        } else {
            verificarPermisos()
        }
    }
}
