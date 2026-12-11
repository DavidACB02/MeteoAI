package es.cordoba.alertas.controlador;

import es.cordoba.alertas.dto.*;
import es.cordoba.alertas.servicio.ServicioAutenticacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador REST para autenticación de usuarios.
 * 
 * Proporciona endpoints para registro, inicio de sesión y gestión
 * de contraseñas.
 */
@RestController
@RequestMapping("/autenticacion")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Autenticación", description = "Gestión de autenticación y registro de usuarios")
public class ControladorAutenticacion {
    
    private final ServicioAutenticacion servicioAutenticacion;
    
    /**
     * Registra un nuevo usuario en el sistema.
     * 
     * @param solicitud Datos del nuevo usuario
     * @return Token JWT y datos del usuario
     */
    @PostMapping("/registro")
    @Operation(
        summary = "Registrar nuevo usuario",
        description = "Crea una nueva cuenta de usuario y retorna un token JWT",
        responses = {
            @ApiResponse(
                responseCode = "201",
                description = "Usuario registrado exitosamente",
                content = @Content(schema = @Schema(implementation = LoginResponseDTO.class))
            ),
            @ApiResponse(responseCode = "400", description = "Datos de registro inválidos"),
            @ApiResponse(responseCode = "409", description = "El email ya está registrado")
        }
    )
    public ResponseEntity<RespuestaDTO<LoginResponseDTO>> registrar(
            @Valid @RequestBody RegistroRequestDTO solicitud) {
        
        log.info("Solicitud de registro recibida: {}", solicitud.getEmail());
        
        LoginResponseDTO respuesta = servicioAutenticacion.registrarUsuario(solicitud);
        
        log.info("Usuario registrado exitosamente: {}", solicitud.getEmail());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(
            RespuestaDTO.<LoginResponseDTO>builder()
                .exito(true)
                .mensaje("Usuario registrado exitosamente")
                .datos(respuesta)
                .build()
        );
    }
    
    /**
     * Inicia sesión de un usuario existente.
     * 
     * @param solicitud Credenciales de acceso
     * @return Token JWT y datos del usuario
     */
    @PostMapping("/login")
    @Operation(
        summary = "Iniciar sesión",
        description = "Autentica un usuario y retorna un token JWT",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Inicio de sesión exitoso",
                content = @Content(schema = @Schema(implementation = LoginResponseDTO.class))
            ),
            @ApiResponse(responseCode = "401", description = "Credenciales inválidas")
        }
    )
    public ResponseEntity<RespuestaDTO<LoginResponseDTO>> login(
            @Valid @RequestBody LoginRequestDTO solicitud) {
        
        log.info("Solicitud de login recibida: {}", solicitud.getEmail());
        
        LoginResponseDTO respuesta = servicioAutenticacion.iniciarSesion(solicitud);
        
        return ResponseEntity.ok(
            RespuestaDTO.<LoginResponseDTO>builder()
                .exito(true)
                .mensaje("Inicio de sesión exitoso")
                .datos(respuesta)
                .build()
        );
    }
    
    /**
     * Verifica si un token JWT es válido.
     * 
     * @param token Token a verificar (sin el prefijo "Bearer ")
     * @return Resultado de la verificación
     */
    @GetMapping("/verificar-token")
    @Operation(
        summary = "Verificar token JWT",
        description = "Verifica si un token JWT es válido",
        responses = {
            @ApiResponse(responseCode = "200", description = "Token verificado"),
            @ApiResponse(responseCode = "401", description = "Token inválido o expirado")
        }
    )
    public ResponseEntity<RespuestaDTO<Boolean>> verificarToken(
            @RequestParam String token) {
        
        log.debug("Verificando token JWT");
        
        boolean valido = servicioAutenticacion.verificarToken(token);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Boolean>builder()
                .exito(valido)
                .mensaje(valido ? "Token válido" : "Token inválido o expirado")
                .datos(valido)
                .build()
        );
    }
    
    /**
     * Solicita recuperación de contraseña.
     * 
     * @param email Email del usuario
     * @return Confirmación de envío
     */
    @PostMapping("/recuperar-contrasena")
    @Operation(
        summary = "Recuperar contraseña",
        description = "Envía un email con instrucciones para recuperar la contraseña",
        responses = {
            @ApiResponse(responseCode = "200", description = "Email enviado exitosamente"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> recuperarContrasena(
            @RequestParam String email) {
        
        log.info("Solicitud de recuperación de contraseña para: {}", email);
        
        servicioAutenticacion.solicitarRecuperacionContrasena(email);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Se ha enviado un email con instrucciones para recuperar tu contraseña")
                .build()
        );
    }
    
    /**
     * Cambia la contraseña de un usuario autenticado.
     * 
     * @param idUsuario ID del usuario
     * @param solicitud Contraseña actual y nueva
     * @return Confirmación de cambio
     */
    @PostMapping("/cambiar-contrasena/{idUsuario}")
    @Operation(
        summary = "Cambiar contraseña",
        description = "Cambia la contraseña de un usuario autenticado",
        responses = {
            @ApiResponse(responseCode = "200", description = "Contraseña cambiada exitosamente"),
            @ApiResponse(responseCode = "400", description = "Contraseña actual incorrecta"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> cambiarContrasena(
            @PathVariable Long idUsuario,
            @RequestBody @Valid CambioContrasenaDTO solicitud) {
        
        log.info("Solicitud de cambio de contraseña para usuario ID: {}", idUsuario);
        
        servicioAutenticacion.cambiarContrasena(
            idUsuario,
            solicitud.getContrasenaActual(),
            solicitud.getContrasenaNueva()
        );
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Contraseña actualizada exitosamente")
                .build()
        );
    }
    
    /**
     * Cierra sesión invalidando el token (lado cliente).
     * 
     * @return Confirmación de cierre de sesión
     */
    @PostMapping("/logout")
    @Operation(
        summary = "Cerrar sesión",
        description = "Invalida el token de sesión actual (debe eliminarse del cliente)",
        responses = {
            @ApiResponse(responseCode = "200", description = "Sesión cerrada exitosamente")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> logout() {
        log.info("Solicitud de logout recibida");
        
        // En JWT stateless, el logout se maneja en el cliente eliminando el token
        // Aquí solo retornamos confirmación
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Sesión cerrada exitosamente")
                .build()
        );
    }
}


// ============================================================================
// DTO adicional necesario
// ============================================================================

package es.cordoba.alertas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para cambio de contraseña.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CambioContrasenaDTO {
    
    @NotBlank(message = "La contraseña actual es obligatoria")
    private String contrasenaActual;
    
    @NotBlank(message = "La nueva contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
        message = "La contraseña debe contener mayúsculas, minúsculas y números"
    )
    private String contrasenaNueva;
    
    @NotBlank(message = "La confirmación de contraseña es obligatoria")
    private String contrasenaConfirmacion;
}
