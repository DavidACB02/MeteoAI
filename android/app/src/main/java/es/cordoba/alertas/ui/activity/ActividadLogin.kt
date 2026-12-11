package es.cordoba.alertas.ui.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import es.cordoba.alertas.R
import es.cordoba.alertas.databinding.ActivityLoginBinding
import es.cordoba.alertas.viewmodel.ViewModelAutenticacion
import timber.log.Timber

/**
 * Activity de inicio de sesión.
 * 
 * Permite a los usuarios autenticarse en el sistema con su email y contraseña.
 */
@AndroidEntryPoint
class ActividadLogin : AppCompatActivity() {
    
    private lateinit var binding: ActivityLoginBinding
    private val viewModel: ViewModelAutenticacion by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        configurarUI()
        configurarObservadores()
        verificarSesionExistente()
    }
    
    /**
     * Configura la interfaz de usuario.
     */
    private fun configurarUI() {
        // Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.iniciar_sesion)
        }
        
        // Botón de login
        binding.botonLogin.setOnClickListener {
            iniciarSesion()
        }
        
        // Enlace a registro
        binding.textViewRegistro.setOnClickListener {
            navegarARegistro()
        }
        
        // Enlace a recuperar contraseña
        binding.textViewRecuperarContrasena.setOnClickListener {
            recuperarContrasena()
        }
        
        // Listener para Enter en el campo de contraseña
        binding.editTextContrasena.setOnEditorActionListener { _, _, _ ->
            iniciarSesion()
            true
        }
    }
    
    /**
     * Configura los observadores del ViewModel.
     */
    private fun configurarObservadores() {
        // Observar estado de carga
        viewModel.cargando.observe(this) { cargando ->
            mostrarCargando(cargando)
        }
        
        // Observar resultado de login
        viewModel.loginExitoso.observe(this) { exitoso ->
            if (exitoso) {
                navegarAPrincipal()
            }
        }
        
        // Observar errores
        viewModel.error.observe(this) { mensaje ->
            mensaje?.let {
                mostrarError(it)
                viewModel.limpiarError()
            }
        }
    }
    
    /**
     * Verifica si ya existe una sesión activa.
     */
    private fun verificarSesionExistente() {
        viewModel.verificarSesionExistente()
    }
    
    /**
     * Inicia el proceso de autenticación.
     */
    private fun iniciarSesion() {
        // Limpiar errores previos
        binding.inputLayoutEmail.error = null
        binding.inputLayoutContrasena.error = null
        
        val email = binding.editTextEmail.text.toString().trim()
        val contrasena = binding.editTextContrasena.text.toString()
        
        // Validar campos
        if (!validarCampos(email, contrasena)) {
            return
        }
        
        // Ocultar teclado
        ocultarTeclado()
        
        // Llamar al ViewModel
        viewModel.login(email, contrasena)
    }
    
    /**
     * Valida los campos del formulario.
     */
    private fun validarCampos(email: String, contrasena: String): Boolean {
        var valido = true
        
        // Validar email
        if (email.isEmpty()) {
            binding.inputLayoutEmail.error = getString(R.string.error_email_vacio)
            valido = false
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.inputLayoutEmail.error = getString(R.string.error_email_invalido)
            valido = false
        }
        
        // Validar contraseña
        if (contrasena.isEmpty()) {
            binding.inputLayoutContrasena.error = getString(R.string.error_contrasena_vacia)
            valido = false
        } else if (contrasena.length < 8) {
            binding.inputLayoutContrasena.error = getString(R.string.error_contrasena_corta)
            valido = false
        }
        
        return valido
    }
    
    /**
     * Navega a la pantalla de registro.
     */
    private fun navegarARegistro() {
        val intent = Intent(this, ActividadRegistro::class.java)
        startActivity(intent)
    }
    
    /**
     * Navega a la pantalla principal.
     */
    private fun navegarAPrincipal() {
        Timber.d("Login exitoso, navegando a pantalla principal")
        
        val intent = Intent(this, ActividadPrincipal::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    /**
     * Muestra el diálogo de recuperar contraseña.
     */
    private fun recuperarContrasena() {
        val email = binding.editTextEmail.text.toString().trim()
        
        if (email.isEmpty()) {
            binding.inputLayoutEmail.error = getString(R.string.error_email_vacio_recuperar)
            return
        }
        
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.recuperar_contrasena)
            .setMessage(getString(R.string.mensaje_recuperar_contrasena, email))
            .setPositiveButton(R.string.enviar) { _, _ ->
                viewModel.solicitarRecuperacionContrasena(email)
                mostrarMensaje(getString(R.string.email_recuperacion_enviado))
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
    
    /**
     * Muestra u oculta el indicador de carga.
     */
    private fun mostrarCargando(cargando: Boolean) {
        binding.progressBar.visibility = if (cargando) View.VISIBLE else View.GONE
        binding.botonLogin.isEnabled = !cargando
        binding.editTextEmail.isEnabled = !cargando
        binding.editTextContrasena.isEnabled = !cargando
    }
    
    /**
     * Muestra un mensaje de error.
     */
    private fun mostrarError(mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG)
            .setAction(R.string.cerrar) { }
            .show()
    }
    
    /**
     * Muestra un mensaje informativo.
     */
    private fun mostrarMensaje(mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_SHORT).show()
    }
    
    /**
     * Oculta el teclado virtual.
     */
    private fun ocultarTeclado() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}


