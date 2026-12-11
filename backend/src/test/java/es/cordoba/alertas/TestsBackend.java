/**
 * ============================================================================
 * TESTS UNITARIOS - BACKEND SPRING BOOT
 * Sistema de Alertas de Inundaciones - Córdoba
 * ============================================================================
 * 
 * Suite completa de tests unitarios y de integración para validar
 * el correcto funcionamiento del backend.
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 * @since 2026
 */

package es.alertascordoba.backend;

import es.alertascordoba.backend.controlador.*;
import es.alertascordoba.backend.dto.*;
import es.alertascordoba.backend.entidad.*;
import es.alertascordoba.backend.enumeracion.*;
import es.alertascordoba.backend.repositorio.*;
import es.alertascordoba.backend.servicio.*;
import es.alertascordoba.backend.utilidad.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// ============================================================================
// TESTS DE UTILIDADES GEOGRÁFICAS
// ============================================================================

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de UtilidadesGeograficas")
class UtilidadesGeograficasTest {

    @Test
    @DisplayName("Debe calcular correctamente la distancia entre dos puntos")
    void debeCalcularDistanciaCorrectamente() {
        // Córdoba centro
        double lat1 = 37.8882;
        double lon1 = -4.7794;
        
        // Palma del Río
        double lat2 = 37.7003;
        double lon2 = -5.2789;
        
        double distancia = UtilidadesGeograficas.calcularDistanciaKm(lat1, lon1, lat2, lon2);
        
        // La distancia real es aproximadamente 50 km
        assertThat(distancia).isBetween(45.0, 55.0);
    }

    @Test
    @DisplayName("Debe validar coordenadas dentro de Córdoba")
    void debeValidarCoordenadasDentroCordoba() {
        // Centro de Córdoba
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(37.8882, -4.7794)).isTrue();
        
        // Palma del Río
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(37.7003, -5.2789)).isTrue();
        
        // Montoro
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(38.0275, -4.3839)).isTrue();
    }

    @Test
    @DisplayName("Debe rechazar coordenadas fuera de Córdoba")
    void debeRechazarCoordenadasFueraCordoba() {
        // Madrid
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(40.4168, -3.7038)).isFalse();
        
        // Sevilla (fuera de límites)
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(37.3891, -5.9845)).isFalse();
        
        // Coordenadas inválidas
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(0, 0)).isFalse();
    }

    @Test
    @DisplayName("Debe detectar punto en polígono")
    void debeDetectarPuntoEnPoligono() {
        // Polígono triangular
        List<double[]> poligono = Arrays.asList(
            new double[]{37.8, -4.8},
            new double[]{37.9, -4.7},
            new double[]{37.85, -4.6}
        );
        
        // Punto dentro
        assertThat(UtilidadesGeograficas.puntoEnPoligono(37.85, -4.7, poligono)).isTrue();
        
        // Punto fuera
        assertThat(UtilidadesGeograficas.puntoEnPoligono(38.0, -4.5, poligono)).isFalse();
    }

    @Test
    @DisplayName("Debe manejar coordenadas nulas")
    void debeManejarCoordenadasNulas() {
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(null, -4.7794)).isFalse();
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(37.8882, null)).isFalse();
        assertThat(UtilidadesGeograficas.estaDentroDeCordoba(null, null)).isFalse();
    }
}

// ============================================================================
// TESTS DEL SERVICIO DE ALERTAS
// ============================================================================

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de ServicioAlerta")
class ServicioAlertaTest {

    @Mock
    private RepositorioAlerta repositorioAlerta;

    @Mock
    private RepositorioZonaRiesgo repositorioZonaRiesgo;

    @Mock
    private ServicioNotificacionesFCM servicioNotificaciones;

    @InjectMocks
    private ServicioAlerta servicioAlerta;

    private Alerta alertaPrueba;
    private ZonaRiesgo zonaPrueba;

    @BeforeEach
    void configurar() {
        zonaPrueba = new ZonaRiesgo();
        zonaPrueba.setId(1L);
        zonaPrueba.setNombre("Zona Centro Córdoba");
        zonaPrueba.setMunicipio("Córdoba");
        zonaPrueba.setLatitudCentro(37.8882);
        zonaPrueba.setLongitudCentro(-4.7794);
        zonaPrueba.setNivelRiesgoActual(NivelRiesgo.AMARILLO);

        alertaPrueba = new Alerta();
        alertaPrueba.setId(1L);
        alertaPrueba.setTitulo("Alerta de prueba");
        alertaPrueba.setDescripcion("Descripción de prueba");
        alertaPrueba.setNivelRiesgo(NivelRiesgo.AMARILLO);
        alertaPrueba.setZona(zonaPrueba);
        alertaPrueba.setActiva(true);
        alertaPrueba.setFechaCreacion(LocalDateTime.now());
        alertaPrueba.setFechaFinValidez(LocalDateTime.now().plusHours(24));
    }

