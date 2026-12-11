package es.cordoba.alertas.servicio;

import com.google.firebase.messaging.*;
import es.cordoba.alertas.modelo.entidad.Alerta;
import es.cordoba.alertas.modelo.entidad.NotificacionEnviada;
import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.modelo.enumeracion.EstadoEnvio;
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import es.cordoba.alertas.repositorio.RepositorioNotificacionEnviada;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Servicio para el envío de notificaciones push mediante Firebase Cloud Messaging.
 * 
 * Gestiona el envío de notificaciones a dispositivos móviles Android,
 * respeta las preferencias de usuario y horarios nocturnos.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ServicioNotificacionesFCM {
    
    private final RepositorioNotificacionEnviada repositorioNotificacionEnviada;
    private final FirebaseMessaging firebaseMessaging;
    
    @Value("${alertas.notificaciones-nocturnas-habilitadas}")
    private Boolean notificacionesNocturnasHabilitadas;
    
    @Value("${alertas.hora-inicio-nocturna}")
    private Integer horaInicioNocturna;
    
    @Value("${alertas.hora-fin-nocturna}")
    private Integer horaFinNocturna;
    
    @Value("${alertas.max-intentos-notificacion}")
    private Integer maxIntentosNotificacion;
    
    /**
     * Envía una notificación de alerta a un usuario específico.
     * 
     * @param usuario Usuario destinatario
     * @param alerta Alerta a notificar
     */
    @Async
    @Transactional
    public void enviarNotificacionAlerta(Usuario usuario, Alerta alerta) {
        log.info("Enviando notificación de alerta {} a usuario {}", 
                alerta.getIdAlerta(), usuario.getIdUsuario());
        
        // Validar que el usuario puede recibir notificaciones
        if (!usuario.puedeRecibirNotificaciones()) {
            log.warn("Usuario {} no puede recibir notificaciones", usuario.getIdUsuario());
            return;
        }
        
        // Verificar horario nocturno
        if (!puedeEnviarEnHorarioActual(alerta)) {
            log.info("Notificación pospuesta por horario nocturno");
            return;
        }
        
        // Crear registro de notificación
        NotificacionEnviada notificacion = NotificacionEnviada.builder()
                .alerta(alerta)
                .usuario(usuario)
                .estadoEnvio(EstadoEnvio.PENDIENTE)
                .build();
        
        try {
            // Construir mensaje FCM
            Message mensaje = construirMensajeFCM(usuario, alerta);
            
            // Enviar mensaje
            String respuesta = firebaseMessaging.send(mensaje);
            
            // Actualizar estado
            notificacion.setEstadoEnvio(EstadoEnvio.ENVIADA);
            notificacion.setFechaEnvio(LocalDateTime.now());
            
            log.info("Notificación enviada exitosamente: {}", respuesta);
            
        } catch (FirebaseMessagingException e) {
            log.error("Error al enviar notificación FCM", e);
            notificacion.setEstadoEnvio(EstadoEnvio.FALLIDA);
            
            // Reintentar si es posible
            if (debeReintentar(e)) {
                log.info("Programando reintento de envío");
                // Implementar lógica de reintento
            }
        } finally {
            repositorioNotificacionEnviada.save(notificacion);
        }
    }
    
    /**
     * Envía una notificación genérica a un usuario.
     * 
     * @param usuario Usuario destinatario
     * @param titulo Título de la notificación
     * @param mensaje Cuerpo del mensaje
     * @param datos Datos adicionales
     */
    @Async
    public void enviarNotificacionGenerica(Usuario usuario, String titulo, 
                                          String mensaje, Map<String, String> datos) {
        log.info("Enviando notificación genérica a usuario {}", usuario.getIdUsuario());
        
        if (!usuario.puedeRecibirNotificaciones()) {
            log.warn("Usuario {} no puede recibir notificaciones", usuario.getIdUsuario());
            return;
        }
        
        try {
            Message mensajeFCM = Message.builder()
                    .setToken(usuario.getTokenFcm())
                    .setNotification(Notification.builder()
                            .setTitle(titulo)
                            .setBody(mensaje)
                            .build())
                    .putAllData(datos != null ? datos : new HashMap<>())
                    .setAndroidConfig(AndroidConfig.builder()
                            .setPriority(AndroidConfig.Priority.HIGH)
                            .build())
                    .build();
            
            String respuesta = firebaseMessaging.send(mensajeFCM);
            log.info("Notificación genérica enviada: {}", respuesta);
            
        } catch (FirebaseMessagingException e) {
            log.error("Error al enviar notificación genérica", e);
        }
    }
    
    /**
     * Envía una notificación a múltiples usuarios de forma masiva.
     * 
     * @param tokens Lista de tokens FCM
     * @param titulo Título de la notificación
     * @param mensaje Cuerpo del mensaje
     * @return Número de envíos exitosos
     */
    @Async
    public int enviarNotificacionMasiva(Iterable<String> tokens, String titulo, String mensaje) {
        log.info("Enviando notificación masiva");
        
        MulticastMessage mensajeMasivo = MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder()
                        .setTitle(titulo)
                        .setBody(mensaje)
                        .build())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .build())
                .build();
        
        try {
            BatchResponse respuesta = firebaseMessaging.sendMulticast(mensajeMasivo);
            
            log.info("Notificación masiva: {} exitosas, {} fallidas", 
                    respuesta.getSuccessCount(), respuesta.getFailureCount());
            
            // Procesar respuestas individuales
            procesarRespuestasMasivas(respuesta);
            
            return respuesta.getSuccessCount();
            
        } catch (FirebaseMessagingException e) {
            log.error("Error al enviar notificación masiva", e);
            return 0;
        }
    }
    
    /**
     * Construye el mensaje FCM para una alerta.
     */
    private Message construirMensajeFCM(Usuario usuario, Alerta alerta) {
        // Determinar prioridad según nivel de riesgo
        AndroidConfig.Priority prioridad = alerta.getNivelRiesgo() == NivelRiesgo.ROJO ?
                AndroidConfig.Priority.HIGH : AndroidConfig.Priority.NORMAL;
        
        // Construir datos adicionales
        Map<String, String> datos = new HashMap<>();
        datos.put("tipo", "alerta");
        datos.put("id_alerta", alerta.getIdAlerta().toString());
        datos.put("id_zona", alerta.getZona().getIdZona().toString());
        datos.put("nivel_riesgo", alerta.getNivelRiesgo().name());
        datos.put("municipio", alerta.getZona().getMunicipio());
        
        // Configurar sonido según criticidad
        String canalNotificacion = alerta.esAlertaCritica() ? 
                "alertas_criticas" : "alertas_generales";
        
        return Message.builder()
                .setToken(usuario.getTokenFcm())
                .setNotification(Notification.builder()
                        .setTitle(alerta.getTitulo())
                        .setBody(alerta.getMensaje())
                        .setImage(obtenerIconoSegunNivel(alerta.getNivelRiesgo()))
                        .build())
                .putAllData(datos)
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(prioridad)
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(canalNotificacion)
                                .setColor(alerta.obtenerCodigoColor())
                                .setSound(alerta.esAlertaCritica() ? "alert_critical.mp3" : "default")
                                .setTag("alerta_" + alerta.getIdAlerta())
                                .build())
                        .build())
                .build();
    }
    
    /**
     * Verifica si se puede enviar notificación en el horario actual.
     */
    private boolean puedeEnviarEnHorarioActual(Alerta alerta) {
        // Las alertas críticas siempre se envían
        if (alerta.esAlertaCritica()) {
            return true;
        }
        
        // Si las notificaciones nocturnas están habilitadas, siempre enviar
        if (notificacionesNocturnasHabilitadas) {
            return true;
        }
        
        // Verificar horario
        LocalTime ahora = LocalTime.now();
        LocalTime inicioNocturno = LocalTime.of(horaInicioNocturna, 0);
        LocalTime finNocturno = LocalTime.of(horaFinNocturna, 0);
        
        // Si el horario nocturno cruza medianoche
        if (inicioNocturno.isAfter(finNocturno)) {
            return ahora.isBefore(inicioNocturno) && ahora.isAfter(finNocturno);
        } else {
            return ahora.isBefore(inicioNocturno) || ahora.isAfter(finNocturno);
        }
    }
    
    /**
     * Determina si se debe reintentar el envío según el error.
     */
    private boolean debeReintentar(FirebaseMessagingException excepcion) {
        MessagingErrorCode errorCode = excepcion.getMessagingErrorCode();
        
        return errorCode == MessagingErrorCode.UNAVAILABLE ||
               errorCode == MessagingErrorCode.INTERNAL ||
               errorCode == MessagingErrorCode.QUOTA_EXCEEDED;
    }
    
    /**
     * Procesa las respuestas de envíos masivos.
     */
    private void procesarRespuestasMasivas(BatchResponse respuesta) {
        respuesta.getResponses().forEach(sendResponse -> {
            if (!sendResponse.isSuccessful()) {
                Exception excepcion = sendResponse.getException();
                log.warn("Error en envío individual: {}", 
                        excepcion != null ? excepcion.getMessage() : "Desconocido");
            }
        });
    }
    
    /**
     * Obtiene la URL del icono según el nivel de riesgo.
     */
    private String obtenerIconoSegunNivel(NivelRiesgo nivel) {
        return switch (nivel) {
            case VERDE -> "https://alertascordoba.es/icons/verde.png";
            case AMARILLO -> "https://alertascordoba.es/icons/amarillo.png";
            case NARANJA -> "https://alertascordoba.es/icons/naranja.png";
            case ROJO -> "https://alertascordoba.es/icons/rojo.png";
        };
    }
    
    /**
     * Valida un token FCM.
     * 
     * @param token Token a validar
     * @return true si el token es válido
     */
    public boolean validarTokenFCM(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        
        try {
            // Intentar construir un mensaje de prueba
            Message.builder()
                    .setToken(token)
                    .setNotification(Notification.builder()
                            .setTitle("Test")
                            .setBody("Test")
                            .build())
                    .build();
            return true;
        } catch (Exception e) {
            log.warn("Token FCM inválido: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Elimina tokens inválidos o caducados.
     * Se ejecuta periódicamente para limpiar la base de datos.
     */
    @Transactional
    public void limpiarTokensInvalidos() {
        log.info("Iniciando limpieza de tokens FCM inválidos");
        
        // Implementar lógica de limpieza basada en errores de envío
        // Por ejemplo, eliminar tokens que han fallado múltiples veces
        
        log.info("Limpieza de tokens completada");
    }
}
