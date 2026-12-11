/**
 * ============================================================================
 * VIEWMODEL DE AUTENTICACIÓN
 * Sistema de Alertas de Inundaciones - Córdoba
 * ============================================================================
 * 
 * ViewModel que gestiona toda la lógica de autenticación incluyendo:
 * - Inicio de sesión
 * - Registro de usuarios
 * - Recuperación de contraseña
 * - Gestión de sesión
 * - Validaciones
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 * @since 2026
 */

package es.cordoba.alertas.ui.autenticacion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.cordoba.alertas.datos.local.DataStorePreferencias
import es.cordoba.alertas.datos.remoto.api.ApiAutenticacion
import es.cordoba.alertas.datos.remoto.dto.*
import es.cordoba.alertas.dominio.modelo.Usuario
import es.cordoba.alertas.dominio.repositorio.RepositorioUsuarios
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.regex.Pattern
import javax.inject.Inject

@HiltViewModel
class ViewModelAutenticacion @Inject constructor(
    private val repositorioUsuarios: RepositorioUsuarios,
    private val apiAutenticacion: ApiAutenticacion,
    private val preferencias: DataStorePreferencias
) : ViewModel() {

    // ============================================================================
    // ESTADO DE UI
    // ============================================================================

    private val _estadoLogin = MutableStateFlow(EstadoFormularioLogin())
    val estadoLogin: StateFlow<EstadoFormularioLogin> = _estadoLogin.asStateFlow()

    private val _estadoRegistro = MutableStateFlow(EstadoFormularioRegistro())
    val estadoRegistro: StateFlow<EstadoFormularioRegistro> = _estadoRegistro.asStateFlow()

    private val _estadoAutenticacion = MutableStateFlow<EstadoAutenticacion>(EstadoAutenticacion.Inicial)
    val estadoAutenticacion: StateFlow<EstadoAutenticacion> = _estadoAutenticacion.asStateFlow()

    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    private val _eventoNavegacion = MutableSharedFlow<EventoNavegacion>()
    val eventoNavegacion: SharedFlow<EventoNavegacion> = _eventoNavegacion.asSharedFlow()

    // ============================================================================
    // INICIALIZACIÓN
    // ============================================================================

    init {
        verificarSesionExistente()
    }

    private fun verificarSesionExistente() {
        viewModelScope.launch {
            preferencias.obtenerToken().collect { token ->
                if (!token.isNullOrBlank()) {
                    cargarUsuarioActual()
                }
            }
        }
    }

    private fun cargarUsuarioActual() {
        viewModelScope.launch {
            try {
                val usuario = repositorioUsuarios.obtenerUsuarioActual()
                _usuarioActual.value = usuario
                _estadoAutenticacion.value = EstadoAutenticacion.Autenticado(usuario)
            } catch (e: Exception) {
                cerrarSesion()
            }
        }
    }

    // ============================================================================
    // LOGIN
    // ============================================================================

    fun actualizarEmailLogin(email: String) {
        _estadoLogin.update { it.copy(email = email, errorEmail = validarEmail(email)) }
    }

    fun actualizarContrasenaLogin(contrasena: String) {
        _estadoLogin.update { it.copy(
            contrasena = contrasena,
            errorContrasena = if (contrasena.isBlank()) "La contraseña es obligatoria" else null
        )}
    }

    fun actualizarRecordarSesion(recordar: Boolean) {
        _estadoLogin.update { it.copy(recordarSesion = recordar) }
    }

    fun iniciarSesion() {
        val estado = _estadoLogin.value
        val errorEmail = validarEmail(estado.email)
        val errorContrasena = if (estado.contrasena.isBlank()) "La contraseña es obligatoria" else null

        if (errorEmail != null || errorContrasena != null) {
            _estadoLogin.update { it.copy(errorEmail = errorEmail, errorContrasena = errorContrasena) }
            return
        }

        viewModelScope.launch {
            _estadoAutenticacion.value = EstadoAutenticacion.Cargando

            try {
                val peticion = PeticionLogin(
                    email = estado.email.trim(),
                    contrasena = estado.contrasena
                )

                val resultado = apiAutenticacion.login(peticion)

                if (resultado.isSuccessful && resultado.body() != null) {
                    val respuesta = resultado.body()!!
                    preferencias.guardarToken(respuesta.token)
                    preferencias.guardarIdUsuario(respuesta.usuario.id)
                    
                    if (estado.recordarSesion) {
                        preferencias.guardarRecordarSesion(true)
                    }

                    val usuario = respuesta.usuario.aModelo()
                    _usuarioActual.value = usuario
                    _estadoAutenticacion.value = EstadoAutenticacion.Autenticado(usuario)
                    _eventoNavegacion.emit(EventoNavegacion.IrAPrincipal)
                } else {
                    _estadoAutenticacion.value = EstadoAutenticacion.Error("Credenciales incorrectas")
                }
            } catch (e: Exception) {
                _estadoAutenticacion.value = EstadoAutenticacion.Error(
                    e.message ?: "Error de conexión"
                )
            }
        }
    }

    // ============================================================================
    // REGISTRO
    // ============================================================================

    fun actualizarNombreRegistro(nombre: String) {
        _estadoRegistro.update { it.copy(
            nombre = nombre,
            errorNombre = if (nombre.isBlank()) "El nombre es obligatorio" 
                         else if (nombre.length < 2) "Nombre demasiado corto" else null
        )}
    }

    fun actualizarApellidosRegistro(apellidos: String) {
        _estadoRegistro.update { it.copy(
            apellidos = apellidos,
            errorApellidos = if (apellidos.isBlank()) "Los apellidos son obligatorios" else null
        )}
    }

    fun actualizarEmailRegistro(email: String) {
        _estadoRegistro.update { it.copy(email = email, errorEmail = validarEmail(email)) }
    }

    fun actualizarTelefonoRegistro(telefono: String) {
        _estadoRegistro.update { it.copy(
            telefono = telefono,
            errorTelefono = validarTelefono(telefono)
        )}
    }

    fun actualizarContrasenaRegistro(contrasena: String) {
        val estado = _estadoRegistro.value
        _estadoRegistro.update { it.copy(
            contrasena = contrasena,
            errorContrasena = validarContrasena(contrasena),
            errorConfirmarContrasena = if (estado.confirmarContrasena.isNotEmpty() && 
                contrasena != estado.confirmarContrasena) "Las contraseñas no coinciden" else null
        )}
    }

    fun actualizarConfirmarContrasenaRegistro(confirmar: String) {
        val estado = _estadoRegistro.value
        _estadoRegistro.update { it.copy(
            confirmarContrasena = confirmar,
            errorConfirmarContrasena = if (confirmar != estado.contrasena) 
                "Las contraseñas no coinciden" else null
        )}
    }

    fun actualizarMunicipioRegistro(municipio: String) {
        _estadoRegistro.update { it.copy(municipio = municipio) }
    }

    fun actualizarAceptaTerminos(acepta: Boolean) {
        _estadoRegistro.update { it.copy(aceptaTerminos = acepta) }
    }

    fun actualizarAceptaNotificaciones(acepta: Boolean) {
        _estadoRegistro.update { it.copy(aceptaNotificaciones = acepta) }
    }

    fun registrarUsuario() {
        val estado = _estadoRegistro.value

        // Validar todos los campos
        val errores = validarFormularioRegistro(estado)
        if (errores.hayErrores) {
            _estadoRegistro.update { errores }
            return
        }

        viewModelScope.launch {
            _estadoAutenticacion.value = EstadoAutenticacion.Cargando

            try {
                val peticion = PeticionRegistro(
                    nombre = estado.nombre.trim(),
                    apellidos = estado.apellidos.trim(),
                    email = estado.email.trim(),
                    telefono = estado.telefono.takeIf { it.isNotBlank() },
                    contrasena = estado.contrasena,
                    municipio = estado.municipio.takeIf { it.isNotBlank() },
                    aceptaTerminos = estado.aceptaTerminos,
                    aceptaNotificaciones = estado.aceptaNotificaciones
                )

                val resultado = apiAutenticacion.registro(peticion)

                if (resultado.isSuccessful && resultado.body() != null) {
                    val respuesta = resultado.body()!!
                    preferencias.guardarToken(respuesta.token)
                    preferencias.guardarIdUsuario(respuesta.usuario.id)

                    val usuario = respuesta.usuario.aModelo()
                    _usuarioActual.value = usuario
                    _estadoAutenticacion.value = EstadoAutenticacion.Autenticado(usuario)
                    _eventoNavegacion.emit(EventoNavegacion.IrAPrincipal)
                } else {
                    val mensajeError = when (resultado.code()) {
                        409 -> "El email ya está registrado"
                        400 -> "Datos de registro inválidos"
                        else -> "Error en el registro"
                    }
                    _estadoAutenticacion.value = EstadoAutenticacion.Error(mensajeError)
                }
            } catch (e: Exception) {
                _estadoAutenticacion.value = EstadoAutenticacion.Error(
                    e.message ?: "Error de conexión"
                )
            }
        }
    }

    // ============================================================================
    // RECUPERACIÓN DE CONTRASEÑA
    // ============================================================================

    fun solicitarRecuperacionContrasena(email: String) {
        val errorEmail = validarEmail(email)
        if (errorEmail != null) {
            _estadoAutenticacion.value = EstadoAutenticacion.Error(errorEmail)
            return
        }

        viewModelScope.launch {
            _estadoAutenticacion.value = EstadoAutenticacion.Cargando

            try {
                val resultado = apiAutenticacion.solicitarRecuperacion(
                    PeticionRecuperacion(email = email.trim())
                )

                if (resultado.isSuccessful) {
                    _estadoAutenticacion.value = EstadoAutenticacion.RecuperacionEnviada
                    _eventoNavegacion.emit(EventoNavegacion.MostrarMensaje(
                        "Se ha enviado un email con instrucciones para recuperar tu contraseña"
                    ))
                } else {
                    _estadoAutenticacion.value = EstadoAutenticacion.Error(
                        "No se encontró ninguna cuenta con ese email"
                    )
                }
            } catch (e: Exception) {
                _estadoAutenticacion.value = EstadoAutenticacion.Error(
                    e.message ?: "Error de conexión"
                )
            }
        }
    }

    // ============================================================================
    // GESTIÓN DE SESIÓN
    // ============================================================================

    fun cerrarSesion() {
        viewModelScope.launch {
            try {
                // Notificar al servidor
                apiAutenticacion.logout()
            } catch (e: Exception) {
                // Ignorar errores de red al cerrar sesión
            } finally {
                // Limpiar datos locales
                preferencias.limpiarSesion()
                _usuarioActual.value = null
                _estadoAutenticacion.value = EstadoAutenticacion.Inicial
                _estadoLogin.value = EstadoFormularioLogin()
                _estadoRegistro.value = EstadoFormularioRegistro()
                _eventoNavegacion.emit(EventoNavegacion.IrALogin)
            }
        }
    }

    fun renovarToken() {
        viewModelScope.launch {
            try {
                val resultado = apiAutenticacion.renovarToken()
                if (resultado.isSuccessful && resultado.body() != null) {
                    preferencias.guardarToken(resultado.body()!!.token)
                }
            } catch (e: Exception) {
                // Si falla la renovación, cerrar sesión
                cerrarSesion()
            }
        }
    }

    // ============================================================================
    // VALIDACIONES
    // ============================================================================

    private fun validarEmail(email: String): String? {
        return when {
            email.isBlank() -> "El email es obligatorio"
            !PATRON_EMAIL.matcher(email).matches() -> "Email no válido"
            else -> null
        }
    }

    private fun validarContrasena(contrasena: String): String? {
        return when {
            contrasena.isBlank() -> "La contraseña es obligatoria"
            contrasena.length < 8 -> "Mínimo 8 caracteres"
            !contrasena.any { it.isDigit() } -> "Debe contener al menos un número"
            !contrasena.any { it.isUpperCase() } -> "Debe contener al menos una mayúscula"
            else -> null
        }
    }

    private fun validarTelefono(telefono: String): String? {
        if (telefono.isBlank()) return null
        return if (!PATRON_TELEFONO.matcher(telefono).matches()) "Teléfono no válido" else null
    }

    private fun validarFormularioRegistro(estado: EstadoFormularioRegistro): EstadoFormularioRegistro {
        return estado.copy(
            errorNombre = if (estado.nombre.isBlank()) "El nombre es obligatorio" 
                         else if (estado.nombre.length < 2) "Nombre demasiado corto" else null,
            errorApellidos = if (estado.apellidos.isBlank()) "Los apellidos son obligatorios" else null,
            errorEmail = validarEmail(estado.email),
            errorTelefono = validarTelefono(estado.telefono),
            errorContrasena = validarContrasena(estado.contrasena),
            errorConfirmarContrasena = if (estado.confirmarContrasena != estado.contrasena) 
                "Las contraseñas no coinciden" else null,
            errorTerminos = if (!estado.aceptaTerminos) "Debes aceptar los términos y condiciones" else null
        )
    }

    fun limpiarErrores() {
        _estadoAutenticacion.value = EstadoAutenticacion.Inicial
    }

    // ============================================================================
    // CONSTANTES
    // ============================================================================

    companion object {
        private val PATRON_EMAIL = Pattern.compile(
            "[a-zA-Z0-9+._%\\-]{1,256}@[a-zA-Z0-9][a-zA-Z0-9\\-]{0,64}" +
            "(\\.[a-zA-Z0-9][a-zA-Z0-9\\-]{0,25})+"
        )
        private val PATRON_TELEFONO = Pattern.compile("^[6789]\\d{8}$")
    }
}

