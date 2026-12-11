package es.cordoba.alertas;

import es.cordoba.alertas.modelo.entidad.Alerta;
import es.cordoba.alertas.modelo.entidad.Prediccion;
import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.modelo.entidad.ZonaRiesgo;
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import es.cordoba.alertas.modelo.enumeracion.TipoAlerta;
import es.cordoba.alertas.repositorio.RepositorioAlerta;
import es.cordoba.alertas.repositorio.RepositorioPrediccion;
import es.cordoba.alertas.repositorio.RepositorioZonaRiesgo;
import es.cordoba.alertas.servicio.ServicioAlerta;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Tests de integración del flujo completo de alertas en MeteoAI.
 *
 * Verifica:
 *  - Creación de alertas a partir de predicciones
 *  - Filtrado por nivel y zona
 *  - Vigencia y desactivación automática
 *  - Generación de mensajes contextualizados
 *
 * @author David Alberto Cruz Barranco
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Tests de integración - Flujo de alertas")
class AlertasIntegracionTest {

    @Autowired private ServicioAlerta servicioAlerta;
    @Autowired private RepositorioAlerta repoAlerta;
    @Autowired private RepositorioPrediccion repoPrediccion;
    @Autowired private RepositorioZonaRiesgo repoZona;

    private ZonaRiesgo zonaPalma;
    private ZonaRiesgo zonaCordoba;

    @BeforeEach
    void prepararEntorno() {
        repoAlerta.deleteAll();
        repoPrediccion.deleteAll();

        zonaPalma = ZonaRiesgo.builder()
                .nombreZona("Palma del Río")
                .municipio("Palma del Río")
                .latitudCentro(37.7012)
                .longitudCentro(-5.2752)
                .altitudMedia(56.0)
                .pendienteMedia(1.2)
                .activa(true)
                .build();

        zonaCordoba = ZonaRiesgo.builder()
                .nombreZona("Córdoba Capital")
                .municipio("Córdoba")
                .latitudCentro(37.8847)
                .longitudCentro(-4.7791)
                .altitudMedia(120.5)
                .pendienteMedia(2.3)
                .activa(true)
                .build();

        zonaPalma = repoZona.save(zonaPalma);
        zonaCordoba = repoZona.save(zonaCordoba);
    }

    @Test
    @DisplayName("Predicción ROJA debe generar alerta activa con título correcto")
    void prediccionRojaGeneraAlertaActiva() {
        // GIVEN
        Prediccion pred = crearPrediccion(zonaPalma, NivelRiesgo.ROJO, 0.94);

        // WHEN
        Alerta generada = servicioAlerta.generarDesdePrediccion(pred);

        // THEN
        assertThat(generada).isNotNull();
        assertThat(generada.getNivelRiesgo()).isEqualTo(NivelRiesgo.ROJO);
        assertThat(generada.getTipoAlerta()).isEqualTo(TipoAlerta.CRITICA);
        assertThat(generada.estaVigente()).isTrue();
        assertThat(generada.getTitulo()).contains("RIESGO");
        assertThat(generada.getTitulo()).contains("Palma del Río");
        assertThat(generada.getRecomendaciones()).isNotBlank();
    }

    @Test
    @DisplayName("Predicción VERDE NO genera alerta")
    void prediccionVerdeNoGeneraAlerta() {
        Prediccion pred = crearPrediccion(zonaCordoba, NivelRiesgo.VERDE, 0.88);

        Alerta resultado = servicioAlerta.generarDesdePrediccion(pred);

        assertThat(resultado).isNull();
        assertThat(repoAlerta.findAllByActivaTrue()).isEmpty();
    }

    @Test
    @DisplayName("Solo debe haber UNA alerta activa por zona en cada momento")
    void unaAlertaActivaPorZona() {
        // Dos predicciones consecutivas para la misma zona
        Prediccion p1 = crearPrediccion(zonaPalma, NivelRiesgo.AMARILLO, 0.71);
        servicioAlerta.generarDesdePrediccion(p1);

        Prediccion p2 = crearPrediccion(zonaPalma, NivelRiesgo.NARANJA, 0.84);
        servicioAlerta.generarDesdePrediccion(p2);

        List<Alerta> activas = repoAlerta.findByZonaIdAndActivaTrue(zonaPalma.getIdZona());
        assertThat(activas).hasSize(1);
        assertThat(activas.get(0).getNivelRiesgo()).isEqualTo(NivelRiesgo.NARANJA);
    }

    @Test
    @DisplayName("Filtrado por nivel mínimo")
    void filtradoPorNivelMinimo() {
        servicioAlerta.generarDesdePrediccion(
                crearPrediccion(zonaPalma, NivelRiesgo.AMARILLO, 0.7));
        servicioAlerta.generarDesdePrediccion(
                crearPrediccion(zonaCordoba, NivelRiesgo.NARANJA, 0.85));

        List<Alerta> conNaranjaOMas = servicioAlerta.obtenerActivasConNivelMinimo(NivelRiesgo.NARANJA);
        assertThat(conNaranjaOMas).hasSize(1);
        assertThat(conNaranjaOMas.get(0).getNivelRiesgo()).isEqualTo(NivelRiesgo.NARANJA);
    }

    @Test
    @DisplayName("Alerta caducada se marca como inactiva")
    void alertaCaducadaSeDesactiva() {
        Alerta a = Alerta.builder()
                .zona(zonaPalma)
                .nivelRiesgo(NivelRiesgo.AMARILLO)
                .tipoAlerta(TipoAlerta.PREVENTIVA)
                .titulo("Test caducidad")
                .mensaje("Test")
                .fechaEmision(LocalDateTime.now().minusDays(2))
                .fechaVigenciaHasta(LocalDateTime.now().minusDays(1))
                .activa(true)
                .build();
        a = repoAlerta.save(a);

        assertThat(a.estaVigente()).isFalse();
    }

    private Prediccion crearPrediccion(ZonaRiesgo zona, NivelRiesgo nivel, double prob) {
        return repoPrediccion.save(Prediccion.builder()
                .zona(zona)
                .nivelRiesgo(nivel)
                .probabilidad(prob)
                .confianza(prob)
                .fechaPrediccion(LocalDateTime.now())
                .build());
    }
}