// ============================================================================

package es.cordoba.alertas.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.cordoba.alertas.dto.RegistroRequestDTO
import es.cordoba.alertas.repositorio.RepositorioAutenticacion
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel para autenticación (login y registro).
 */
@HiltViewModel
class ViewModelAutenticacion @Inject constructor(
    private val repositorioAuth: RepositorioAutenticacion
) : ViewModel() {
    
    private val _cargando = MutableLiveData<Boolean>()
    val cargando: LiveData<Boolean> = _cargando
    
    private val _loginExitoso = MutableLiveData<Boolean>()
    val loginExitoso: LiveData<Boolean> = _loginExitoso
    
    private val _registroExitoso = MutableLiveData<Boolean>()
    val registroExitoso: LiveData<Boolean> = _registroExitoso
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    /**
     * Realiza el login del usuario.
     */
    fun login(email: String, contrasena: String) {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Iniciando sesión: $email")
                
                val respuesta = repositorioAuth.login(email, contrasena)
                
                Timber.d("Login exitoso: ${respuesta.email}")
                _loginExitoso.value = true
                
            } catch (e: Exception) {
                Timber.e(e, "Error en login")
                _error.value = e.message ?: "Error al iniciar sesión"
                _loginExitoso.value = false
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Registra un nuevo usuario.
     */
    fun registrar(solicitud: RegistroRequestDTO) {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Registrando usuario: ${solicitud.email}")
                
                val respuesta = repositorioAuth.registrar(solicitud)
                
                Timber.d("Registro exitoso: ${respuesta.email}")
                _registroExitoso.value = true
                
            } catch (e: Exception) {
                Timber.e(e, "Error en registro")
                _error.value = e.message ?: "Error al registrar usuario"
                _registroExitoso.value = false
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Verifica si existe una sesión activa.
     */
    fun verificarSesionExistente() {
        viewModelScope.launch {
            try {
                val tieneSesion = repositorioAuth.tieneSesionActiva()
                
                if (tieneSesion) {
                    Timber.d("Sesión activa encontrada")
                    _loginExitoso.value = true
                }
            } catch (e: Exception) {
                Timber.e(e, "Error al verificar sesión")
            }
        }
    }
    
    /**
     * Solicita recuperación de contraseña.
     */
    fun solicitarRecuperacionContrasena(email: String) {
        viewModelScope.launch {
            try {
                Timber.d("Solicitando recuperación de contraseña: $email")
                // TODO: Implementar cuando esté el endpoint
            } catch (e: Exception) {
                Timber.e(e, "Error al solicitar recuperación")
            }
        }
    }
    
    /**
     * Limpia el mensaje de error.
     */
    fun limpiarError() {
        _error.value = null
    }
}