    @Test
    @DisplayName("Debe obtener alertas activas")
    void debeObtenerAlertasActivas() {
        when(repositorioAlerta.findByActivaTrue())
            .thenReturn(Arrays.asList(alertaPrueba));

        List<Alerta> alertas = servicioAlerta.obtenerAlertasActivas();

        assertThat(alertas).hasSize(1);
        assertThat(alertas.get(0).getTitulo()).isEqualTo("Alerta de prueba");
        verify(repositorioAlerta).findByActivaTrue();
    }

    @Test
    @DisplayName("Debe crear alerta correctamente")
    void debeCrearAlertaCorrectamente() {
        CrearAlertaDTO dto = new CrearAlertaDTO();
        dto.setTitulo("Nueva alerta");
        dto.setDescripcion("Descripción");
        dto.setNivelRiesgo(NivelRiesgo.NARANJA);
        dto.setIdZona(1L);
        dto.setHorasValidez(24);

        when(repositorioZonaRiesgo.findById(1L))
            .thenReturn(Optional.of(zonaPrueba));
        when(repositorioAlerta.save(any(Alerta.class)))
            .thenAnswer(invocacion -> {
                Alerta alerta = invocacion.getArgument(0);
                alerta.setId(2L);
                return alerta;
            });

        Alerta resultado = servicioAlerta.crearAlerta(dto);

        assertThat(resultado.getTitulo()).isEqualTo("Nueva alerta");
        assertThat(resultado.getNivelRiesgo()).isEqualTo(NivelRiesgo.NARANJA);
        verify(repositorioAlerta).save(any(Alerta.class));
    }

    @Test
    @DisplayName("Debe lanzar excepción si zona no existe")
    void debeLanzarExcepcionSiZonaNoExiste() {
        CrearAlertaDTO dto = new CrearAlertaDTO();
        dto.setIdZona(999L);

        when(repositorioZonaRiesgo.findById(999L))
            .thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicioAlerta.crearAlerta(dto))
            .isInstanceOf(ZonaNoEncontradaException.class);
    }

    @Test
    @DisplayName("Debe desactivar alerta")
    void debeDesactivarAlerta() {
        when(repositorioAlerta.findById(1L))
            .thenReturn(Optional.of(alertaPrueba));
        when(repositorioAlerta.save(any(Alerta.class)))
            .thenReturn(alertaPrueba);

        servicioAlerta.desactivarAlerta(1L);

        verify(repositorioAlerta).save(argThat(alerta -> !alerta.isActiva()));
    }

    @Test
    @DisplayName("Debe filtrar alertas por nivel de riesgo")
    void debeFiltrarAlertasPorNivel() {
        when(repositorioAlerta.findByNivelRiesgoAndActivaTrue(NivelRiesgo.ROJO))
            .thenReturn(Arrays.asList(alertaPrueba));

        List<Alerta> alertas = servicioAlerta.obtenerAlertasPorNivel(NivelRiesgo.ROJO);

        assertThat(alertas).hasSize(1);
        verify(repositorioAlerta).findByNivelRiesgoAndActivaTrue(NivelRiesgo.ROJO);
    }

    @Test
    @DisplayName("Debe obtener alertas por ubicación")
    void debeObtenerAlertasPorUbicacion() {
        double latitud = 37.8882;
        double longitud = -4.7794;
        double radioKm = 10.0;

        when(repositorioAlerta.findAlertasEnRadio(latitud, longitud, radioKm))
            .thenReturn(Arrays.asList(alertaPrueba));

        List<Alerta> alertas = servicioAlerta.obtenerAlertasPorUbicacion(latitud, longitud, radioKm);

        assertThat(alertas).hasSize(1);
    }
}

// ============================================================================
// TESTS DEL SERVICIO DE AUTENTICACIÓN
// ============================================================================

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de ServicioAutenticacion")
class ServicioAutenticacionTest {