// ============================================================================
// MODELOS DE ESTADO
// ============================================================================

data class EstadoFormularioLogin(
    val email: String = "",
    val contrasena: String = "",
    val recordarSesion: Boolean = false,
    val errorEmail: String? = null,
    val errorContrasena: String? = null
)

data class EstadoFormularioRegistro(
    val nombre: String = "",
    val apellidos: String = "",
    val email: String = "",
    val telefono: String = "",
    val contrasena: String = "",
    val confirmarContrasena: String = "",
    val municipio: String = "",
    val aceptaTerminos: Boolean = false,
    val aceptaNotificaciones: Boolean = true,
    val errorNombre: String? = null,
    val errorApellidos: String? = null,
    val errorEmail: String? = null,
    val errorTelefono: String? = null,
    val errorContrasena: String? = null,
    val errorConfirmarContrasena: String? = null,
    val errorTerminos: String? = null
) {
    val hayErrores: Boolean
        get() = errorNombre != null || errorApellidos != null || errorEmail != null ||
                errorTelefono != null || errorContrasena != null || 
                errorConfirmarContrasena != null || errorTerminos != null
}

sealed class EstadoAutenticacion {
    object Inicial : EstadoAutenticacion()
    object Cargando : EstadoAutenticacion()
    data class Autenticado(val usuario: Usuario) : EstadoAutenticacion()
    data class Error(val mensaje: String) : EstadoAutenticacion()
    object RecuperacionEnviada : EstadoAutenticacion()
}

