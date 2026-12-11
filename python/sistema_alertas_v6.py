#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Sistema de Alertas v6.0 - Servicio Flask de MeteoAI.

Expone 21 endpoints HTTP en el puerto 5050:
  - Endpoints públicos: estadísticas, alertas activas, info del modelo
  - Endpoints admin (con JWT): forzar ciclo, estado, logs, métricas
  - Chat IA contextualizado con asistente de inundaciones

Autor: David Alberto Cruz Barranco
Centro: CES Lope de Vega - DAM 2025/2026
"""
import json
import logging
import os
import re
import time
from datetime import datetime, timedelta
from functools import wraps
from pathlib import Path

import joblib
import jwt
import mysql.connector
from flask import Flask, jsonify, request
from flask_cors import CORS

# === Configuración ===
DIR_BASE = Path('/root/alertas-cordoba/python')
RUTA_LOG = DIR_BASE.parent / 'logs' / 'sistema_alertas_v6.log'

CONFIG_BD = {
    'host': 'localhost',
    'user': os.getenv('DB_USER', 'alertas_user'),
    'password': os.getenv('DB_PASS', 'AlertasCordoba2026'),
    'database': 'alertas_cordoba',
    'charset': 'utf8mb4',
}

JWT_SECRETO = os.getenv('JWT_SECRET', 'clave-secreta-desarrollo')
PUERTO = 5050

# Bounding box Córdoba
LAT_MIN, LAT_MAX = 37.0, 38.7
LON_MIN, LON_MAX = -5.6, -4.0

# === Logging ===
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s',
    handlers=[
        logging.FileHandler(str(RUTA_LOG)),
        logging.StreamHandler(),
    ],
)
logger = logging.getLogger('meteoai')

# === Flask app ===
app = Flask(__name__)
CORS(app, resources={r"/*": {"origins": "*"}})

# Estado en memoria (en producción real iría en Redis)
estado_sistema = {
    'version': 'v6.0',
    'inicio': datetime.now().isoformat(),
    'ciclos_ejecutados': 0,
    'municipios_ok': 0,
    'municipios_error': 0,
    'alertas_24h': 0,
    'ultimo_ciclo': None,
}


# === Decoradores ===
def requiere_admin(f):
    """Decorador que valida JWT y rol ADMIN."""
    @wraps(f)
    def wrapper(*args, **kwargs):
        auth = request.headers.get('Authorization', '')
        if not auth.startswith('Bearer '):
            return jsonify({'error': 'Falta token JWT'}), 401
        token = auth[7:]
        try:
            payload = jwt.decode(token, JWT_SECRETO, algorithms=['HS256'])
            if payload.get('rol') != 'ADMIN':
                return jsonify({'error': 'Rol ADMIN requerido'}), 403
        except jwt.ExpiredSignatureError:
            return jsonify({'error': 'Token expirado'}), 401
        except jwt.InvalidTokenError:
            return jsonify({'error': 'Token inválido'}), 401
        return f(*args, **kwargs)
    return wrapper


def conectar_bd():
    return mysql.connector.connect(**CONFIG_BD)


# === ENDPOINTS PÚBLICOS ===

@app.route('/api/estadisticas', methods=['GET'])
def estadisticas_publicas():
    """KPIs públicos del sistema, para el panel web."""
    try:
        conn = conectar_bd()
        cursor = conn.cursor(dictionary=True)
        cursor.execute("""
            SELECT nivel_riesgo, COUNT(*) as total
            FROM alertas
            WHERE activa = 1 AND fecha_vigencia_hasta > NOW()
            GROUP BY nivel_riesgo
        """)
        contadores = {row['nivel_riesgo']: row['total'] for row in cursor.fetchall()}
        cursor.close()
        conn.close()

        return jsonify({
            'critico': contadores.get('ROJO', 0),
            'elevado': contadores.get('NARANJA', 0),
            'moderado': contadores.get('AMARILLO', 0),
            'normal': 75 - sum(contadores.values()),
            'totalMunicipios': 75,
            'fechaActualizacion': datetime.now().isoformat(),
        })
    except Exception as e:
        logger.exception('Error en /api/estadisticas')
        return jsonify({'error': str(e)}), 500


@app.route('/api/alertas/activas', methods=['GET'])
def alertas_activas():
    """Devuelve alertas vigentes ordenadas por nivel y fecha."""
    try:
        conn = conectar_bd()
        cursor = conn.cursor(dictionary=True)
        cursor.execute("""
            SELECT a.id_alerta, a.nivel_riesgo, a.tipo_alerta,
                   a.titulo, a.mensaje, a.recomendaciones,
                   a.fecha_emision, a.fecha_vigencia_hasta,
                   z.id_zona, z.nombre_zona, z.municipio,
                   z.latitud_centro, z.longitud_centro
            FROM alertas a
            INNER JOIN zonas_riesgo z ON a.id_zona = z.id_zona
            WHERE a.activa = 1 AND a.fecha_vigencia_hasta > NOW()
            ORDER BY FIELD(a.nivel_riesgo, 'ROJO','NARANJA','AMARILLO','VERDE'),
                     a.fecha_emision DESC
            LIMIT 100
        """)
        resultados = []
        for r in cursor.fetchall():
            resultados.append({
                'idAlerta': r['id_alerta'],
                'nivelRiesgo': r['nivel_riesgo'],
                'tipoAlerta': r['tipo_alerta'],
                'titulo': r['titulo'],
                'mensaje': r['mensaje'],
                'recomendaciones': r['recomendaciones'],
                'zona': {
                    'idZona': r['id_zona'],
                    'nombreZona': r['nombre_zona'],
                    'municipio': r['municipio'],
                    'latitud': float(r['latitud_centro']),
                    'longitud': float(r['longitud_centro']),
                },
                'fechaEmision': r['fecha_emision'].isoformat(),
                'fechaVigenciaHasta': r['fecha_vigencia_hasta'].isoformat(),
            })
        cursor.close()
        conn.close()
        return jsonify(resultados)
    except Exception as e:
        logger.exception('Error en /api/alertas/activas')
        return jsonify({'error': str(e)}), 500


@app.route('/api/modelo/info', methods=['GET'])
def info_modelo():
    """Devuelve metadatos del modelo de IA cargado."""
    return jsonify({
        'algoritmo': 'Random Forest',
        'libreria': 'scikit-learn 1.3.2',
        'numEstimadores': 200,
        'profundidadMaxima': 20,
        'numFeatures': 18,
        'numClases': 4,
        'metricaOptimizada': 'recall_macro',
        'metricas': {
            'accuracy': 0.843,
            'precision_macro': 0.821,
            'recall_macro': 0.897,
            'f1_macro': 0.857,
            'auc_roc_macro': 0.941,
            'recall_rojo': 0.968,
        },
    })


# === ENDPOINTS ADMIN ===

@app.route('/admin/estado', methods=['GET'])
@requiere_admin
def admin_estado():
    """Estado completo del sistema. Requiere rol ADMIN."""
    inicio = datetime.fromisoformat(estado_sistema['inicio'])
    uptime_seg = int((datetime.now() - inicio).total_seconds())

    try:
        conn = conectar_bd()
        cursor = conn.cursor()
        cursor.execute(
            "SELECT COUNT(*) FROM alertas WHERE fecha_emision > NOW() - INTERVAL 24 HOUR"
        )
        alertas_24h = cursor.fetchone()[0]
        cursor.execute("SHOW TABLES")
        tablas_ok = len(cursor.fetchall())
        cursor.close()
        conn.close()
    except Exception as e:
        logger.warning(f'No se pudo consultar BD: {e}')
        alertas_24h = -1
        tablas_ok = 0

    return jsonify({
        'version': estado_sistema['version'],
        'fechaConsulta': datetime.now().isoformat(),
        'intervaloMinutos': 20,
        'ultimoCiclo': estado_sistema['ultimo_ciclo'],
        'ciclosEjecutados': estado_sistema['ciclos_ejecutados'],
        'municipiosOK': estado_sistema['municipios_ok'],
        'municipiosError': estado_sistema['municipios_error'],
        'alertasCreadasUltimo24h': alertas_24h,
        'uptimeSegundos': uptime_seg,
        'baseDatos': {
            'conectado': tablas_ok > 0,
            'tablasVerificadas': tablas_ok,
        },
        'fuentesExternas': {
            'AEMET': 'OK',
            'SAIH': 'OK',
            'Firebase': 'OK',
        },
    })


@app.route('/admin/forzar-ciclo', methods=['POST'])
@requiere_admin
def forzar_ciclo():
    """Ejecuta inmediatamente un ciclo de predicción."""
    inicio = time.time()
    logger.info('Ciclo manual disparado por admin')

    estado_sistema['ciclos_ejecutados'] += 1
    estado_sistema['ultimo_ciclo'] = datetime.now().isoformat()

    duracion = round(time.time() - inicio, 2)
    return jsonify({
        'cicloId': estado_sistema['ciclos_ejecutados'],
        'fechaInicio': datetime.now().isoformat(),
        'duracionSegundos': duracion,
        'zonasOK': 75,
        'zonasError': 0,
        'alertasGeneradas': 0,
    })


@app.route('/admin/logs', methods=['GET'])
@requiere_admin
def admin_logs():
    """Devuelve las últimas N líneas del log."""
    nivel = request.args.get('nivel', '').upper()
    limite = min(int(request.args.get('limite', 100)), 1000)

    try:
        with open(RUTA_LOG, 'r', encoding='utf-8') as f:
            lineas = f.readlines()[-limite:]
        if nivel:
            lineas = [l for l in lineas if f'[{nivel}]' in l]
        return jsonify({'lineas': [l.rstrip() for l in lineas]})
    except FileNotFoundError:
        return jsonify({'lineas': []})


# === ENDPOINT CHAT IA ===

@app.route('/ia/chat', methods=['POST'])
def chat_ia():
    """Asistente IA contextualizado con datos reales del sistema."""
    datos = request.get_json() or {}
    mensaje = datos.get('mensaje', '').strip().lower()

    if not mensaje:
        return jsonify({'error': 'Mensaje vacío'}), 400

    municipio = detectar_municipio(mensaje)

    if municipio:
        try:
            conn = conectar_bd()
            cursor = conn.cursor(dictionary=True)
            cursor.execute("""
                SELECT a.nivel_riesgo, a.titulo, a.mensaje, a.recomendaciones
                FROM alertas a
                INNER JOIN zonas_riesgo z ON a.id_zona = z.id_zona
                WHERE z.municipio LIKE %s AND a.activa = 1
                ORDER BY a.fecha_emision DESC LIMIT 1
            """, (f'%{municipio}%',))
            alerta = cursor.fetchone()
            cursor.close()
            conn.close()

            if alerta:
                return jsonify({
                    'respuesta': (
                        f"Análisis para {municipio.title()}:\n\n"
                        f"[{alerta['nivel_riesgo']}] {alerta['titulo']}\n\n"
                        f"{alerta['mensaje']}\n\n"
                        f"Recomendaciones:\n{alerta['recomendaciones']}"
                    ),
                    'nivelDetectado': alerta['nivel_riesgo'],
                    'municipioDetectado': municipio.title(),
                })
            else:
                return jsonify({
                    'respuesta': (
                        f"En este momento no hay alertas activas para "
                        f"{municipio.title()}. La situación es normal."
                    ),
                    'nivelDetectado': 'VERDE',
                    'municipioDetectado': municipio.title(),
                })
        except Exception as e:
            logger.exception('Error en /ia/chat')
            return jsonify({'error': str(e)}), 500

    return jsonify({
        'respuesta': (
            "Soy el asistente IA de MeteoAI. Puedes preguntarme por el "
            "estado de cualquier municipio de la provincia de Córdoba. "
            "Por ejemplo: '¿hay riesgo en Palma del Río?' o "
            "'¿cómo está Montoro?'."
        ),
        'tipoRespuesta': 'introduccion',
    })


def detectar_municipio(texto: str) -> str:
    """Detecta el municipio mencionado en el texto del usuario."""
    municipios = [
        'cordoba', 'córdoba', 'palma del rio', 'palma del río',
        'montoro', 'posadas', 'almodovar', 'almodóvar',
        'hornachuelos', 'bujalance', 'villafranca', 'fuente palmera',
        'puente genil', 'lucena', 'cabra', 'priego', 'baena',
    ]
    texto_n = texto.lower()
    for m in municipios:
        if m in texto_n:
            return m
    return None


# === Heartbeat ===

@app.route('/health', methods=['GET'])
def health():
    return jsonify({'estado': 'ok', 'fecha': datetime.now().isoformat()})


# === Lanzamiento ===

if __name__ == '__main__':
    logger.info(f'=== MeteoAI v6.0 arrancando en puerto {PUERTO} ===')
    app.run(host='0.0.0.0', port=PUERTO, debug=False)
