package es.cordoba.alertas.excepcion;

/**
 * Excepción base del sistema de alertas.
 */
public class AlertasExcepcion extends RuntimeException {
    
    public AlertasExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public AlertasExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando un recurso solicitado no existe.
 */
public class RecursoNoEncontradoExcepcion extends AlertasExcepcion {
    
    public RecursoNoEncontradoExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public RecursoNoEncontradoExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando hay errores de validación de datos.
 */
public class ValidacionExcepcion extends AlertasExcepcion {
    
    public ValidacionExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public ValidacionExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando falla la autenticación.
 */
public class AutenticacionExcepcion extends AlertasExcepcion {
    
    public AutenticacionExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public AutenticacionExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando se intenta crear un recurso que ya existe.
 */
public class RecursoYaExisteExcepcion extends AlertasExcepcion {
    
    public RecursoYaExisteExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public RecursoYaExisteExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando hay errores con el modelo de IA.
 */
public class ModeloIAExcepcion extends AlertasExcepcion {
    
    public ModeloIAExcepcion(String mensaje) {
        super(mensaje);
    }
    
    public ModeloIAExcepcion(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

/**
 * Excepción lanzada cuando hay errores de integración con APIs externas.
 */
public class IntegracionAPIExcepcion extends AlertasExcepcion {
    
    private final String nombreAPI;
    
    public IntegracionAPIExcepcion(String nombreAPI, String mensaje) {
        super(String.format("Error en API %s: %s", nombreAPI, mensaje));
        this.nombreAPI = nombreAPI;
    }
    
    public IntegracionAPIExcepcion(String nombreAPI, String mensaje, Throwable causa) {
        super(String.format("Error en API %s: %s", nombreAPI, mensaje), causa);
        this.nombreAPI = nombreAPI;
    }
    
    public String getNombreAPI() {
        return nombreAPI;
    }
}


// ============================================================================

package es.cordoba.alertas.excepcion;

import es.cordoba.alertas.dto.ErrorDTO;
import es.cordoba.alertas.dto.RespuestaDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Manejador global de excepciones para la aplicación.
 * 
 * Captura las excepciones lanzadas por los controladores y las convierte
 * en respuestas HTTP apropiadas con mensajes de error estandarizados.
 */
@RestControllerAdvice
@Slf4j
public class ManejadorExcepcionesGlobal {
    
    /**
     * Maneja excepciones de recurso no encontrado.
     */
    @ExceptionHandler(RecursoNoEncontradoExcepcion.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarRecursoNoEncontrado(
            RecursoNoEncontradoExcepcion ex, WebRequest request) {
        
        log.warn("Recurso no encontrado: {}", ex.getMessage());
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.NOT_FOUND.value())
                .error("Recurso no encontrado")
                .mensaje(ex.getMessage())
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje(ex.getMessage())
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de validación.
     */
    @ExceptionHandler(ValidacionExcepcion.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarValidacion(
            ValidacionExcepcion ex, WebRequest request) {
        
        log.warn("Error de validación: {}", ex.getMessage());
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.BAD_REQUEST.value())
                .error("Error de validación")
                .mensaje(ex.getMessage())
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje(ex.getMessage())
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de autenticación.
     */
    @ExceptionHandler({AutenticacionExcepcion.class, AuthenticationException.class})
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarAutenticacion(
            Exception ex, WebRequest request) {
        
        log.warn("Error de autenticación: {}", ex.getMessage());
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.UNAUTHORIZED.value())
                .error("Error de autenticación")
                .mensaje(ex.getMessage())
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Credenciales inválidas o token expirado")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de acceso denegado.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarAccesoDenegado(
            AccessDeniedException ex, WebRequest request) {
        
        log.warn("Acceso denegado: {}", ex.getMessage());
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.FORBIDDEN.value())
                .error("Acceso denegado")
                .mensaje("No tienes permisos para acceder a este recurso")
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Acceso denegado")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de recurso ya existente.
     */
    @ExceptionHandler(RecursoYaExisteExcepcion.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarRecursoYaExiste(
            RecursoYaExisteExcepcion ex, WebRequest request) {
        
        log.warn("Recurso ya existe: {}", ex.getMessage());
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.CONFLICT.value())
                .error("Recurso ya existe")
                .mensaje(ex.getMessage())
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje(ex.getMessage())
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones del modelo de IA.
     */
    @ExceptionHandler(ModeloIAExcepcion.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarModeloIA(
            ModeloIAExcepcion ex, WebRequest request) {
        
        log.error("Error en modelo de IA: {}", ex.getMessage(), ex);
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Error en modelo de IA")
                .mensaje("No se pudo generar la predicción. Intente nuevamente más tarde.")
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Error en el sistema de predicción")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de integración con APIs externas.
     */
    @ExceptionHandler(IntegracionAPIExcepcion.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarIntegracionAPI(
            IntegracionAPIExcepcion ex, WebRequest request) {
        
        log.error("Error de integración con API {}: {}", ex.getNombreAPI(), ex.getMessage(), ex);
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.SERVICE_UNAVAILABLE.value())
                .error("Error de integración")
                .mensaje(String.format("No se pudo conectar con el servicio %s", ex.getNombreAPI()))
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Servicio temporal no disponible")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja excepciones de validación de Bean Validation.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarValidacionBean(
            MethodArgumentNotValidException ex, WebRequest request) {
        
        List<String> errores = new ArrayList<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String campo = ((FieldError) error).getField();
            String mensaje = error.getDefaultMessage();
            errores.add(String.format("%s: %s", campo, mensaje));
        });
        
        log.warn("Errores de validación: {}", errores);
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.BAD_REQUEST.value())
                .error("Error de validación")
                .mensaje("Los datos enviados no son válidos")
                .path(obtenerRuta(request))
                .detalles(errores)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Errores de validación en los datos enviados")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Maneja cualquier otra excepción no capturada.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaDTO<ErrorDTO>> manejarExcepcionGeneral(
            Exception ex, WebRequest request) {
        
        log.error("Error inesperado: {}", ex.getMessage(), ex);
        
        ErrorDTO error = ErrorDTO.builder()
                .timestamp(LocalDateTime.now())
                .codigo(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Error interno del servidor")
                .mensaje("Ha ocurrido un error inesperado. Por favor, contacte al soporte.")
                .path(obtenerRuta(request))
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                RespuestaDTO.<ErrorDTO>builder()
                        .exito(false)
                        .mensaje("Error interno del servidor")
                        .datos(error)
                        .build()
        );
    }
    
    /**
     * Extrae la ruta de la petición.
     */
    private String obtenerRuta(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
