package es.cordoba.alertas.ui

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import es.cordoba.alertas.R
import es.cordoba.alertas.data.model.Favorito
import es.cordoba.alertas.data.repository.FavoritoRepositorio
import es.cordoba.alertas.ui.adapter.FavoritoAdapter
import es.cordoba.alertas.util.PreferenciasManager
import kotlinx.coroutines.launch

class FavoritosActivity : AppCompatActivity() {

    private lateinit var rvFavoritos: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvVacio: TextView
    private lateinit var btnAgregar: Button
    private lateinit var spinnerMunicipios: Spinner

    private val repositorio = FavoritoRepositorio()
    private val favoritos = mutableListOf<Favorito>()
    private lateinit var adapter: FavoritoAdapter
    private lateinit var prefs: PreferenciasManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_favoritos)

        prefs = PreferenciasManager(this)

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar_favoritos)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "⭐ Municipios Favoritos"
            setDisplayHomeAsUpEnabled(true)
        }

        // Vistas
        rvFavoritos       = findViewById(R.id.rv_favoritos)
        progressBar       = findViewById(R.id.progress_favoritos)
        tvVacio           = findViewById(R.id.tv_vacio)
        btnAgregar        = findViewById(R.id.btn_agregar_favorito)
        spinnerMunicipios = findViewById(R.id.spinner_municipios)

        // Adapter de favoritos
        adapter = FavoritoAdapter(
            favoritos,
            onEliminar = { favorito -> confirmarEliminar(favorito) },
            onNotificaciones = { favorito, activas -> cambiarNotificaciones(favorito, activas) }
        )
        rvFavoritos.layoutManager = LinearLayoutManager(this)
        rvFavoritos.adapter = adapter

        btnAgregar.setOnClickListener { agregarFavorito() }

        cargarDatos()
    }

    private fun cargarDatos() {
        val token = prefs.getToken()
        if (token == null) {
            Toast.makeText(this, "Inicia sesión para ver tus favoritos", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            // 1. Cargar municipios disponibles para el spinner
            repositorio.obtenerMunicipiosDisponibles().fold(
                onSuccess = { lista ->
                    val spinnerAdapter = ArrayAdapter(
                        this@FavoritosActivity,
                        android.R.layout.simple_spinner_item,
                        lista
                    )
                    spinnerAdapter.setDropDownViewResource(
                        android.R.layout.simple_spinner_dropdown_item
                    )
                    spinnerMunicipios.adapter = spinnerAdapter
                },
                onFailure = {
                    // No es crítico, el spinner quedará vacío
                }
            )

            // 2. Cargar favoritos del usuario
            repositorio.obtenerFavoritos(token).fold(
                onSuccess = { lista ->
                    favoritos.clear()
                    favoritos.addAll(lista)
                    adapter.notifyDataSetChanged()
                    actualizarVistaVacia()
                },
                onFailure = {
                    Toast.makeText(
                        this@FavoritosActivity,
                        "Error al cargar favoritos: ${it.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )

            progressBar.visibility = View.GONE
        }
    }

    private fun agregarFavorito() {
        val token = prefs.getToken() ?: return
        val municipio = spinnerMunicipios.selectedItem?.toString()
        if (municipio.isNullOrBlank()) {
            Toast.makeText(this, "Selecciona un municipio", Toast.LENGTH_SHORT).show()
            return
        }

        // Verificar si ya existe
        if (favoritos.any { it.nombreMunicipio.equals(municipio, ignoreCase = true) }) {
            Toast.makeText(this, "$municipio ya está en tus favoritos", Toast.LENGTH_SHORT).show()
            return
        }

        progressBar.visibility = View.VISIBLE
        btnAgregar.isEnabled = false

        lifecycleScope.launch {
            repositorio.agregarFavorito(token, municipio).fold(
                onSuccess = { favorito ->
                    favoritos.add(favorito)
                    adapter.notifyItemInserted(favoritos.size - 1)
                    actualizarVistaVacia()
                    Toast.makeText(
                        this@FavoritosActivity,
                        "✅ $municipio añadido a favoritos",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onFailure = {
                    Toast.makeText(
                        this@FavoritosActivity,
                        "Error: ${it.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
            progressBar.visibility = View.GONE
            btnAgregar.isEnabled = true
        }
    }

    private fun confirmarEliminar(favorito: Favorito) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar favorito")
            .setMessage("¿Eliminar ${favorito.nombreMunicipio} de tus favoritos?")
            .setPositiveButton("Eliminar") { _, _ -> eliminarFavorito(favorito) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun eliminarFavorito(favorito: Favorito) {
        val token = prefs.getToken() ?: return
        lifecycleScope.launch {
            repositorio.eliminarFavorito(token, favorito.id).fold(
                onSuccess = {
                    val index = favoritos.indexOf(favorito)
                    if (index >= 0) {
                        favoritos.removeAt(index)
                        adapter.notifyItemRemoved(index)
                        actualizarVistaVacia()
                    }
                    Toast.makeText(
                        this@FavoritosActivity,
                        "${favorito.nombreMunicipio} eliminado",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onFailure = {
                    Toast.makeText(
                        this@FavoritosActivity,
                        "Error al eliminar: ${it.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    private fun cambiarNotificaciones(favorito: Favorito, activas: Boolean) {
        val token = prefs.getToken() ?: return
        lifecycleScope.launch {
            repositorio.actualizarNotificaciones(token, favorito.id, activas).fold(
                onSuccess = { /* actualizado correctamente */ },
                onFailure = {
                    Toast.makeText(
                        this@FavoritosActivity,
                        "Error al actualizar notificaciones",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    private fun actualizarVistaVacia() {
        if (favoritos.isEmpty()) {
            tvVacio.visibility = View.VISIBLE
            rvFavoritos.visibility = View.GONE
        } else {
            tvVacio.visibility = View.GONE
            rvFavoritos.visibility = View.VISIBLE
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
