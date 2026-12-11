package es.cordoba.alertas.util;

import es.cordoba.alertas.excepcion.ValidacionExcepcion;

/**
 * Utilidades para cálculos geográficos y validaciones de ubicación.
 * 
 * Proporciona métodos para calcular distancias, validar coordenadas
 * y verificar que las ubicaciones estén dentro de la provincia de Córdoba.
 */
public class UtilidadesGeograficas {
    
    // Límites geográficos de la provincia de Córdoba
    public static final double LATITUD_MINIMA_CORDOBA = 37.0;
    public static final double LATITUD_MAXIMA_CORDOBA = 38.7;
    public static final double LONGITUD_MINIMA_CORDOBA = -5.6;
    public static final double LONGITUD_MAXIMA_CORDOBA = -4.0;
    
    // Radio medio de la Tierra en kilómetros
    private static final double RADIO_TIERRA_KM = 6371.0;
    
    /**
     * Calcula la distancia entre dos puntos geográficos usando la fórmula de Haversine.
     * 
     * @param lat1 Latitud del primer punto
     * @param lon1 Longitud del primer punto
     * @param lat2 Latitud del segundo punto
     * @param lon2 Longitud del segundo punto
     * @return Distancia en kilómetros
     */
    public static double calcularDistanciaKm(double lat1, double lon1, double lat2, double lon2) {
        // Convertir grados a radianes
        double lat1Rad = Math.toRadians(lat1);
        double lon1Rad = Math.toRadians(lon1);
        double lat2Rad = Math.toRadians(lat2);
        double lon2Rad = Math.toRadians(lon2);
        
        // Diferencias
        double dLat = lat2Rad - lat1Rad;
        double dLon = lon2Rad - lon1Rad;
        
        // Fórmula de Haversine
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.cos(lat1Rad) * Math.cos(lat2Rad) *
                   Math.sin(dLon / 2) * Math.sin(dLon / 2);
        
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        
        return RADIO_TIERRA_KM * c;
    }
    
    /**
     * Valida que una ubicación esté dentro de los límites de Córdoba.
     * 
     * @param latitud Latitud a validar
     * @param longitud Longitud a validar
     * @throws ValidacionExcepcion si la ubicación está fuera de Córdoba
     */
    public static void validarUbicacionCordoba(Double latitud, Double longitud) {
        if (latitud == null || longitud == null) {
            throw new ValidacionExcepcion("La latitud y longitud son obligatorias");
        }
        
        if (latitud < LATITUD_MINIMA_CORDOBA || latitud > LATITUD_MAXIMA_CORDOBA) {
            throw new ValidacionExcepcion(
                String.format("La latitud %.6f está fuera de los límites de Córdoba (%.1f - %.1f)",
                    latitud, LATITUD_MINIMA_CORDOBA, LATITUD_MAXIMA_CORDOBA)
            );
        }
        
        if (longitud < LONGITUD_MINIMA_CORDOBA || longitud > LONGITUD_MAXIMA_CORDOBA) {
            throw new ValidacionExcepcion(
                String.format("La longitud %.6f está fuera de los límites de Córdoba (%.1f - %.1f)",
                    longitud, LONGITUD_MINIMA_CORDOBA, LONGITUD_MAXIMA_CORDOBA)
            );
        }
    }
    
    /**
     * Verifica si una ubicación está dentro de Córdoba (sin lanzar excepción).
     * 
     * @param latitud Latitud a verificar
     * @param longitud Longitud a verificar
     * @return true si está dentro de Córdoba
     */
    public static boolean estaDentroDeCordoba(Double latitud, Double longitud) {
        if (latitud == null || longitud == null) {
            return false;
        }
        
        return latitud >= LATITUD_MINIMA_CORDOBA && latitud <= LATITUD_MAXIMA_CORDOBA &&
               longitud >= LONGITUD_MINIMA_CORDOBA && longitud <= LONGITUD_MAXIMA_CORDOBA;
    }
    
    /**
     * Calcula el punto medio entre dos ubicaciones.
     * 
     * @param lat1 Latitud del primer punto
     * @param lon1 Longitud del primer punto
     * @param lat2 Latitud del segundo punto
     * @param lon2 Longitud del segundo punto
     * @return Array con [latitud, longitud] del punto medio
     */
    public static double[] calcularPuntoMedio(double lat1, double lon1, double lat2, double lon2) {
        double dLon = Math.toRadians(lon2 - lon1);
        
        double lat1Rad = Math.toRadians(lat1);
        double lat2Rad = Math.toRadians(lat2);
        double lon1Rad = Math.toRadians(lon1);
        
        double Bx = Math.cos(lat2Rad) * Math.cos(dLon);
        double By = Math.cos(lat2Rad) * Math.sin(dLon);
        
        double latMedio = Math.atan2(
            Math.sin(lat1Rad) + Math.sin(lat2Rad),
            Math.sqrt((Math.cos(lat1Rad) + Bx) * (Math.cos(lat1Rad) + Bx) + By * By)
        );
        
        double lonMedio = lon1Rad + Math.atan2(By, Math.cos(lat1Rad) + Bx);
        
        return new double[] {
            Math.toDegrees(latMedio),
            Math.toDegrees(lonMedio)
        };
    }
    
