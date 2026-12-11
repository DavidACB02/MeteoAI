#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Predictor de producción de MeteoAI.

Cliente ligero invocado por el backend Spring Boot mediante ProcessBuilder.
Lee un JSON con las características desde stdin, ejecuta inferencia con el
modelo Random Forest serializado, y escribe el resultado en stdout en JSON.

Uso desde Java:
    echo '{"precipitacionAcumulada": 58.4, ...}' | python3 predictor_produccion.py

Autor: David Alberto Cruz Barranco
Centro: CES Lope de Vega - DAM 2025/2026
"""
import json
import os
import sys
import logging
from datetime import datetime
from pathlib import Path

import joblib
import numpy as np
import pandas as pd

# === Configuración ===
DIR_BASE = Path('/root/alertas-cordoba/python')
RUTA_MODELO = DIR_BASE / 'modelo_random_forest.pkl'
RUTA_ESCALADOR = DIR_BASE / 'escalador.pkl'
RUTA_LOG = DIR_BASE.parent / 'logs' / 'predictor_produccion.log'

# Niveles de riesgo (codificación interna)
NIVELES = {0: 'VERDE', 1: 'AMARILLO', 2: 'NARANJA', 3: 'ROJO'}

# Bounding box Córdoba
LAT_MIN, LAT_MAX = 37.0, 38.7
LON_MIN, LON_MAX = -5.6, -4.0

# Logging
logging.basicConfig(
    filename=str(RUTA_LOG),
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s',
)
logger = logging.getLogger(__name__)


def es_zona_cordoba(lat: float, lon: float) -> bool:
    """Comprueba que las coordenadas están dentro de Córdoba."""
    return LAT_MIN <= lat <= LAT_MAX and LON_MIN <= lon <= LON_MAX


def calcular_caracteristicas_derivadas(datos: dict) -> dict:
    """Genera las 7 características derivadas que espera el modelo."""
    precip = datos.get('precipitacionAcumulada', 0.0)
    caudal = datos.get('caudalRio', 0.0)
    embalse = datos.get('nivelEmbalse', 0.0)
    intensidad = datos.get('intensidadLluvia', 0.0)

    return {
        'ratio_precip_caudal': precip / (caudal + 1.0),
        'saturacion_embalse': embalse / 100.0,
        'intensidad_logaritmica': float(np.log1p(intensidad)),
        'precip_intensidad_compuesta': precip * intensidad / 10.0,
        'mes_seno': float(np.sin(2 * np.pi * datos.get('mes', 6) / 12)),
        'mes_coseno': float(np.cos(2 * np.pi * datos.get('mes', 6) / 12)),
        'es_temporada_lluvias': 1 if datos.get('mes', 6) in [10, 11, 12, 1, 2, 3] else 0,
    }


def cargar_modelo() -> tuple:
    """Carga el modelo y el escalador desde disco. Cachea entre llamadas."""
    if not RUTA_MODELO.exists() or not RUTA_ESCALADOR.exists():
        raise FileNotFoundError(
            f'No se encuentra el modelo en {RUTA_MODELO} o el escalador en {RUTA_ESCALADOR}'
        )

    modelo = joblib.load(RUTA_MODELO)
    escalador = joblib.load(RUTA_ESCALADOR)
    return modelo, escalador


def predecir(datos_entrada: dict) -> dict:
    """Ejecuta la predicción y devuelve el nivel de riesgo y la confianza."""
    # Validación geográfica
    lat = datos_entrada.get('latitud', 0)
    lon = datos_entrada.get('longitud', 0)
    if not es_zona_cordoba(lat, lon):
        return {
            'error': 'Coordenadas fuera del ámbito de Córdoba',
            'latitud': lat,
            'longitud': lon,
        }

    # Cargar modelo
    modelo, escalador = cargar_modelo()

    # Calcular características derivadas
    derivadas = calcular_caracteristicas_derivadas(datos_entrada)
    datos_completos = {**datos_entrada, **derivadas}

    # Construir DataFrame con el orden exacto de features
    columnas_esperadas = [
        'precipitacionAcumulada', 'intensidadLluvia', 'caudalRio',
        'nivelEmbalse', 'altitudZona', 'pendienteTerreno',
        'latitud', 'longitud', 'mes', 'estacion', 'eventosHistoricos',
        'ratio_precip_caudal', 'saturacion_embalse', 'intensidad_logaritmica',
        'precip_intensidad_compuesta', 'mes_seno', 'mes_coseno',
        'es_temporada_lluvias',
    ]

    fila = pd.DataFrame([{c: datos_completos.get(c, 0.0) for c in columnas_esperadas}])

    # Escalar
    fila_escalada = escalador.transform(fila)

    # Predecir
    nivel_idx = int(modelo.predict(fila_escalada)[0])
    probabilidades = modelo.predict_proba(fila_escalada)[0]
    confianza = float(probabilidades[nivel_idx])

    # Identificar factores principales (top 3 features importantes)
    importancias = modelo.feature_importances_
    top_3_idx = np.argsort(importancias)[-3:][::-1]
    factores = [columnas_esperadas[i] for i in top_3_idx]

    return {
        'nivelRiesgo': NIVELES[nivel_idx],
        'nivelIndice': nivel_idx,
        'probabilidad': confianza,
        'confianza': confianza,
        'distribucionProbabilidades': {
            NIVELES[i]: float(p) for i, p in enumerate(probabilidades)
        },
        'factoresPrincipales': factores,
        'fechaPrediccion': datetime.now().isoformat(),
        'modeloVersion': 'v1.2',
    }


def main():
    """Lee JSON de stdin y escribe resultado en stdout."""
    try:
        datos = json.load(sys.stdin)
        logger.info(f'Predicción solicitada para zona ({datos.get("latitud")}, {datos.get("longitud")})')

        resultado = predecir(datos)
        json.dump(resultado, sys.stdout, ensure_ascii=False)
        sys.stdout.write('\n')

        logger.info(f'Predicción OK: {resultado.get("nivelRiesgo")} con confianza {resultado.get("confianza", 0):.2%}')

    except json.JSONDecodeError as e:
        respuesta_error = {'error': f'JSON inválido: {e}'}
        json.dump(respuesta_error, sys.stdout)
        logger.error(f'Error JSON: {e}')
        sys.exit(1)

    except Exception as e:
        respuesta_error = {'error': f'Error de inferencia: {type(e).__name__}: {e}'}
        json.dump(respuesta_error, sys.stdout)
        logger.exception('Error en predicción')
        sys.exit(1)


if __name__ == '__main__':
    main()
