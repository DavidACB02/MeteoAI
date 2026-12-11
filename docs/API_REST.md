# DOCUMENTACIÓN API REST
## Sistema de Alertas MeteoAI - Córdoba v6.0

---

## INFORMACIÓN GENERAL

| Parámetro | Valor |
|-----------|-------|
| **Base URL** | `http://IP_SERVIDOR:5050` |
| **Versión** | v6.0 |
| **Formato** | JSON |
| **Autenticación** | JWT Bearer Token (endpoints admin) |
| **Rate Limiting** | 200 req/día, 50 req/hora |

---

## ÍNDICE DE ENDPOINTS

### Públicos (sin autenticación)
1. [GET /api/salud](#1-get-apisalud) - Health check
2. [GET /api/alertas](#2-get-apialertas) - Alertas activas
3. [GET /api/municipios](#3-get-apimunicipios) - Estado de municipios
4. [GET /api/municipio/{nombre}](#4-get-apimunicipionomre) - Detalle de municipio
5. [POST /api/predecir](#5-post-apipredecir) - Predicción personalizada
6. [GET /api/estadisticas](#6-get-apiestadisticas) - Estadísticas generales

### Administración (sin token)
7. [GET /admin/estado](#7-get-adminestado) - Estado del sistema
8. [POST /admin/forzar-ciclo](#8-post-adminforzar-ciclo) - Forzar ciclo IA
9. [GET /admin/logs](#9-get-adminlogs) - Logs del sistema
10. [POST /admin/login](#10-post-adminlogin) - Autenticación

### Administración (requiere token JWT)
11. [GET /api/admin/alertas-historico](#11-get-apiadminalertas-historico) - Historial de alertas
12. [GET /api/admin/estadisticas-avanzadas](#12-get-apiadminestadisticas-avanzadas) - Estadísticas completas
13. [GET /api/admin/exportar-csv](#13-get-apiadminexportar-csv) - Exportar a CSV
14. [GET /api/admin/mapa-calor](#14-get-apiadminmapa-calor) - Mapa de calor actual
15. [GET /api/admin/mapa-calor-anual](#15-get-apiadminmapa-calor-anual) - Mapa anual
16. [GET /api/admin/informe-mensual](#16-get-apiadmininforme-mensual) - Informe por mes
17. [GET /api/admin/embalses-historico](#17-get-apiadminembalses-historico) - Estado embalses
18. [GET /api/admin/resumen-ejecutivo](#18-get-apiadminresumen-ejecutivo) - Resumen general
19. [POST /api/admin/limpiar-alertas](#19-post-apiadminlimpiar-alertas) - Desactivar alertas
20. [POST /api/admin/simular-alerta](#20-post-apiadminsimular-alerta) - Simular alerta
21. [GET /api/admin/config-ia](#21-get-apiadminconfig-ia) - Configuración IA

---

## ENDPOINTS PÚBLICOS

### 1. GET /api/salud

Health check del sistema.

**Request:**
```bash
curl http://localhost:5050/api/salud
```

**Response (200):**
```json
{
  "estado": "ok",
  "version": "v6.0",
  "servicio": "alertas-ia-cordoba"
}
```

---

### 2. GET /api/alertas

Obtiene todas las alertas activas ordenadas por nivel de riesgo.

**Request:**
```bash
curl http://localhost:5050/api/alertas
```

**Response (200):**
```json
{
  "ok": true,
  "total": 15,
  "alertas": [
    {
      "id_alerta": 245,
      "municipio": "Córdoba",
      "tipo_alerta": "activa",
      "nivel_riesgo": "naranja",
      "titulo": "RIESGO ELEVADO - Córdoba",
      "mensaje": "Riesgo ELEVADO de crecida. Embalse en nivel crítico.",
      "recomendaciones": "Extreme precaución cerca de ríos.",
      "fecha_emision": "2026-02-18T23:15:00",
      "fecha_fin_validez": "2026-02-19T11:15:00",
      "latitud_centro": 37.89,
      "longitud_centro": -4.78
    }
  ]
}
```

**Ordenación:** rojo > naranja > amarillo > verde, luego por fecha descendente.

---

### 3. GET /api/municipios

Obtiene el estado actual de todos los 75 municipios.

**Request:**
```bash
curl http://localhost:5050/api/municipios
```

**Response (200):**
```json
{
  "ok": true,
  "total": 75,
  "ultima_actualizacion": "2026-02-18T23:22:53",
  "municipios": {
    "Córdoba": {
      "id_zona": 21,
      "nivel": "naranja",
      "nivel_ia": "ELEVADO",
      "probabilidad": 0.523,
      "confianza": "Media",
      "tiempo_llegada_h": 6,
      "descripcion": "Riesgo ELEVADO de crecida. Embalse en nivel crítico.",
      "precipitacion_mm": 15.2,
      "prob_lluvia_pct": 65,
      "nivel_embalse_pct": 96.5,
      "altitud": 120
    },
    "Palma del Río": {
      "id_zona": 49,
      "nivel": "amarillo",
      "nivel_ia": "MODERADO",
      "probabilidad": 0.43,
      "confianza": "Media",
      "tiempo_llegada_h": 4,
      "precipitacion_mm": 8.5,
      "prob_lluvia_pct": 45,
      "nivel_embalse_pct": 92.3,
      "altitud": 55
    }
  }
}
```

---

### 4. GET /api/municipio/{nombre}

Obtiene información detallada de un municipio específico.

**Request:**
```bash
curl http://localhost:5050/api/municipio/Córdoba
```

**Response (200):**
```json
{
  "ok": true,
  "municipio": "Córdoba",
  "datos": {
    "id_zona": 21,
    "nivel": "naranja",
    "nivel_ia": "ELEVADO",
    "probabilidad": 0.523,
    "confianza": "Media",
    "tiempo_llegada_h": 6,
    "descripcion": "Riesgo ELEVADO de crecida.",
    "precipitacion_mm": 15.2,
    "prob_lluvia_pct": 65,
    "nivel_embalse_pct": 96.5,
    "altitud": 120
  }
}
```

**Response (404):**
```json
{
  "error": "Municipio no encontrado"
}
```

---

### 5. POST /api/predecir

Realiza una predicción personalizada con el modelo de IA.

**Request:**
```bash
curl -X POST http://localhost:5050/api/predecir \
  -H "Content-Type: application/json" \
  -d '{
    "municipio": "Córdoba",
    "precipitacion": 25,
    "probabilidad_lluvia": 80,
    "nivel_embalse": 95,
    "altitud": 120
  }'
```

**Parámetros:**
| Campo | Tipo | Descripción | Obligatorio |
|-------|------|-------------|-------------|
| municipio | string | Nombre del municipio | No (default: Córdoba) |
| precipitacion | float | mm de lluvia prevista | No (default: 0) |
| probabilidad_lluvia | int | % de probabilidad | No (default: 0) |
| nivel_embalse | float | % de llenado | No (default: 50) |
| altitud | int | metros sobre nivel del mar | No (default: 200) |

**Response (200):**
```json
{
  "ok": true,
  "municipio": "Córdoba",
  "probabilidad": 0.687,
  "nivel_riesgo": "ELEVADO",
  "nivel_color": "naranja",
  "tiempo_llegada_h": 6,
  "descripcion": "Riesgo ELEVADO de crecida. Embalse en nivel crítico. Precipitación intensa prevista.",
  "confianza": "Alta",
  "factores": {
    "precipitacion": 25,
    "prob_lluvia": 80,
    "nivel_embalse": 95,
    "saturacion": 0.65,
    "escorrentia": 0.58
  }
}
```

---

### 6. GET /api/estadisticas

Obtiene estadísticas generales del sistema.

**Request:**
```bash
curl http://localhost:5050/api/estadisticas
```

**Response (200):**
```json
{
  "ok": true,
  "alertas_activas": {
    "rojo": 2,
    "naranja": 8,
    "amarillo": 15
  },
  "alertas_hoy": 45,
  "ciclos_ejecutados": 72,
  "ultima_actualizacion": "2026-02-18T23:22:53",
  "municipios_monitorizados": 75
}
```

---

## ENDPOINTS DE ADMINISTRACIÓN (SIN TOKEN)

### 7. GET /admin/estado

Obtiene el estado detallado del sistema.

**Request:**
```bash
curl http://localhost:5050/admin/estado
```

**Response (200):**
```json
{
  "ok": true,
  "version": "v6.0",
  "intervalo_minutos": 20,
  "total_municipios": 75,
  "estado": {
    "ultimo_ciclo": "2026-02-18T23:22:53",
    "ciclos_totales": 72,
    "alertas_creadas_total": 293,
    "municipios_ok": 73,
    "municipios_error": 2,
    "errores": [],
    "ultimo_resultado": {
      "alertas": {
        "rojo": 2,
        "naranja": 8,
        "amarillo": 15
      },
      "nuevas": 3,
      "municipios_con_alerta": ["Córdoba", "Palma del Río", "Montoro"]
    }
  }
}
```

---

### 8. POST /admin/forzar-ciclo

Fuerza la ejecución inmediata de un ciclo de monitorización.

**Request:**
```bash
curl -X POST http://localhost:5050/admin/forzar-ciclo
```

**Response (200):**
```json
{
  "ok": true,
  "mensaje": "Ciclo iniciado"
}
```

**Nota:** El ciclo se ejecuta en background y tarda ~6-8 minutos en procesar los 75 municipios.

---

### 9. GET /admin/logs

Obtiene las últimas 200 líneas del log del sistema.

**Request:**
```bash
curl http://localhost:5050/admin/logs
```

**Response (200):**
```json
{
  "ok": true,
  "logs": [
    "[2026-02-18 23:22:53] [INFO] 🟢 Santa Eufemia: BAJO (P:0.00, C:Alta, T:6.0h)",
    "[2026-02-18 23:22:46] [INFO] 🟢 Santaella: BAJO (P:0.10, C:Alta, T:6.0h)",
    "[2026-02-18 23:22:39] [INFO] 🟢 San Sebastian Ballesteros: BAJO (P:0.06, C:Alta, T:6.0h)"
  ]
}
```

---

### 10. POST /admin/login

Autentica un administrador y devuelve token JWT.

**Request:**
```bash
curl -X POST http://localhost:5050/admin/login \
  -H "Content-Type: application/json" \
  -d '{"username": "DavidMeteoAi", "password": "ChatGPTyLaMamas"}'
```

**Response (200):**
```json
{
  "ok": true,
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "username": "DavidMeteoAi",
    "nombre": "David - Administrador"
  }
}
```

**Response (401):**
```json
{
  "error": "Credenciales invalidas"
}
```

**Nota:** El token tiene validez de 30 días.

---

## ENDPOINTS PROTEGIDOS (REQUIEREN TOKEN JWT)

### Autenticación

Todos los endpoints `/api/admin/*` requieren el header:
```
Authorization: Bearer <token>
```

---

### 11. GET /api/admin/alertas-historico

Obtiene el historial de alertas con filtros.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  "http://localhost:5050/api/admin/alertas-historico?dias=30&nivel=rojo"
```

**Parámetros Query:**
| Parámetro | Tipo | Descripción | Default |
|-----------|------|-------------|---------|
| dias | int | Días hacia atrás | 30 |
| nivel | string | Filtrar por nivel (rojo/naranja/amarillo) | todos |

**Response (200):**
```json
{
  "ok": true,
  "total": 26,
  "alertas": [
    {
      "id_alerta": 245,
      "municipio": "Córdoba",
      "tipo_alerta": "critica",
      "nivel_riesgo": "rojo",
      "titulo": "RIESGO CRÍTICO - Córdoba",
      "mensaje": "...",
      "fecha_emision": "2026-02-18T15:30:00",
      "fecha_fin_validez": "2026-02-19T15:30:00",
      "activa": true,
      "latitud_centro": 37.89,
      "longitud_centro": -4.78
    }
  ]
}
```

---

### 12. GET /api/admin/estadisticas-avanzadas

Obtiene estadísticas completas para gráficos.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/estadisticas-avanzadas
```

**Response (200):**
```json
{
  "ok": true,
  "evolucion_30_dias": [
    {"fecha": "2026-02-01", "nivel_riesgo": "amarillo", "total": 12},
    {"fecha": "2026-02-01", "nivel_riesgo": "naranja", "total": 5},
    {"fecha": "2026-02-02", "nivel_riesgo": "rojo", "total": 2}
  ],
  "distribucion_actual": [
    {"nivel_riesgo": "rojo", "total": 2},
    {"nivel_riesgo": "naranja", "total": 8},
    {"nivel_riesgo": "amarillo", "total": 15}
  ],
  "ranking_municipios": [
    {"municipio": "Almodóvar del Río", "total_alertas": 45, "rojas": 8},
    {"municipio": "Córdoba", "total_alertas": 38, "rojas": 5},
    {"municipio": "Palma del Río", "total_alertas": 32, "rojas": 3}
  ],
  "totales": {
    "alertas_activas": 25,
    "alertas_hoy": 45,
    "municipios_afectados": 18,
    "municipios_total": 75
  }
}
```

---

### 13. GET /api/admin/exportar-csv

Exporta alertas a formato CSV.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  "http://localhost:5050/api/admin/exportar-csv?dias=30" \
  -o alertas.csv
```

**Parámetros Query:**
| Parámetro | Tipo | Descripción | Default |
|-----------|------|-------------|---------|
| dias | int | Días de historial | 30 |

**Response (200):**
```csv
Municipio,Nivel,Titulo,Mensaje,Fecha_Emision,Fecha_Fin,Activa
Córdoba,rojo,RIESGO CRÍTICO,Riesgo CRÍTICO...,2026-02-18 15:30:00,2026-02-19 15:30:00,1
```

**Content-Type:** `text/csv; charset=utf-8`

---

### 14. GET /api/admin/mapa-calor

Obtiene datos para el mapa de calor actual.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/mapa-calor
```

**Response (200):**
```json
{
  "ok": true,
  "municipios": [
    {
      "id": 21,
      "nombre": "Córdoba",
      "lat": 37.89,
      "lon": -4.78,
      "nivel": "naranja",
      "probabilidad": 0.523,
      "precipitacion": 15.2,
      "embalse": 96.5
    }
  ]
}
```

---

### 15. GET /api/admin/mapa-calor-anual

Obtiene datos de alertas por municipio y mes para un año.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  "http://localhost:5050/api/admin/mapa-calor-anual?anio=2026"
```

**Response (200):**
```json
{
  "ok": true,
  "anio": 2026,
  "datos_municipios": [
    {"municipio": "Córdoba", "mes": 1, "total_alertas": 15, "rojas": 2},
    {"municipio": "Córdoba", "mes": 2, "total_alertas": 28, "rojas": 5}
  ],
  "totales_mensuales": [
    {"mes": 1, "nivel_riesgo": "rojo", "total": 8},
    {"mes": 1, "nivel_riesgo": "naranja", "total": 25}
  ]
}
```

---

### 16. GET /api/admin/informe-mensual

Genera un informe detallado de un mes específico.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  "http://localhost:5050/api/admin/informe-mensual?mes=2&anio=2026"
```

**Response (200):**
```json
{
  "ok": true,
  "periodo": "Febrero 2026",
  "mes": 2,
  "anio": 2026,
  "resumen": {
    "total_alertas": 293,
    "criticas": 26,
    "altas": 23,
    "moderadas": 244,
    "municipios_afectados": 25
  },
  "top_municipios": [
    {"municipio": "Almodóvar del Río", "total": 45, "rojas": 8},
    {"municipio": "Córdoba", "total": 38, "rojas": 5}
  ]
}
```

---

### 17. GET /api/admin/embalses-historico

Obtiene el estado actual de los embalses de la cuenca.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/embalses-historico
```

**Response (200):**
```json
{
  "ok": true,
  "fecha": "2026-02-18T23:22:53",
  "total": 8,
  "criticos": 6,
  "embalses": [
    {"codigo": "E23", "nombre": "Jándula", "porcentaje": 100.75, "estado": "critico"},
    {"codigo": "E26", "nombre": "Yeguas", "porcentaje": 95.96, "estado": "critico"},
    {"codigo": "E29", "nombre": "Guadalmellato", "porcentaje": 98.23, "estado": "critico"},
    {"codigo": "E30", "nombre": "San Rafael de Navallana", "porcentaje": 97.10, "estado": "critico"},
    {"codigo": "E33", "nombre": "Sierra Boyera", "porcentaje": 85.50, "estado": "alto"},
    {"codigo": "E34", "nombre": "Puente Nuevo", "porcentaje": 96.80, "estado": "critico"},
    {"codigo": "E37", "nombre": "Bémbezar", "porcentaje": 99.50, "estado": "critico"},
    {"codigo": "E48", "nombre": "Iznájar", "porcentaje": 78.25, "estado": "normal"}
  ]
}
```

**Estados:**
- `critico`: >= 95%
- `alto`: >= 85%
- `normal`: < 85%

---

### 18. GET /api/admin/resumen-ejecutivo

Obtiene un resumen ejecutivo del sistema.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/resumen-ejecutivo
```

**Response (200):**
```json
{
  "ok": true,
  "fecha_generacion": "2026-02-18T23:30:00",
  "alertas_activas": {
    "rojo": 2,
    "naranja": 8,
    "amarillo": 15
  },
  "total_activas": 25,
  "ultimas_24h": {
    "total": 45,
    "criticas": 5
  },
  "ultima_semana": {
    "total": 187,
    "municipios": 32
  },
  "municipio_mas_afectado": {
    "municipio": "Almodóvar del Río",
    "total": 45
  },
  "embalses_criticos": 6,
  "ciclos_sistema": 72,
  "ultima_actualizacion": "2026-02-18T23:22:53"
}
```

---

### 19. POST /api/admin/limpiar-alertas

Desactiva todas las alertas activas.

**Request:**
```bash
curl -X POST -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/limpiar-alertas
```

**Response (200):**
```json
{
  "ok": true,
  "desactivadas": 25
}
```

**⚠️ Precaución:** Esta acción no se puede deshacer.

---

### 20. POST /api/admin/simular-alerta

Crea una alerta de prueba en un municipio.

**Request:**
```bash
curl -X POST -H "Authorization: Bearer TOKEN" \
  -H "Content-Type: application/json" \
  http://localhost:5050/api/admin/simular-alerta \
  -d '{
    "municipio_id": 21,
    "nivel": "naranja",
    "mensaje": "Alerta de prueba desde panel admin"
  }'
```

**Parámetros:**
| Campo | Tipo | Descripción | Default |
|-------|------|-------------|---------|
| municipio_id | int | ID del municipio (1-75) | 21 (Córdoba) |
| nivel | string | amarillo/naranja/rojo | amarillo |
| mensaje | string | Texto del mensaje | "Alerta de prueba" |

**Response (200):**
```json
{
  "ok": true,
  "alerta_id": 294,
  "municipio": "Córdoba",
  "nivel": "naranja"
}
```

**Duración automática:**
- amarillo: 3 horas
- naranja: 6 horas
- rojo: 12 horas

---

### 21. GET /api/admin/config-ia

Obtiene la configuración actual del modelo de IA.

**Request:**
```bash
curl -H "Authorization: Bearer TOKEN" \
  http://localhost:5050/api/admin/config-ia
```

**Response (200):**
```json
{
  "ok": true,
  "umbrales": {
    "probabilidad_alerta": 0.3,
    "embalse_critico": 95,
    "embalse_alto": 85,
    "precipitacion_intensa": 30,
    "precipitacion_moderada": 15
  },
  "pesos": {
    "aemet": 0.4,
    "saih": 0.6
  },
  "intervalo_minutos": 20
}
```

---

## CÓDIGOS DE ERROR

| Código | Descripción |
|--------|-------------|
| 200 | Éxito |
| 400 | Parámetros inválidos |
| 401 | Token requerido o inválido |
| 404 | Recurso no encontrado |
| 429 | Rate limit excedido |
| 500 | Error interno del servidor |

---

## EJEMPLOS DE USO

### Obtener alertas activas y mostrar las críticas

```bash
curl -s http://localhost:5050/api/alertas | jq '.alertas[] | select(.nivel_riesgo == "rojo")'
```

### Autenticar y usar endpoint protegido

```bash
# Obtener token
TOKEN=$(curl -s -X POST http://localhost:5050/admin/login \
  -H "Content-Type: application/json" \
  -d '{"username":"DavidMeteoAi","password":"ChatGPTyLaMamas"}' | jq -r '.token')

# Usar token
curl -H "Authorization: Bearer $TOKEN" http://localhost:5050/api/admin/resumen-ejecutivo
```

### Exportar alertas de la última semana

```bash
TOKEN="..."
curl -H "Authorization: Bearer $TOKEN" \
  "http://localhost:5050/api/admin/exportar-csv?dias=7" \
  -o alertas_semana.csv
```

---

## INTEGRACIÓN CON APLICACIONES

### Android (Kotlin/Retrofit)

```kotlin
interface AlertasApi {
    @GET("api/alertas")
    suspend fun getAlertas(): Response<AlertasResponse>
    
    @GET("api/municipio/{nombre}")
    suspend fun getMunicipio(@Path("nombre") nombre: String): Response<MunicipioResponse>
    
    @POST("api/predecir")
    suspend fun predecir(@Body datos: PrediccionRequest): Response<PrediccionResponse>
}
```

### JavaScript (fetch)

```javascript
async function getAlertas() {
    const response = await fetch('http://servidor:5050/api/alertas');
    return await response.json();
}

async function loginAdmin(user, pass) {
    const response = await fetch('http://servidor:5050/admin/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: user, password: pass })
    });
    return await response.json();
}
```

---

**Documento generado para el TFG: Sistema de Alertas Tempranas ante Inundaciones en Córdoba**
**Versión**: 6.0
**Fecha**: Febrero 2026
