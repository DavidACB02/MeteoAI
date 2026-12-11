package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.LoginRequestDTO;
import es.cordoba.alertas.dto.LoginResponseDTO;
import es.cordoba.alertas.dto.RegistroRequestDTO;
import es.cordoba.alertas.dto.UsuarioDTO;
import es.cordoba.alertas.excepcion.AutenticacionExcepcion;
import es.cordoba.alertas.excepcion.RecursoYaExisteExcepcion;
import es.cordoba.alertas.excepcion.ValidacionExcepcion;
import es.cordoba.alertas.mapper.MapperUsuario;
import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.repositorio.RepositorioUsuario;
import es.cordoba.alertas.seguridad.ProveedorTokenJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Servicio de autenticación y gestión de usuarios.
 * 
 * Maneja el registro de nuevos usuarios, inicio de sesión,
 * generación de tokens JWT y validaciones de seguridad.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioAutenticacion {
    
    private final RepositorioUsuario repositorioUsuario;
    private final PasswordEncoder passwordEncoder;
    private final ProveedorTokenJWT proveedorTokenJWT;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final MapperUsuario mapperUsuario;
    
    /**
     * Registra un nuevo usuario en el sistema.
     * 
     * @param solicitud Datos del nuevo usuario
     * @return Usuario creado con token JWT
     */
    public LoginResponseDTO registrarUsuario(RegistroRequestDTO solicitud) {
        log.info("Registrando nuevo usuario: {}", solicitud.getEmail());
        
        // Validar datos de registro
        validarDatosRegistro(solicitud);
        
        // Verificar que el email no exista
        if (repositorioUsuario.existsByEmail(solicitud.getEmail())) {
            log.warn("Intento de registro con email existente: {}", solicitud.getEmail());
            throw new RecursoYaExisteExcepcion(
                    "Ya existe un usuario registrado con el email: " + solicitud.getEmail());
        }
        
        // Crear entidad usuario
        Usuario usuario = Usuario.builder()
                .nombre(solicitud.getNombre())
                .apellidos(solicitud.getApellidos())
                .email(solicitud.getEmail().toLowerCase())
                .telefono(solicitud.getTelefono())
                .contrasenaHash(passwordEncoder.encode(solicitud.getContrasena()))
                .latitud(solicitud.getLatitud() != null ? 
                        BigDecimal.valueOf(solicitud.getLatitud()) : null)
                .longitud(solicitud.getLongitud() != null ? 
                        BigDecimal.valueOf(solicitud.getLongitud()) : null)
                .municipio(solicitud.getMunicipio())
                .notificacionesActivas(true)
                .ubicacionCompartida(false)
                .activo(true)
                .build();
        
        // Guardar usuario
        usuario = repositorioUsuario.save(usuario);
        
        log.info("Usuario registrado exitosamente: ID {}, Email {}", 
                usuario.getIdUsuario(), usuario.getEmail());
        
        // Generar token JWT
        UserDetails userDetails = userDetailsService.loadUserByUsername(usuario.getEmail());
        String token = proveedorTokenJWT.generarToken(userDetails);
        
        // Construir respuesta
        return LoginResponseDTO.builder()
                .token(token)
                .tipoToken("Bearer")
                .idUsuario(usuario.getIdUsuario())
                .email(usuario.getEmail())
                .nombreCompleto(usuario.getNombreCompleto())
                .fechaExpiracion(proveedorTokenJWT.calcularFechaExpiracion())
                .build();
    }
    
    /**
     * Inicia sesión de un usuario existente.
     * 
     * @param solicitud Credenciales de acceso
     * @return Token JWT y datos del usuario
     */
    public LoginResponseDTO iniciarSesion(LoginRequestDTO solicitud) {
        log.info("Intento de inicio de sesión: {}", solicitud.getEmail());
        
        try {
            // Autenticar usuario
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            solicitud.getEmail().toLowerCase(),
                            solicitud.getContrasena()
                    )
            );
            
            // Obtener usuario de la base de datos
            Usuario usuario = repositorioUsuario.findByEmailAndActivoTrue(
                    solicitud.getEmail().toLowerCase())
                    .orElseThrow(() -> new AutenticacionExcepcion("Credenciales inválidas"));
            
            // Actualizar último acceso
            usuario.setUltimoAcceso(LocalDateTime.now());
            repositorioUsuario.save(usuario);
            
            // Generar token JWT
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            String token = proveedorTokenJWT.generarToken(userDetails);
            
            log.info("Inicio de sesión exitoso: Usuario ID {}", usuario.getIdUsuario());
            
            // Construir respuesta
            return LoginResponseDTO.builder()
                    .token(token)
                    .tipoToken("Bearer")
                    .idUsuario(usuario.getIdUsuario())
                    .email(usuario.getEmail())
                    .nombreCompleto(usuario.getNombreCompleto())
                    .fechaExpiracion(proveedorTokenJWT.calcularFechaExpiracion())
                    .build();
            
        } catch (AuthenticationException e) {
            log.warn("Fallo de autenticación para: {}", solicitud.getEmail());
            throw new AutenticacionExcepcion("Email o contraseña incorrectos");
        }
    }
    
    /**
     * Verifica si un token JWT es válido.
     * 
     * @param token Token a verificar
     * @return true si el token es válido
     */
    @Transactional(readOnly = true)
    public boolean verificarToken(String token) {
        try {
            String email = proveedorTokenJWT.extraerNombreUsuario(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);
            return proveedorTokenJWT.validarToken(token, userDetails);
        } catch (Exception e) {
            log.error("Error al verificar token: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Obtiene el usuario actual desde un token JWT.
     * 
     * @param token Token JWT
     * @return Datos del usuario
     */
    @Transactional(readOnly = true)
    public UsuarioDTO obtenerUsuarioDesdeToken(String token) {
        String email = proveedorTokenJWT.extraerNombreUsuario(token);
        
        Usuario usuario = repositorioUsuario.findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new AutenticacionExcepcion("Usuario no encontrado"));
        
        return mapperUsuario.toDTO(usuario);
    }
    
    /**
     * Cambia la contraseña de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param contrasenaActual Contraseña actual
     * @param contrasenaNueva Nueva contraseña
     */
    public void cambiarContrasena(Long idUsuario, String contrasenaActual, String contrasenaNueva) {
        log.info("Cambio de contraseña solicitado para usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new AutenticacionExcepcion("Usuario no encontrado"));
        
        // Verificar contraseña actual
        if (!passwordEncoder.matches(contrasenaActual, usuario.getContrasenaHash())) {
            log.warn("Contraseña actual incorrecta para usuario ID: {}", idUsuario);
            throw new AutenticacionExcepcion("La contraseña actual es incorrecta");
        }
        
        // Validar nueva contraseña
        validarContrasena(contrasenaNueva);
        
        // Actualizar contraseña
        usuario.setContrasenaHash(passwordEncoder.encode(contrasenaNueva));
        repositorioUsuario.save(usuario);
        
        log.info("Contraseña actualizada exitosamente para usuario ID: {}", idUsuario);
    }
    
    /**
     * Solicita recuperación de contraseña.
     * 
     * @param email Email del usuario
     */
    public void solicitarRecuperacionContrasena(String email) {
        log.info("Solicitud de recuperación de contraseña para: {}", email);
        
        Usuario usuario = repositorioUsuario.findByEmailAndActivoTrue(email.toLowerCase())
                .orElseThrow(() -> new AutenticacionExcepcion(
                        "No existe un usuario con ese email"));
        
        // TODO: Implementar envío de email con token de recuperación
        // Por ahora solo registramos el evento
        
        log.info("Email de recuperación enviado a: {}", email);
    }
    
    /**
     * Desactiva una cuenta de usuario.
     * 
     * @param idUsuario ID del usuario
     */
    public void desactivarCuenta(Long idUsuario) {
        log.info("Desactivando cuenta de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new AutenticacionExcepcion("Usuario no encontrado"));
        
        usuario.setActivo(false);
        repositorioUsuario.save(usuario);
        
        log.info("Cuenta desactivada exitosamente: Usuario ID {}", idUsuario);
    }
    
    /**
     * Valida los datos de registro.
     */
    private void validarDatosRegistro(RegistroRequestDTO solicitud) {
        // Validar nombre
        if (solicitud.getNombre() == null || solicitud.getNombre().isBlank()) {
            throw new ValidacionExcepcion("El nombre es obligatorio");
        }
        
        // Validar apellidos
        if (solicitud.getApellidos() == null || solicitud.getApellidos().isBlank()) {
            throw new ValidacionExcepcion("Los apellidos son obligatorios");
        }
        
        // Validar email
        if (solicitud.getEmail() == null || solicitud.getEmail().isBlank()) {
            throw new ValidacionExcepcion("El email es obligatorio");
        }
        
        if (!solicitud.getEmail().matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            throw new ValidacionExcepcion("El email no tiene un formato válido");
        }
        
        // Validar contraseña
        validarContrasena(solicitud.getContrasena());
        
        // Validar confirmación de contraseña
        if (!solicitud.getContrasena().equals(solicitud.getContrasenaConfirmacion())) {
            throw new ValidacionExcepcion("Las contraseñas no coinciden");
        }
        
        // Validar aceptación de términos
        if (solicitud.getAceptaTerminos() == null || !solicitud.getAceptaTerminos()) {
            throw new ValidacionExcepcion("Debe aceptar los términos y condiciones");
        }
        
        // Validar ubicación si se proporciona
        if (solicitud.getLatitud() != null && solicitud.getLongitud() != null) {
            if (solicitud.getLatitud() < 37.0 || solicitud.getLatitud() > 38.7) {
                throw new ValidacionExcepcion("La latitud debe estar dentro de Córdoba");
            }
            if (solicitud.getLongitud() < -5.6 || solicitud.getLongitud() > -4.0) {
                throw new ValidacionExcepcion("La longitud debe estar dentro de Córdoba");
            }
        }
    }
    
    /**
     * Valida el formato y seguridad de una contraseña.
     */
    private void validarContrasena(String contrasena) {
        if (contrasena == null || contrasena.isBlank()) {
            throw new ValidacionExcepcion("La contraseña es obligatoria");
        }
        
        if (contrasena.length() < 8) {
            throw new ValidacionExcepcion("La contraseña debe tener al menos 8 caracteres");
        }
        
        if (!contrasena.matches(".*[A-Z].*")) {
            throw new ValidacionExcepcion("La contraseña debe contener al menos una mayúscula");
        }
        
        if (!contrasena.matches(".*[a-z].*")) {
            throw new ValidacionExcepcion("La contraseña debe contener al menos una minúscula");
        }
        
        if (!contrasena.matches(".*\\d.*")) {
            throw new ValidacionExcepcion("La contraseña debe contener al menos un número");
        }
    }
}