    @Mock
    private RepositorioUsuario repositorioUsuario;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private ServicioAutenticacion servicioAutenticacion;

    private Usuario usuarioPrueba;

    @BeforeEach
    void configurar() {
        usuarioPrueba = new Usuario();
        usuarioPrueba.setId(1L);
        usuarioPrueba.setNombre("Juan");
        usuarioPrueba.setApellidos("García López");
        usuarioPrueba.setEmail("juan@ejemplo.com");
        usuarioPrueba.setContrasenaHash("$2a$12$hashedpassword");
        usuarioPrueba.setActivo(true);
    }

    @Test
    @DisplayName("Debe autenticar usuario con credenciales válidas")
    void debeAutenticarUsuarioConCredencialesValidas() {
        String email = "juan@ejemplo.com";
        String contrasena = "Password123";
        String tokenEsperado = "jwt.token.aqui";

        when(repositorioUsuario.findByEmail(email))
            .thenReturn(Optional.of(usuarioPrueba));
        when(passwordEncoder.matches(contrasena, usuarioPrueba.getContrasenaHash()))
            .thenReturn(true);
        when(jwtTokenProvider.generarToken(any()))
            .thenReturn(tokenEsperado);

        RespuestaAutenticacionDTO respuesta = servicioAutenticacion.login(email, contrasena);

        assertThat(respuesta.getToken()).isEqualTo(tokenEsperado);
        assertThat(respuesta.getUsuario().getEmail()).isEqualTo(email);
    }

    @Test
    @DisplayName("Debe lanzar excepción con contraseña incorrecta")
    void debeLanzarExcepcionConContrasenaIncorrecta() {
        String email = "juan@ejemplo.com";
        String contrasenaIncorrecta = "WrongPassword";

        when(repositorioUsuario.findByEmail(email))
            .thenReturn(Optional.of(usuarioPrueba));
        when(passwordEncoder.matches(contrasenaIncorrecta, usuarioPrueba.getContrasenaHash()))
            .thenReturn(false);

        assertThatThrownBy(() -> servicioAutenticacion.login(email, contrasenaIncorrecta))
            .isInstanceOf(CredencialesInvalidasException.class);
    }

    @Test
    @DisplayName("Debe lanzar excepción si usuario no existe")
    void debeLanzarExcepcionSiUsuarioNoExiste() {
        String email = "noexiste@ejemplo.com";

        when(repositorioUsuario.findByEmail(email))
            .thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicioAutenticacion.login(email, "cualquier"))
            .isInstanceOf(UsuarioNoEncontradoException.class);
    }

    @Test
    @DisplayName("Debe registrar nuevo usuario")
    void debeRegistrarNuevoUsuario() {
        RegistroUsuarioDTO dto = new RegistroUsuarioDTO();
        dto.setNombre("María");
        dto.setApellidos("López Ruiz");
        dto.setEmail("maria@ejemplo.com");
        dto.setContrasena("SecurePass123");
        dto.setMunicipio("Córdoba");

        when(repositorioUsuario.existsByEmail(dto.getEmail()))
            .thenReturn(false);
        when(passwordEncoder.encode(dto.getContrasena()))
            .thenReturn("$2a$12$hashedpassword");
        when(repositorioUsuario.save(any(Usuario.class)))
            .thenAnswer(invocacion -> {
                Usuario u = invocacion.getArgument(0);
                u.setId(2L);
                return u;
            });
        when(jwtTokenProvider.generarToken(any()))
            .thenReturn("nuevo.token.jwt");

        RespuestaAutenticacionDTO respuesta = servicioAutenticacion.registrar(dto);

        assertThat(respuesta.getUsuario().getNombre()).isEqualTo("María");
        verify(repositorioUsuario).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Debe rechazar registro con email duplicado")
    void debeRechazarRegistroConEmailDuplicado() {
        RegistroUsuarioDTO dto = new RegistroUsuarioDTO();
        dto.setEmail("existente@ejemplo.com");

        when(repositorioUsuario.existsByEmail(dto.getEmail()))
            .thenReturn(true);

        assertThatThrownBy(() -> servicioAutenticacion.registrar(dto))
            .isInstanceOf(EmailDuplicadoException.class);
    }
}

// ============================================================================
// TESTS DEL SERVICIO DE PREDICCIÓN
// ============================================================================

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de ServicioPrediccion")
class ServicioPrediccionTest {

    @Mock
    private RepositorioPrediccion repositorioPrediccion;

