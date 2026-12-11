package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define los niveles de riesgo de inundación según
 * el sistema de protección civil español.
 */
public enum NivelRiesgo {
    /**
     * Sin riesgo o riesgo mínimo.
     * No se requieren acciones preventivas.
     */
    VERDE("Sin riesgo", "#4CAF50", 0),
    
    /**
     * Riesgo bajo - Situación de vigilancia.
     * Se recomienda estar atento a la evolución.
     */
    AMARILLO("Riesgo bajo", "#FFC107", 1),
    
    /**
     * Riesgo importante - Situación de alerta.
     * Se requieren medidas preventivas.
     */
    NARANJA("Riesgo importante", "#FF9800", 2),
    
    /**
     * Riesgo extremo - Situación crítica.
     * Se requieren medidas urgentes de protección.
     */
    ROJO("Riesgo extremo", "#F44336", 3);
    
    private final String descripcion;
    private final String codigoColor;
    private final int nivelNumerico;
    
    NivelRiesgo(String descripcion, String codigoColor, int nivelNumerico) {
        this.descripcion = descripcion;
        this.codigoColor = codigoColor;
        this.nivelNumerico = nivelNumerico;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    public String getCodigoColor() {
        return codigoColor;
    }
    
    public int getNivelNumerico() {
        return nivelNumerico;
    }
    
    /**
     * Convierte un nivel numérico a enumeración.
     * 
     * @param nivel Nivel numérico (0-3)
     * @return Nivel de riesgo correspondiente
     */
    public static NivelRiesgo desdeNumero(int nivel) {
        return switch (nivel) {
            case 0 -> VERDE;
            case 1 -> AMARILLO;
            case 2 -> NARANJA;
            case 3 -> ROJO;
            default -> throw new IllegalArgumentException("Nivel de riesgo inválido: " + nivel);
        };
    }
    
    /**
     * Obtiene el nivel de riesgo basado en probabilidad.
     * 
     * @param probabilidad Probabilidad entre 0 y 1
     * @param umbralAmarillo Umbral para amarillo
     * @param umbralNaranja Umbral para naranja
     * @param umbralRojo Umbral para rojo
     * @return Nivel de riesgo correspondiente
     */
    public static NivelRiesgo desdeProbabilidad(double probabilidad, 
                                                 double umbralAmarillo,
                                                 double umbralNaranja, 
                                                 double umbralRojo) {
        if (probabilidad >= umbralRojo) {
            return ROJO;
        } else if (probabilidad >= umbralNaranja) {
            return NARANJA;
        } else if (probabilidad >= umbralAmarillo) {
            return AMARILLO;
        }
        return VERDE;
    }
}


package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define el nivel de riesgo base de una zona
 * basado en su historial de inundaciones.
 */
public enum NivelRiesgoBase {
    /**
     * Zona con bajo historial de inundaciones.
     */
    BAJO("Bajo riesgo histórico"),
    
    /**
     * Zona con historial moderado de inundaciones.
     */
    MEDIO("Riesgo histórico medio"),
    
    /**
     * Zona con alto historial de inundaciones.
     */
    ALTO("Alto riesgo histórico"),
    
    /**
     * Zona con historial crítico de inundaciones graves.
     */
    MUY_ALTO("Riesgo histórico muy alto");
    
    private final String descripcion;
    
    NivelRiesgoBase(String descripcion) {
        this.descripcion = descripcion;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
}


package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define los tipos de zona geográfica.
 */
public enum TipoZona {
    /**
     * Zona urbana con edificaciones e infraestructuras.
     */
    URBANA("Zona urbana", 1.3),
    
    /**
     * Zona rural con cultivos y vegetación.
     */
    RURAL("Zona rural", 1.0),
    
    /**
     * Zona de ribera junto a cauces fluviales.
     */
    RIBERA("Zona de ribera", 1.5),
    
    /**
     * Zona cercana a embalses y presas.
     */
    EMBALSE("Zona de embalse", 1.2);
    
    private final String descripcion;
    private final double factorRiesgo;
    
