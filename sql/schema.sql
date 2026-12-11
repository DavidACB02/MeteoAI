-- ============================================================================
-- SISTEMA DE ALERTAS TEMPRANAS DE INUNDACIONES - CÓRDOBA
-- Base de Datos MySQL
-- ============================================================================

DROP DATABASE IF EXISTS alertas_cordoba;
CREATE DATABASE alertas_cordoba CHARACTER SET utf8mb4 COLLATE utf8mb4_spanish_ci;
USE alertas_cordoba;

-- ----------------------------------------------------------------------------
-- TABLA: usuarios
-- Almacena información de los usuarios de la aplicación
-- ----------------------------------------------------------------------------
CREATE TABLE usuarios (
    id_usuario BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    apellidos VARCHAR(150) NOT NULL,
    email VARCHAR(150) UNIQUE NOT NULL,
    telefono VARCHAR(15),
    contrasena_hash VARCHAR(255) NOT NULL,
    latitud DECIMAL(10, 8),
    longitud DECIMAL(11, 8),
    municipio VARCHAR(100),
    token_fcm VARCHAR(255),
    notificaciones_activas BOOLEAN DEFAULT TRUE,
    ubicacion_compartida BOOLEAN DEFAULT FALSE,
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ultimo_acceso TIMESTAMP NULL,
    activo BOOLEAN DEFAULT TRUE,
    INDEX idx_email (email),
    INDEX idx_ubicacion (latitud, longitud),
    INDEX idx_municipio (municipio)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: zonas_riesgo
-- Define las zonas geográficas de riesgo en la provincia de Córdoba
-- ----------------------------------------------------------------------------
CREATE TABLE zonas_riesgo (
    id_zona INT AUTO_INCREMENT PRIMARY KEY,
    nombre_zona VARCHAR(150) NOT NULL,
    municipio VARCHAR(100) NOT NULL,
    tipo_zona ENUM('urbana', 'rural', 'ribera', 'embalse') NOT NULL,
    geometria_geojson TEXT NOT NULL,
    latitud_centro DECIMAL(10, 8) NOT NULL,
    longitud_centro DECIMAL(11, 8) NOT NULL,
    altitud_media DECIMAL(7, 2),
    pendiente_media DECIMAL(5, 2),
    superficie_km2 DECIMAL(8, 3),
    poblacion_estimada INT,
    nivel_riesgo_base ENUM('bajo', 'medio', 'alto', 'muy_alto') DEFAULT 'medio',
    cuenca_hidrografica VARCHAR(100) DEFAULT 'Guadalquivir',
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    activa BOOLEAN DEFAULT TRUE,
    INDEX idx_municipio (municipio),
    INDEX idx_ubicacion (latitud_centro, longitud_centro),
    INDEX idx_tipo (tipo_zona)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: estaciones_meteorologicas
-- Estaciones de AEMET en la provincia de Córdoba
-- ----------------------------------------------------------------------------
CREATE TABLE estaciones_meteorologicas (
    id_estacion VARCHAR(20) PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    municipio VARCHAR(100),
    latitud DECIMAL(10, 8) NOT NULL,
    longitud DECIMAL(11, 8) NOT NULL,
    altitud DECIMAL(7, 2),
    tipo_estacion ENUM('automatica', 'manual', 'pluviometro') DEFAULT 'automatica',
    activa BOOLEAN DEFAULT TRUE,
    fecha_instalacion DATE,
    INDEX idx_ubicacion (latitud, longitud)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: datos_meteorologicos
-- Datos meteorológicos obtenidos de AEMET
-- ----------------------------------------------------------------------------
CREATE TABLE datos_meteorologicos (
    id_dato BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_estacion VARCHAR(20) NOT NULL,
    fecha_hora TIMESTAMP NOT NULL,
    temperatura DECIMAL(4, 1),
    humedad DECIMAL(4, 1),
    precipitacion_mm DECIMAL(6, 2),
    precipitacion_acumulada_24h DECIMAL(7, 2),
    intensidad_lluvia DECIMAL(6, 2),
    presion_atmosferica DECIMAL(6, 1),
    velocidad_viento DECIMAL(5, 2),
    direccion_viento INT,
    visibilidad_km DECIMAL(5, 2),
    fecha_ingreso TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (id_estacion) REFERENCES estaciones_meteorologicas(id_estacion),
    INDEX idx_fecha (fecha_hora),
    INDEX idx_estacion_fecha (id_estacion, fecha_hora)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: estaciones_aforo
-- Estaciones de aforo del SAIH Guadalquivir
-- ----------------------------------------------------------------------------
CREATE TABLE estaciones_aforo (
    id_aforo VARCHAR(20) PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    tipo ENUM('rio', 'embalse', 'canal') NOT NULL,
    rio VARCHAR(100),
    municipio VARCHAR(100),
    latitud DECIMAL(10, 8) NOT NULL,
    longitud DECIMAL(11, 8) NOT NULL,
    caudal_alerta DECIMAL(10, 2),
    caudal_desbordamiento DECIMAL(10, 2),
    capacidad_embalse DECIMAL(12, 2),
    nivel_maximo DECIMAL(7, 2),
    activa BOOLEAN DEFAULT TRUE,
    INDEX idx_tipo (tipo),
    INDEX idx_municipio (municipio)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: datos_hidrologicos
-- Datos hidrológicos del SAIH Guadalquivir
-- ----------------------------------------------------------------------------
CREATE TABLE datos_hidrologicos (
    id_hidro BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_aforo VARCHAR(20) NOT NULL,
    fecha_hora TIMESTAMP NOT NULL,
    caudal_m3s DECIMAL(10, 2),
    nivel_agua_m DECIMAL(7, 2),
    volumen_embalse_hm3 DECIMAL(10, 2),
    porcentaje_llenado DECIMAL(5, 2),
    tendencia ENUM('subiendo', 'bajando', 'estable'),
    fecha_ingreso TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (id_aforo) REFERENCES estaciones_aforo(id_aforo),
    INDEX idx_fecha (fecha_hora),
    INDEX idx_aforo_fecha (id_aforo, fecha_hora)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: eventos_historicos
-- Registro de eventos de inundación históricos
-- ----------------------------------------------------------------------------
CREATE TABLE eventos_historicos (
    id_evento INT AUTO_INCREMENT PRIMARY KEY,
    fecha_evento DATE NOT NULL,
    municipio VARCHAR(100) NOT NULL,
    descripcion TEXT,
    gravedad ENUM('leve', 'moderada', 'grave', 'catastrofica') NOT NULL,
    precipitacion_mm DECIMAL(7, 2),
    caudal_maximo DECIMAL(10, 2),
    superficie_afectada_km2 DECIMAL(8, 3),
    danos_materiales DECIMAL(12, 2),
    victimas INT DEFAULT 0,
    evacuados INT DEFAULT 0,
    zonas_afectadas TEXT,
    fuente VARCHAR(150),
    documentado BOOLEAN DEFAULT TRUE,
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_fecha (fecha_evento),
    INDEX idx_municipio (municipio),
    INDEX idx_gravedad (gravedad)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: predicciones
-- Predicciones realizadas por el modelo de IA
-- ----------------------------------------------------------------------------
CREATE TABLE predicciones (
    id_prediccion BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_zona INT NOT NULL,
    fecha_prediccion TIMESTAMP NOT NULL,
    horizonte_horas INT NOT NULL,
    nivel_riesgo ENUM('verde', 'amarillo', 'naranja', 'rojo') NOT NULL,
    probabilidad DECIMAL(5, 2) NOT NULL,
    precipitacion_prevista DECIMAL(7, 2),
    caudal_estimado DECIMAL(10, 2),
    factores_principales TEXT,
    confianza_modelo DECIMAL(5, 2),
    version_modelo VARCHAR(20),
    fecha_calculo TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    validada BOOLEAN DEFAULT FALSE,
    resultado_real ENUM('verde', 'amarillo', 'naranja', 'rojo'),
    FOREIGN KEY (id_zona) REFERENCES zonas_riesgo(id_zona),
    INDEX idx_zona_fecha (id_zona, fecha_prediccion),
    INDEX idx_nivel (nivel_riesgo),
    INDEX idx_fecha (fecha_prediccion)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: alertas
-- Alertas generadas y enviadas a los usuarios
-- ----------------------------------------------------------------------------
CREATE TABLE alertas (
    id_alerta BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_zona INT NOT NULL,
    id_prediccion BIGINT,
    tipo_alerta ENUM('preventiva', 'activa', 'critica') NOT NULL,
    nivel_riesgo ENUM('verde', 'amarillo', 'naranja', 'rojo') NOT NULL,
    titulo VARCHAR(200) NOT NULL,
    mensaje TEXT NOT NULL,
    recomendaciones TEXT,
    fecha_emision TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    fecha_inicio_validez TIMESTAMP NOT NULL,
    fecha_fin_validez TIMESTAMP NOT NULL,
    activa BOOLEAN DEFAULT TRUE,
    usuarios_notificados INT DEFAULT 0,
    confirmaciones_lectura INT DEFAULT 0,
    FOREIGN KEY (id_zona) REFERENCES zonas_riesgo(id_zona),
    FOREIGN KEY (id_prediccion) REFERENCES predicciones(id_prediccion),
    INDEX idx_zona (id_zona),
    INDEX idx_fecha_emision (fecha_emision),
    INDEX idx_activa (activa),
    INDEX idx_nivel (nivel_riesgo)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: notificaciones_enviadas
-- Registro de notificaciones push enviadas
-- ----------------------------------------------------------------------------
CREATE TABLE notificaciones_enviadas (
    id_notificacion BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_alerta BIGINT NOT NULL,
    id_usuario BIGINT NOT NULL,
    fecha_envio TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    estado_envio ENUM('enviada', 'fallida', 'pendiente') NOT NULL,
    leida BOOLEAN DEFAULT FALSE,
    fecha_lectura TIMESTAMP NULL,
    dispositivo VARCHAR(50),
    FOREIGN KEY (id_alerta) REFERENCES alertas(id_alerta),
    FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario),
    INDEX idx_usuario (id_usuario),
    INDEX idx_alerta (id_alerta),
    INDEX idx_fecha (fecha_envio)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: configuracion_sistema
-- Parámetros de configuración del sistema
-- ----------------------------------------------------------------------------
CREATE TABLE configuracion_sistema (
    id_config INT AUTO_INCREMENT PRIMARY KEY,
    parametro VARCHAR(100) UNIQUE NOT NULL,
    valor VARCHAR(255) NOT NULL,
    descripcion TEXT,
    tipo_dato ENUM('string', 'int', 'float', 'boolean') DEFAULT 'string',
    fecha_modificacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    modificado_por VARCHAR(100)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- TABLA: logs_sistema
-- Registro de eventos del sistema
-- ----------------------------------------------------------------------------
CREATE TABLE logs_sistema (
    id_log BIGINT AUTO_INCREMENT PRIMARY KEY,
    fecha_hora TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    nivel ENUM('INFO', 'WARNING', 'ERROR', 'CRITICAL') NOT NULL,
    componente VARCHAR(50) NOT NULL,
    mensaje TEXT NOT NULL,
    detalles JSON,
    ip_origen VARCHAR(45),
    usuario VARCHAR(100),
    INDEX idx_fecha (fecha_hora),
    INDEX idx_nivel (nivel),
    INDEX idx_componente (componente)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- DATOS INICIALES: Estaciones Meteorológicas AEMET en Córdoba
-- ----------------------------------------------------------------------------
INSERT INTO estaciones_meteorologicas (id_estacion, nombre, municipio, latitud, longitud, altitud, tipo_estacion) VALUES
('5402', 'Córdoba Aeropuerto', 'Córdoba', 37.8419, -4.8489, 90, 'automatica'),
('5406', 'Palma del Río', 'Palma del Río', 37.7013, -5.2665, 50, 'automatica'),
('5401', 'Montoro', 'Montoro', 38.0258, -4.3847, 185, 'automatica'),
('5403', 'Posadas', 'Posadas', 37.8114, -5.1089, 75, 'automatica'),
('5404', 'Hornachuelos', 'Hornachuelos', 37.8442, -5.2436, 180, 'automatica'),
('5405', 'Fuente Palmera', 'Fuente Palmera', 37.7089, -5.1253, 65, 'automatica');

-- ----------------------------------------------------------------------------
-- DATOS INICIALES: Estaciones de Aforo SAIH Guadalquivir
-- ----------------------------------------------------------------------------
INSERT INTO estaciones_aforo (id_aforo, nombre, tipo, rio, municipio, latitud, longitud, caudal_alerta, caudal_desbordamiento) VALUES
('A001', 'Córdoba - Puente Romano', 'rio', 'Guadalquivir', 'Córdoba', 37.8772, -4.7794, 800, 1200),
('A002', 'Palma del Río', 'rio', 'Guadalquivir', 'Palma del Río', 37.6976, -5.2839, 1200, 1800),
('A003', 'Montoro', 'rio', 'Guadalquivir', 'Montoro', 38.0193, -4.3856, 600, 900),
('A004', 'Posadas', 'rio', 'Guadalquivir', 'Posadas', 37.8053, -5.1142, 700, 1000),
('E001', 'Embalse del Guadalmellato', 'embalse', 'Guadalmellato', 'Córdoba', 38.0567, -4.7833, NULL, NULL),
('E002', 'Embalse de San Rafael de Navallana', 'embalse', 'Guadalmellato', 'Córdoba', 38.1247, -4.7456, NULL, NULL);

-- ----------------------------------------------------------------------------
-- DATOS INICIALES: Zonas de Riesgo
-- ----------------------------------------------------------------------------
INSERT INTO zonas_riesgo (nombre_zona, municipio, tipo_zona, geometria_geojson, latitud_centro, longitud_centro, altitud_media, pendiente_media, superficie_km2, poblacion_estimada, nivel_riesgo_base) VALUES
('Vega del Guadalquivir - Córdoba Capital', 'Córdoba', 'urbana', '{"type":"Polygon","coordinates":[[[-4.79,37.87],[-4.77,37.87],[-4.77,37.88],[-4.79,37.88],[-4.79,37.87]]]}', 37.8772, -4.7794, 105, 2.5, 8.5, 85000, 'alto'),
('Ribera de Palma del Río', 'Palma del Río', 'ribera', '{"type":"Polygon","coordinates":[[[-5.29,37.69],[-5.27,37.69],[-5.27,37.71],[-5.29,37.71],[-5.29,37.69]]]}', 37.7013, -5.2665, 55, 1.8, 12.3, 22000, 'muy_alto'),
('Zona Montoro Alto', 'Montoro', 'urbana', '{"type":"Polygon","coordinates":[[[-4.39,38.02],[-4.37,38.02],[-4.37,38.03],[-4.39,38.03],[-4.39,38.02]]]}', 38.0258, -4.3847, 195, 8.5, 5.2, 9500, 'medio'),
('Posadas - Margen Derecha', 'Posadas', 'ribera', '{"type":"Polygon","coordinates":[[[-5.12,37.80],[-5.10,37.80],[-5.10,37.82],[-5.12,37.82],[-5.12,37.80]]]}', 37.8114, -5.1089, 80, 3.2, 6.8, 7200, 'alto'),
('Almodóvar del Río', 'Almodóvar del Río', 'rural', '{"type":"Polygon","coordinates":[[[-5.03,37.88],[-5.01,37.88],[-5.01,37.90],[-5.03,37.90],[-5.03,37.88]]]}', 37.8892, -5.0189, 125, 5.5, 4.3, 8100, 'medio'),
('Fuente Palmera - Vega', 'Fuente Palmera', 'rural', '{"type":"Polygon","coordinates":[[[-5.13,37.70],[-5.11,37.70],[-5.11,37.72],[-5.13,37.72],[-5.13,37.70]]]}', 37.7089, -5.1253, 70, 2.1, 9.5, 11000, 'alto');

-- ----------------------------------------------------------------------------
-- DATOS INICIALES: Eventos Históricos de Inundaciones en Córdoba
-- ----------------------------------------------------------------------------
INSERT INTO eventos_historicos (fecha_evento, municipio, descripcion, gravedad, precipitacion_mm, caudal_maximo, superficie_afectada_km2, danos_materiales, victimas, evacuados, zonas_afectadas) VALUES
('2010-12-07', 'Córdoba', 'Desbordamiento del Guadalquivir tras lluvias torrenciales. Anegación de la Vega y zona del Arenal.', 'grave', 185.5, 1450, 15.2, 12500000, 0, 250, 'Vega, Arenal, Ciudad Jardín'),
('2013-03-15', 'Palma del Río', 'Inundación severa por crecida del río. Evacuación preventiva de barrios ribereños.', 'grave', 220.3, 1890, 22.5, 18000000, 0, 420, 'Barrio Bajo, Ribera del Genil'),
('1996-11-05', 'Córdoba', 'Gran inundación. Desbordamiento histórico del Guadalquivir.', 'catastrofica', 315.8, 2150, 28.7, 45000000, 2, 1200, 'Toda la vega del Guadalquivir'),
('2018-02-28', 'Montoro', 'Crecida rápida por lluvias persistentes. Daños en cultivos y vías.', 'moderada', 145.2, 750, 8.3, 3200000, 0, 85, 'Zona baja, Margen izquierda'),
('2019-12-18', 'Posadas', 'Desbordamiento puntual del Guadalquivir. Afectación a viviendas cercanas al cauce.', 'moderada', 165.0, 1050, 6.5, 4500000, 0, 120, 'Ribera, Camino del Río'),
('2021-09-10', 'Palma del Río', 'Lluvias torrenciales. Inundaciones urbanas y rurales.', 'grave', 198.7, 1650, 18.9, 9800000, 0, 310, 'Centro urbano, Vega');

-- ----------------------------------------------------------------------------
-- DATOS INICIALES: Configuración del Sistema
-- ----------------------------------------------------------------------------
INSERT INTO configuracion_sistema (parametro, valor, descripcion, tipo_dato) VALUES
('umbral_riesgo_amarillo', '0.40', 'Probabilidad mínima para alerta amarilla', 'float'),
('umbral_riesgo_naranja', '0.65', 'Probabilidad mínima para alerta naranja', 'float'),
('umbral_riesgo_rojo', '0.85', 'Probabilidad mínima para alerta roja', 'float'),
('intervalo_prediccion_horas', '6', 'Intervalo de actualización de predicciones', 'int'),
('horizonte_prediccion_horas', '72', 'Horizonte temporal de predicción', 'int'),
('version_modelo_ia', '1.0.3', 'Versión actual del modelo de IA', 'string'),
('frecuencia_api_aemet_min', '60', 'Frecuencia de consulta API AEMET en minutos', 'int'),
('frecuencia_api_saih_min', '30', 'Frecuencia de consulta API SAIH en minutos', 'int'),
('radio_notificacion_km', '5', 'Radio de notificación en kilómetros', 'int'),
('max_intentos_notificacion', '3', 'Número máximo de intentos de envío de notificación', 'int'),
('tiempo_cache_prediccion_min', '30', 'Tiempo de caché de predicciones en minutos', 'int'),
('activar_notificaciones_nocturnas', 'false', 'Permitir notificaciones entre 23:00 y 7:00', 'boolean');

-- ----------------------------------------------------------------------------
-- VISTAS ÚTILES
-- ----------------------------------------------------------------------------

-- Vista: Alertas activas con información de zona
CREATE VIEW v_alertas_activas AS
SELECT 
    a.id_alerta,
    a.tipo_alerta,
    a.nivel_riesgo,
    a.titulo,
    a.mensaje,
    a.fecha_emision,
    a.fecha_inicio_validez,
    a.fecha_fin_validez,
    z.nombre_zona,
    z.municipio,
    z.latitud_centro,
    z.longitud_centro,
    p.probabilidad,
    p.confianza_modelo
FROM alertas a
INNER JOIN zonas_riesgo z ON a.id_zona = z.id_zona
LEFT JOIN predicciones p ON a.id_prediccion = p.id_prediccion
WHERE a.activa = TRUE 
  AND a.fecha_fin_validez > NOW();

-- Vista: Resumen meteorológico últimas 24 horas
CREATE VIEW v_resumen_meteorologico_24h AS
SELECT 
    e.nombre AS estacion,
    e.municipio,
    MAX(d.temperatura) AS temp_maxima,
    MIN(d.temperatura) AS temp_minima,
    AVG(d.humedad) AS humedad_media,
    SUM(d.precipitacion_mm) AS precipitacion_total,
    MAX(d.intensidad_lluvia) AS intensidad_maxima
FROM datos_meteorologicos d
INNER JOIN estaciones_meteorologicas e ON d.id_estacion = e.id_estacion
WHERE d.fecha_hora >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
GROUP BY e.id_estacion, e.nombre, e.municipio;

-- Vista: Estado actual de cauces
CREATE VIEW v_estado_cauces AS
SELECT 
    ea.nombre,
    ea.tipo,
    ea.municipio,
    dh.caudal_m3s,
    dh.nivel_agua_m,
    dh.tendencia,
    ea.caudal_alerta,
    ea.caudal_desbordamiento,
    CASE 
        WHEN dh.caudal_m3s >= ea.caudal_desbordamiento THEN 'CRÍTICO'
        WHEN dh.caudal_m3s >= ea.caudal_alerta THEN 'ALERTA'
        WHEN dh.caudal_m3s >= ea.caudal_alerta * 0.7 THEN 'VIGILANCIA'
        ELSE 'NORMAL'
    END AS estado,
    dh.fecha_hora
FROM estaciones_aforo ea
INNER JOIN (
    SELECT id_aforo, caudal_m3s, nivel_agua_m, tendencia, fecha_hora,
           ROW_NUMBER() OVER (PARTITION BY id_aforo ORDER BY fecha_hora DESC) AS rn
    FROM datos_hidrologicos
) dh ON ea.id_aforo = dh.id_aforo AND dh.rn = 1
WHERE ea.tipo = 'rio';

-- ----------------------------------------------------------------------------
-- PROCEDIMIENTOS ALMACENADOS
-- ----------------------------------------------------------------------------

DELIMITER //

-- Procedimiento: Obtener zonas en riesgo para un usuario
CREATE PROCEDURE sp_obtener_zonas_riesgo_usuario(
    IN p_latitud DECIMAL(10,8),
    IN p_longitud DECIMAL(11,8),
    IN p_radio_km INT
)
BEGIN
    SELECT 
        z.id_zona,
        z.nombre_zona,
        z.municipio,
        z.nivel_riesgo_base,
        z.latitud_centro,
        z.longitud_centro,
        z.geometria_geojson,
        (6371 * acos(cos(radians(p_latitud)) * cos(radians(z.latitud_centro)) * 
         cos(radians(z.longitud_centro) - radians(p_longitud)) + 
         sin(radians(p_latitud)) * sin(radians(z.latitud_centro)))) AS distancia_km,
        p.nivel_riesgo AS riesgo_actual,
        p.probabilidad,
        a.titulo AS alerta_activa
    FROM zonas_riesgo z
    LEFT JOIN (
        SELECT id_zona, nivel_riesgo, probabilidad,
               ROW_NUMBER() OVER (PARTITION BY id_zona ORDER BY fecha_prediccion DESC) AS rn
        FROM predicciones
        WHERE fecha_prediccion >= DATE_SUB(NOW(), INTERVAL 1 HOUR)
    ) p ON z.id_zona = p.id_zona AND p.rn = 1
    LEFT JOIN alertas a ON z.id_zona = a.id_zona AND a.activa = TRUE
    WHERE z.activa = TRUE
    HAVING distancia_km <= p_radio_km
    ORDER BY distancia_km;
END //

-- Procedimiento: Registrar predicción
CREATE PROCEDURE sp_registrar_prediccion(
    IN p_id_zona INT,
    IN p_horizonte_horas INT,
    IN p_nivel_riesgo VARCHAR(20),
    IN p_probabilidad DECIMAL(5,2),
    IN p_precipitacion_prevista DECIMAL(7,2),
    IN p_caudal_estimado DECIMAL(10,2),
    IN p_factores TEXT,
    IN p_confianza DECIMAL(5,2),
    IN p_version_modelo VARCHAR(20)
)
BEGIN
    INSERT INTO predicciones (
        id_zona, fecha_prediccion, horizonte_horas, nivel_riesgo,
        probabilidad, precipitacion_prevista, caudal_estimado,
        factores_principales, confianza_modelo, version_modelo
    ) VALUES (
        p_id_zona, NOW(), p_horizonte_horas, p_nivel_riesgo,
        p_probabilidad, p_precipitacion_prevista, p_caudal_estimado,
        p_factores, p_confianza, p_version_modelo
    );
    
    SELECT LAST_INSERT_ID() AS id_prediccion;
END //

-- Procedimiento: Crear alerta
CREATE PROCEDURE sp_crear_alerta(
    IN p_id_zona INT,
    IN p_id_prediccion BIGINT,
    IN p_tipo_alerta VARCHAR(20),
    IN p_nivel_riesgo VARCHAR(20),
    IN p_titulo VARCHAR(200),
    IN p_mensaje TEXT,
    IN p_recomendaciones TEXT,
    IN p_horas_validez INT
)
BEGIN
    DECLARE v_id_alerta BIGINT;
    
    INSERT INTO alertas (
        id_zona, id_prediccion, tipo_alerta, nivel_riesgo,
        titulo, mensaje, recomendaciones,
        fecha_inicio_validez, fecha_fin_validez
    ) VALUES (
        p_id_zona, p_id_prediccion, p_tipo_alerta, p_nivel_riesgo,
        p_titulo, p_mensaje, p_recomendaciones,
        NOW(), DATE_ADD(NOW(), INTERVAL p_horas_validez HOUR)
    );
    
    SET v_id_alerta = LAST_INSERT_ID();
    
    -- Registrar log
    INSERT INTO logs_sistema (nivel, componente, mensaje, detalles)
    VALUES ('INFO', 'ALERTAS', 'Nueva alerta creada', 
            JSON_OBJECT('id_alerta', v_id_alerta, 'nivel_riesgo', p_nivel_riesgo));
    
    SELECT v_id_alerta AS id_alerta;
END //

DELIMITER ;

-- ----------------------------------------------------------------------------
-- ÍNDICES ADICIONALES PARA OPTIMIZACIÓN
-- ----------------------------------------------------------------------------
CREATE INDEX idx_predicciones_recientes ON predicciones(fecha_prediccion DESC);
CREATE INDEX idx_datos_meteo_recientes ON datos_meteorologicos(fecha_hora DESC);
CREATE INDEX idx_datos_hidro_recientes ON datos_hidrologicos(fecha_hora DESC);

-- ============================================================================
-- FIN DEL SCRIPT
-- ============================================================================