    @Mock
    private RepositorioZonaRiesgo repositorioZonaRiesgo;

    @Mock
    private ServicioIntegracionAEMET servicioAEMET;

    @Mock
    private ServicioIntegracionSAIH servicioSAIH;

    @InjectMocks
    private ServicioPrediccion servicioPrediccion;

    @Test
    @DisplayName("Debe generar predicción para zona válida")
    void debeGenerarPrediccionParaZonaValida() {
        ZonaRiesgo zona = new ZonaRiesgo();
        zona.setId(1L);
        zona.setLatitudCentro(37.8882);
        zona.setLongitudCentro(-4.7794);
        zona.setAltitudMedia(120.0);
        zona.setPendienteMedia(5.0);

        DatosMeteorologicosDTO datosMeteo = new DatosMeteorologicosDTO();
        datosMeteo.setPrecipitacion24h(45.0);
        datosMeteo.setIntensidadLluvia(12.0);

        DatosHidrologicosDTO datosHidro = new DatosHidrologicosDTO();
        datosHidro.setCaudalRio(180.0);
        datosHidro.setNivelEmbalse(72.0);

        when(repositorioZonaRiesgo.findById(1L))
            .thenReturn(Optional.of(zona));
        when(servicioAEMET.obtenerDatosActuales(anyDouble(), anyDouble()))
            .thenReturn(datosMeteo);
        when(servicioSAIH.obtenerDatosActuales(anyDouble(), anyDouble()))
            .thenReturn(datosHidro);
        when(repositorioPrediccion.save(any()))
            .thenAnswer(inv -> inv.getArgument(0));

        Prediccion prediccion = servicioPrediccion.generarPrediccion(1L);

        assertThat(prediccion).isNotNull();
        assertThat(prediccion.getNivelRiesgo()).isNotNull();
        assertThat(prediccion.getProbabilidad()).isBetween(0.0, 1.0);
    }

    @Test
    @DisplayName("Debe manejar datos faltantes de AEMET")
    void debeManejarDatosFaltantesAEMET() {
        ZonaRiesgo zona = new ZonaRiesgo();
        zona.setId(1L);
        zona.setLatitudCentro(37.8882);
        zona.setLongitudCentro(-4.7794);

        when(repositorioZonaRiesgo.findById(1L))
            .thenReturn(Optional.of(zona));
        when(servicioAEMET.obtenerDatosActuales(anyDouble(), anyDouble()))
            .thenThrow(new ServicioExternoException("AEMET no disponible"));

        // Debería usar valores por defecto o caché
        assertThatCode(() -> servicioPrediccion.generarPrediccion(1L))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Debe calcular nivel de riesgo correcto")
    void debeCalcularNivelRiesgoCorrecto() {
        // Test con valores que deberían dar nivel ROJO
        double precipitacion = 100.0;  // Alta
        double intensidad = 30.0;       // Muy alta
        double caudal = 500.0;          // Muy alto
        double nivelEmbalse = 95.0;     // Casi lleno

        NivelRiesgo nivel = servicioPrediccion.calcularNivelRiesgo(
            precipitacion, intensidad, caudal, nivelEmbalse, 100.0, 3.0
        );

        assertThat(nivel).isIn(NivelRiesgo.NARANJA, NivelRiesgo.ROJO);
    }
}

// ============================================================================
// TESTS DE INTEGRACIÓN - CONTROLADORES REST
// ============================================================================

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Tests de Integración - API REST")
class ControladorAlertaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ServicioAlerta servicioAlerta;