    TipoZona(String descripcion, double factorRiesgo) {
        this.descripcion = descripcion;
        this.factorRiesgo = factorRiesgo;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    public double getFactorRiesgo() {
        return factorRiesgo;
    }
}


package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define los tipos de alerta que pueden emitirse.
 */
public enum TipoAlerta {
    /**
     * Alerta preventiva - Situación que podría evolucionar a riesgo.
     * Se emite con 24-48 horas de antelación.
     */
    PREVENTIVA("Alerta preventiva", 48),
    
    /**
     * Alerta activa - Situación de riesgo en desarrollo.
     * Se emite con 12-24 horas de antelación.
     */
    ACTIVA("Alerta activa", 24),
    
    /**
     * Alerta crítica - Situación de riesgo inminente o en curso.
     * Requiere acción inmediata.
     */
    CRITICA("Alerta crítica", 12);
    
    private final String descripcion;
    private final int horasValidezDefecto;
    
    TipoAlerta(String descripcion, int horasValidezDefecto) {
        this.descripcion = descripcion;
        this.horasValidezDefecto = horasValidezDefecto;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    public int getHorasValidezDefecto() {
        return horasValidezDefecto;
    }
    
    /**
     * Determina el tipo de alerta según el horizonte temporal y nivel de riesgo.
     * 
     * @param horasHastaEvento Horas hasta el evento previsto
     * @param nivelRiesgo Nivel de riesgo predicho
     * @return Tipo de alerta apropiado
     */
    public static TipoAlerta determinarTipo(int horasHastaEvento, NivelRiesgo nivelRiesgo) {
        if (nivelRiesgo == NivelRiesgo.ROJO || horasHastaEvento <= 12) {
            return CRITICA;
        } else if (nivelRiesgo == NivelRiesgo.NARANJA || horasHastaEvento <= 24) {
            return ACTIVA;
        }
        return PREVENTIVA;
    }
}


package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define las estaciones del año.
 */
public enum Estacion {
    /**
     * Invierno (diciembre, enero, febrero).
     * Período de mayor riesgo de inundaciones en Córdoba.
     */
    INVIERNO("Invierno", 1.4),
    
    /**
     * Primavera (marzo, abril, mayo).
     * Período de riesgo moderado.
     */
    PRIMAVERA("Primavera", 1.1),
    
    /**
     * Verano (junio, julio, agosto).
     * Período de menor riesgo pero con posibles tormentas.
     */
    VERANO("Verano", 0.8),
    
    /**
     * Otoño (septiembre, octubre, noviembre).
     * Período de riesgo alto por lluvias de otoño.
     */
    OTONO("Otoño", 1.3);
    
    private final String nombre;
    private final double factorRiesgo;
    
    Estacion(String nombre, double factorRiesgo) {
        this.nombre = nombre;
        this.factorRiesgo = factorRiesgo;
    }
    
    public String getNombre() {
        return nombre;
    }
    
    public double getFactorRiesgo() {
        return factorRiesgo;
    }
    
    /**
     * Obtiene la estación del año según el mes.
     * 
     * @param mes Mes del año (1-12)
     * @return Estación correspondiente
     */
    public static Estacion desdeMes(int mes) {
        return switch (mes) {
            case 12, 1, 2 -> INVIERNO;
            case 3, 4, 5 -> PRIMAVERA;
            case 6, 7, 8 -> VERANO;
            case 9, 10, 11 -> OTONO;
            default -> throw new IllegalArgumentException("Mes inválido: " + mes);
        };
    }
}


package es.cordoba.alertas.modelo.enumeracion;

/**
 * Enumeración que define la tendencia de los datos hidrológicos.
 */
public enum TendenciaHidrologica {
    /**
     * El nivel o caudal está subiendo.
     */
    SUBIENDO("Subiendo", 1.2),
    
    /**
     * El nivel o caudal está bajando.
     */
    BAJANDO("Bajando", 0.8),
    
    /**
     * El nivel o caudal se mantiene estable.
     */
    ESTABLE("Estable", 1.0);
    
    private final String descripcion;
    private final double factorRiesgo;
    
    TendenciaHidrologica(String descripcion, double factorRiesgo) {
        this.descripcion = descripcion;
        this.factorRiesgo = factorRiesgo;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    public double getFactorRiesgo() {
        return factorRiesgo;
    }
}