    /**
     * Calcula el bearing (rumbo) desde un punto hacia otro.
     * 
     * @param lat1 Latitud del primer punto
     * @param lon1 Longitud del primer punto
     * @param lat2 Latitud del segundo punto
     * @param lon2 Longitud del segundo punto
     * @return Bearing en grados (0-360)
     */
    public static double calcularBearing(double lat1, double lon1, double lat2, double lon2) {
        double lat1Rad = Math.toRadians(lat1);
        double lat2Rad = Math.toRadians(lat2);
        double dLon = Math.toRadians(lon2 - lon1);
        
        double y = Math.sin(dLon) * Math.cos(lat2Rad);
        double x = Math.cos(lat1Rad) * Math.sin(lat2Rad) -
                   Math.sin(lat1Rad) * Math.cos(lat2Rad) * Math.cos(dLon);
        
        double bearing = Math.toDegrees(Math.atan2(y, x));
        
        return (bearing + 360) % 360;
    }
    
    /**
     * Verifica si un punto está dentro de un radio desde otro punto.
     * 
     * @param latCentro Latitud del centro
     * @param lonCentro Longitud del centro
     * @param latPunto Latitud del punto a verificar
     * @param lonPunto Longitud del punto a verificar
     * @param radioKm Radio en kilómetros
     * @return true si el punto está dentro del radio
     */
    public static boolean estaDentroDelRadio(double latCentro, double lonCentro,
                                             double latPunto, double lonPunto,
                                             double radioKm) {
        double distancia = calcularDistanciaKm(latCentro, lonCentro, latPunto, lonPunto);
        return distancia <= radioKm;
    }
    
    /**
     * Calcula el área aproximada de un rectángulo geográfico.
     * 
     * @param latMin Latitud mínima
     * @param latMax Latitud máxima
     * @param lonMin Longitud mínima
     * @param lonMax Longitud máxima
     * @return Área en kilómetros cuadrados
     */
    public static double calcularAreaRectangulo(double latMin, double latMax,
                                                double lonMin, double lonMax) {
        // Calcular distancia vertical
        double distanciaVertical = calcularDistanciaKm(latMin, lonMin, latMax, lonMin);
        
        // Calcular distancia horizontal en el punto medio
        double latMedia = (latMin + latMax) / 2;
        double distanciaHorizontal = calcularDistanciaKm(latMedia, lonMin, latMedia, lonMax);
        
        return distanciaVertical * distanciaHorizontal;
    }
    
    /**
     * Convierte metros a kilómetros.
     * 
     * @param metros Distancia en metros
     * @return Distancia en kilómetros
     */
    public static double metrosAKilometros(double metros) {
        return metros / 1000.0;
    }
    
    /**
     * Convierte kilómetros a metros.
     * 
     * @param kilometros Distancia en kilómetros
     * @return Distancia en metros
     */
    public static double kilometrosAMetros(double kilometros) {
        return kilometros * 1000.0;
    }
    
    /**
     * Obtiene el municipio de Córdoba más cercano a unas coordenadas.
     * (Implementación simplificada)
     * 
     * @param latitud Latitud
     * @param longitud Longitud
     * @return Nombre del municipio más cercano
     */
    public static String obtenerMunicipioCercano(double latitud, double longitud) {
        // Coordenadas aproximadas de los principales municipios
        double[][] municipios = {
            {37.8833, -4.7833, 0}, // Córdoba
            {37.7013, -5.2665, 1}, // Palma del Río
            {38.0258, -4.3847, 2}, // Montoro
            {37.8114, -5.1089, 3}, // Posadas
            {37.8892, -5.0189, 4}, // Almodóvar del Río
            {37.7089, -5.1253, 5}, // Fuente Palmera
            {37.8442, -5.2436, 6}, // Hornachuelos
            {38.0100, -4.3511, 7}, // Bujalance
            {37.9772, -4.5314, 8}  // Villafranca de Córdoba
        };
        
        String[] nombresMunicipios = {
            "Córdoba", "Palma del Río", "Montoro", "Posadas",
            "Almodóvar del Río", "Fuente Palmera", "Hornachuelos",
            "Bujalance", "Villafranca de Córdoba"
        };
        
        double distanciaMinima = Double.MAX_VALUE;
        int indiceMasCercano = 0;
        
        for (double[] municipio : municipios) {
            double distancia = calcularDistanciaKm(latitud, longitud, municipio[0], municipio[1]);
            if (distancia < distanciaMinima) {
                distanciaMinima = distancia;
                indiceMasCercano = (int) municipio[2];
            }
        }
        
        return nombresMunicipios[indiceMasCercano];
    }
    
    /**
     * Formatea coordenadas geográficas para visualización.
     * 
     * @param latitud Latitud
     * @param longitud Longitud
     * @return Cadena formateada "Lat: XX.XXXX, Lon: YY.YYYY"
     */
    public static String formatearCoordenadas(double latitud, double longitud) {
        return String.format("Lat: %.4f, Lon: %.4f", latitud, longitud);
    }
    
    /**
     * Obtiene las coordenadas del centro de Córdoba capital.
     * 
     * @return Array con [latitud, longitud]
     */
    public static double[] obtenerCentroCordoba() {
        return new double[] {37.8833, -4.7833};
    }
}