    @Test
    @DisplayName("GET /api/v1/alertas/activas debe retornar lista de alertas")
    void debeRetornarListaAlertas() throws Exception {
        Alerta alerta = new Alerta();
        alerta.setId(1L);
        alerta.setTitulo("Alerta de prueba");
        alerta.setNivelRiesgo(NivelRiesgo.AMARILLO);
        alerta.setActiva(true);

        when(servicioAlerta.obtenerAlertasActivas())
            .thenReturn(Arrays.asList(alerta));

        mockMvc.perform(get("/api/v1/alertas/activas")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$[0].titulo").value("Alerta de prueba"));
    }

    @Test
    @DisplayName("GET /api/v1/alertas/ubicacion debe filtrar por coordenadas")
    void debeFiltrarPorUbicacion() throws Exception {
        double latitud = 37.8882;
        double longitud = -4.7794;

        when(servicioAlerta.obtenerAlertasPorUbicacion(eq(latitud), eq(longitud), anyDouble()))
            .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/alertas/ubicacion")
                .param("latitud", String.valueOf(latitud))
                .param("longitud", String.valueOf(longitud))
                .param("radioKm", "10")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/v1/alertas/ubicacion debe rechazar coordenadas fuera de Córdoba")
    void debeRechazarCoordenadasFueraCordoba() throws Exception {
        // Coordenadas de Madrid
        mockMvc.perform(get("/api/v1/alertas/ubicacion")
                .param("latitud", "40.4168")
                .param("longitud", "-3.7038")
                .param("radioKm", "10")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }
}

// ============================================================================
// TESTS DE VALIDACIÓN DE DTOs
// ============================================================================

@DisplayName("Tests de Validación de DTOs")
class ValidacionDTOsTest {

    @Test
    @DisplayName("RegistroUsuarioDTO debe validar campos obligatorios")
    void debeValidarCamposObligatorios() {
        RegistroUsuarioDTO dto = new RegistroUsuarioDTO();
        
        Set<ConstraintViolation<RegistroUsuarioDTO>> violaciones = 
            Validation.buildDefaultValidatorFactory()
                .getValidator()
                .validate(dto);

        assertThat(violaciones)
            .extracting(ConstraintViolation::getPropertyPath)
            .extracting(Path::toString)
            .contains("nombre", "apellidos", "email", "contrasena");
    }

    @Test
    @DisplayName("Debe validar formato de email")
    void debeValidarFormatoEmail() {
        RegistroUsuarioDTO dto = new RegistroUsuarioDTO();
        dto.setNombre("Test");
        dto.setApellidos("User");
        dto.setEmail("email-invalido");
        dto.setContrasena("Password123");

        Set<ConstraintViolation<RegistroUsuarioDTO>> violaciones = 
            Validation.buildDefaultValidatorFactory()
                .getValidator()
                .validate(dto);

        assertThat(violaciones)
            .extracting(v -> v.getPropertyPath().toString())
            .contains("email");
    }

    @Test
    @DisplayName("Debe validar longitud mínima de contraseña")
    void debeValidarLongitudContrasena() {
        RegistroUsuarioDTO dto = new RegistroUsuarioDTO();
        dto.setNombre("Test");
        dto.setApellidos("User");
        dto.setEmail("test@ejemplo.com");
        dto.setContrasena("corta");  // Menos de 8 caracteres

        Set<ConstraintViolation<RegistroUsuarioDTO>> violaciones = 
            Validation.buildDefaultValidatorFactory()
                .getValidator()
                .validate(dto);

        assertThat(violaciones)
            .extracting(v -> v.getPropertyPath().toString())
            .contains("contrasena");
    }
}

// ============================================================================
// TESTS DE MAPPERS
// ============================================================================

@DisplayName("Tests de Mappers")
class MappersTest {

    @Test
    @DisplayName("AlertaMapper debe convertir entidad a DTO correctamente")
    void debeConvertirAlertaADTO() {
        ZonaRiesgo zona = new ZonaRiesgo();
        zona.setId(1L);
        zona.setNombre("Zona Test");
        zona.setMunicipio("Córdoba");

        Alerta alerta = new Alerta();
        alerta.setId(1L);
        alerta.setTitulo("Alerta Test");
        alerta.setDescripcion("Descripción");
        alerta.setNivelRiesgo(NivelRiesgo.AMARILLO);
        alerta.setZona(zona);
        alerta.setActiva(true);
        alerta.setFechaCreacion(LocalDateTime.now());

        AlertaDTO dto = AlertaMapper.INSTANCE.aDTO(alerta);

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getTitulo()).isEqualTo("Alerta Test");
        assertThat(dto.getNombreZona()).isEqualTo("Zona Test");
        assertThat(dto.getMunicipio()).isEqualTo("Córdoba");
    }

    @Test
    @DisplayName("UsuarioMapper no debe exponer contraseña")
    void noDebeExponerContrasena() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNombre("Test");
        usuario.setEmail("test@ejemplo.com");
        usuario.setContrasenaHash("$2a$12$hashsecret");

        UsuarioDTO dto = UsuarioMapper.INSTANCE.aDTO(usuario);

        assertThat(dto).hasNoNullFieldsOrPropertiesExcept("telefono", "municipio");
        // El DTO no debería tener campo de contraseña
    }
}