sealed class EventoNavegacion {
    object IrAPrincipal : EventoNavegacion()
    object IrALogin : EventoNavegacion()
    object IrARegistro : EventoNavegacion()
    data class MostrarMensaje(val mensaje: String) : EventoNavegacion()
}

// ============================================================================
// DTOs AUXILIARES
// ============================================================================

data class PeticionLogin(val email: String, val contrasena: String)
data class PeticionRegistro(
    val nombre: String,
    val apellidos: String,
    val email: String,
    val telefono: String?,
    val contrasena: String,
    val municipio: String?,
    val aceptaTerminos: Boolean,
    val aceptaNotificaciones: Boolean
)
data class PeticionRecuperacion(val email: String)

interface ApiAutenticacion {
    suspend fun login(peticion: PeticionLogin): retrofit2.Response<RespuestaAutenticacion>
    suspend fun registro(peticion: PeticionRegistro): retrofit2.Response<RespuestaAutenticacion>
    suspend fun solicitarRecuperacion(peticion: PeticionRecuperacion): retrofit2.Response<Unit>
    suspend fun logout(): retrofit2.Response<Unit>
    suspend fun renovarToken(): retrofit2.Response<RespuestaToken>
}

data class RespuestaAutenticacion(val token: String, val usuario: DtoUsuario)
data class RespuestaToken(val token: String)
data class DtoUsuario(
    val id: Long,
    val nombre: String,
    val apellidos: String,
    val email: String,
    val telefono: String?,
    val municipio: String?
) {
    fun aModelo() = Usuario(
        id = id,
        nombre = nombre,
        apellidos = apellidos,
        email = email,
        telefono = telefono,
        municipio = municipio
    )
}
