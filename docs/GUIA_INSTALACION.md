# GUÍA DE INSTALACIÓN Y DESPLIEGUE
## Sistema de Alertas MeteoAI - Córdoba v6.0

---

## ÍNDICE

1. [Requisitos del Sistema](#1-requisitos-del-sistema)
2. [Preparación del Servidor](#2-preparación-del-servidor)
3. [Instalación de Dependencias](#3-instalación-de-dependencias)
4. [Configuración de Base de Datos](#4-configuración-de-base-de-datos)
5. [Despliegue del Backend Python](#5-despliegue-del-backend-python)
6. [Configuración del Panel Web](#6-configuración-del-panel-web)
7. [Configuración de Servicios Systemd](#7-configuración-de-servicios-systemd)
8. [Verificación del Sistema](#8-verificación-del-sistema)
9. [Solución de Problemas](#9-solución-de-problemas)
10. [Mantenimiento](#10-mantenimiento)

---

## 1. REQUISITOS DEL SISTEMA

### 1.1 Hardware Mínimo
- **CPU**: 2 cores
- **RAM**: 4 GB
- **Disco**: 20 GB SSD
- **Red**: Conexión estable a Internet

### 1.2 Hardware Recomendado
- **CPU**: 4 cores
- **RAM**: 8 GB
- **Disco**: 50 GB SSD
- **Red**: Conexión de alta velocidad

### 1.3 Software Base
- **Sistema Operativo**: Ubuntu 22.04 LTS / 24.04 LTS
- **Python**: 3.10 o superior
- **MySQL**: 8.0 o superior
- **Acceso**: Root o sudo

### 1.4 APIs Externas Requeridas
- **AEMET OpenData**: API key gratuita (solicitar en https://opendata.aemet.es)
- **SAIH Guadalquivir**: Acceso público (sin API key)

---

## 2. PREPARACIÓN DEL SERVIDOR

### 2.1 Actualizar el Sistema
```bash
sudo apt update && sudo apt upgrade -y
```

### 2.2 Crear Estructura de Directorios
```bash
mkdir -p /root/alertas-cordoba/{python,web,logs,config,sql,scripts}
cd /root/alertas-cordoba
```

### 2.3 Configurar Zona Horaria
```bash
sudo timedatectl set-timezone Europe/Madrid
```

### 2.4 Configurar Firewall (opcional pero recomendado)
```bash
sudo ufw allow 22/tcp      # SSH
sudo ufw allow 5050/tcp    # API Flask
sudo ufw allow 8083/tcp    # Panel Web Admin
sudo ufw allow 3306/tcp    # MySQL (solo si acceso remoto)
sudo ufw enable
```

---

## 3. INSTALACIÓN DE DEPENDENCIAS

### 3.1 Instalar Python y herramientas
```bash
sudo apt install -y python3 python3-pip python3-venv python3-dev
sudo apt install -y build-essential libssl-dev libffi-dev
```

### 3.2 Instalar MySQL Server
```bash
sudo apt install -y mysql-server mysql-client
sudo systemctl start mysql
sudo systemctl enable mysql
```

### 3.3 Crear Entorno Virtual Python
```bash
cd /root/alertas-cordoba/python
python3 -m venv venv_alertas
source venv_alertas/bin/activate
```

### 3.4 Instalar Dependencias Python
```bash
pip install --upgrade pip
pip install flask flask-cors flask-limiter
pip install mysql-connector-python
pip install requests beautifulsoup4
pip install bcrypt PyJWT
pip install scikit-learn pandas numpy
pip install lxml
```

### 3.5 Verificar Instalación
```bash
pip list | grep -E "flask|mysql|bcrypt|sklearn"
```

---

## 4. CONFIGURACIÓN DE BASE DE DATOS

### 4.1 Acceder a MySQL
```bash
sudo mysql
```

### 4.2 Crear Base de Datos y Usuario
```sql
CREATE DATABASE alertas_cordoba CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER 'alertas_user'@'localhost' IDENTIFIED BY 'AlertasCordoba2026';
GRANT ALL PRIVILEGES ON alertas_cordoba.* TO 'alertas_user'@'localhost';
FLUSH PRIVILEGES;

USE alertas_cordoba;
```

### 4.3 Crear Tablas Principales
```sql
-- Tabla de zonas de riesgo (municipios)
CREATE TABLE zonas_riesgo (
    id_zona INT PRIMARY KEY,
    nombre_zona VARCHAR(100) NOT NULL,
    municipio VARCHAR(100),
    tipo_zona ENUM('urbana', 'rural', 'industrial', 'agricola') DEFAULT 'urbana',
    geometria_geojson TEXT,
    latitud_centro DECIMAL(10, 6),
    longitud_centro DECIMAL(10, 6),
    altitud_media INT,
    activa TINYINT(1) DEFAULT 1,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Tabla de alertas
CREATE TABLE alertas (
    id_alerta INT AUTO_INCREMENT PRIMARY KEY,
    id_zona INT NOT NULL,
    tipo_alerta ENUM('preventiva', 'activa', 'critica', 'simulacion') NOT NULL,
    nivel_riesgo ENUM('verde', 'amarillo', 'naranja', 'rojo') NOT NULL,
    titulo VARCHAR(200),
    mensaje TEXT,
    recomendaciones TEXT,
    fecha_emision DATETIME NOT NULL,
    fecha_inicio_validez DATETIME,
    fecha_fin_validez DATETIME,
    activa TINYINT(1) DEFAULT 1,
    FOREIGN KEY (id_zona) REFERENCES zonas_riesgo(id_zona)
);

-- Tabla de usuarios administradores
CREATE TABLE admin_users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nombre_completo VARCHAR(100),
    email VARCHAR(100),
    activo TINYINT(1) DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Índices para optimización
CREATE INDEX idx_alertas_activa ON alertas(activa);
CREATE INDEX idx_alertas_fecha ON alertas(fecha_emision);
CREATE INDEX idx_alertas_nivel ON alertas(nivel_riesgo);
CREATE INDEX idx_zonas_activa ON zonas_riesgo(activa);
```

### 4.4 Crear Usuario Administrador
```sql
-- Insertar admin con contraseña hasheada con bcrypt
-- La contraseña es: ChatGPTyLaMamas
INSERT INTO admin_users (username, nombre_completo, password_hash) 
VALUES ('DavidMeteoAi', 'David - Administrador', 
'$2b$12$M1S8s74Gp/gH.nqwbY8al.');
```

### 4.5 Verificar Estructura
```sql
SHOW TABLES;
DESCRIBE alertas;
DESCRIBE zonas_riesgo;
DESCRIBE admin_users;
EXIT;
```

---

## 5. DESPLIEGUE DEL BACKEND PYTHON

### 5.1 Crear el Modelo de Predicción IA

Crear archivo `/root/alertas-cordoba/python/modelo_prediccion.py`:

```python
#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Modelo de Predicción IA para Riesgo de Inundaciones
MeteoAI - Córdoba v6.0
"""

from datetime import datetime

class ModeloPrediccionIA:
    """Modelo de predicción hidrológica avanzada"""
    
    def __init__(self):
        self.ultima_prediccion = {}
        self.tiempos_concentracion = {
            'Cordoba': 6, 'Palma del Rio': 4, 'Montoro': 7,
            'Hornachuelos': 8, 'Posadas': 5, 'Almodovar del Rio': 5,
            'Fuente Palmera': 4, 'Guadalcazar': 5, 'La Carlota': 6
        }
        self.factor_estacional = {
            1: 1.4, 2: 1.3, 3: 1.1, 4: 0.8, 5: 0.5, 6: 0.2,
            7: 0.1, 8: 0.2, 9: 0.6, 10: 1.0, 11: 1.2, 12: 1.3
        }
    
    def calcular_saturacion_suelo(self, precipitacion_previa, mes):
        """Estima saturación del suelo"""
        factor = self.factor_estacional.get(mes, 1.0)
        saturacion = min(1.0, (precipitacion_previa / 50) * factor)
        return saturacion
    
    def calcular_escorrentia(self, saturacion, altitud):
        """Coeficiente de escorrentía"""
        coef_base = 0.3 + (saturacion * 0.4)
        factor_altitud = 1.0 - (altitud / 2000) * 0.2
        return min(0.9, coef_base * factor_altitud)
    
    def predecir(self, municipio, datos_aemet, nivel_embalse, altitud):
        """Predicción principal de riesgo"""
        mes = datetime.now().month
        
        # Extraer datos
        precipitacion = datos_aemet.get('pr', 0)
        prob_lluvia = datos_aemet.get('pb', 0)
        
        # Calcular factores
        saturacion = self.calcular_saturacion_suelo(precipitacion, mes)
        escorrentia = self.calcular_escorrentia(saturacion, altitud)
        factor_mes = self.factor_estacional.get(mes, 1.0)
        
        # Pesos del modelo
        prob = 0
        prob += (precipitacion / 100) * 0.25
        prob += (prob_lluvia / 100) * 0.15
        prob += (nivel_embalse / 100) * 0.30
        prob += (1 - altitud / 1000) * 0.10
        prob += factor_mes * 0.10
        prob += escorrentia * 0.10
        
        prob = min(1.0, max(0.0, prob))
        
        # Determinar nivel
        if prob >= 0.7:
            nivel = 'CRITICO'
        elif prob >= 0.5:
            nivel = 'ELEVADO'
        elif prob >= 0.3:
            nivel = 'MODERADO'
        else:
            nivel = 'BAJO'
        
        # Tiempo de llegada
        tiempo_h = self.tiempos_concentracion.get(municipio, 6)
        
        # Descripción
        desc = f"Riesgo {nivel} de crecida."
        if nivel_embalse >= 95:
            desc += " Embalse en nivel critico."
        if precipitacion >= 30:
            desc += " Precipitacion intensa prevista."
        if saturacion >= 0.7:
            desc += " Suelo saturado."
        
        # Confianza
        confianza = 'Alta' if prob_lluvia > 70 or nivel_embalse > 90 else 'Media' if prob_lluvia > 40 else 'Baja'
        
        self.ultima_prediccion = {
            'municipio': municipio,
            'probabilidad': prob,
            'nivel': nivel,
            'factores': {
                'precipitacion': precipitacion,
                'prob_lluvia': prob_lluvia,
                'nivel_embalse': nivel_embalse,
                'saturacion': saturacion,
                'escorrentia': escorrentia
            }
        }
        
        return prob, nivel, tiempo_h, desc, confianza

# Instancia global
modelo_ia = ModeloPrediccionIA()

def predecir_riesgo(municipio, datos_aemet, nivel_embalse, altitud):
    """Función wrapper para predicción"""
    return modelo_ia.predecir(municipio, datos_aemet, nivel_embalse, altitud)
```

### 5.2 Crear el Sistema Principal

El archivo `/root/alertas-cordoba/python/sistema_alertas_v6.py` debe contener:
- Configuración de API AEMET y base de datos
- Integración con SAIH Guadalquivir
- 75 municipios de Córdoba
- API REST Flask con 21+ endpoints
- Sistema de autenticación JWT
- Ciclo de monitorización cada 20 minutos

(Ver archivo completo en el recopilatorio del proyecto)

### 5.3 Configurar API Keys AEMET

Editar el archivo `sistema_alertas_v6.py` y actualizar:
```python
API_KEYS = [
    "TU_API_KEY_AEMET_1",
    "TU_API_KEY_AEMET_2"  # Opcional, para rotación
]
```

### 5.4 Probar el Sistema
```bash
cd /root/alertas-cordoba/python
source venv_alertas/bin/activate
python3 -c "import sistema_alertas_v6; print('OK')"
```

---

## 6. CONFIGURACIÓN DEL PANEL WEB

### 6.1 Crear Panel de Administración

Crear archivo `/root/alertas-cordoba/web/admin.html` con el panel completo que incluye:
- Login con autenticación JWT
- Dashboard con KPIs en tiempo real
- Control del sistema (forzar ciclo, simular alertas)
- Visualización de embalses SAIH
- Gráficos de estadísticas (Chart.js)
- Informes mensuales
- Mapa de calor de municipios
- Historial de alertas filtrable
- Logs del sistema
- Exportación CSV

(Ver archivo completo en el recopilatorio del proyecto)

### 6.2 Servir el Panel Web
```bash
cd /root/alertas-cordoba/web
nohup python3 -m http.server 8083 --bind 0.0.0.0 > /dev/null 2>&1 &
```

---

## 7. CONFIGURACIÓN DE SERVICIOS SYSTEMD

### 7.1 Crear Servicio para el Sistema Principal

Crear `/etc/systemd/system/meteoai-alertas.service`:
```ini
[Unit]
Description=MeteoAI - Sistema de Alertas v6 con IA
After=network.target mysql.service

[Service]
Type=simple
User=root
WorkingDirectory=/root/alertas-cordoba/python
Environment=PATH=/root/alertas-cordoba/python/venv_alertas/bin:/usr/bin:/bin
ExecStart=/root/alertas-cordoba/python/venv_alertas/bin/python3 /root/alertas-cordoba/python/sistema_alertas_v6.py
Restart=always
RestartSec=10
StandardOutput=journal
StandardError=journal

[Install]
WantedBy=multi-user.target
```

### 7.2 Crear Servicio para Panel Web

Crear `/etc/systemd/system/meteoai-web.service`:
```ini
[Unit]
Description=MeteoAI - Panel Web Admin
After=network.target

[Service]
Type=simple
User=root
WorkingDirectory=/root/alertas-cordoba/web
ExecStart=/usr/bin/python3 -m http.server 8083 --bind 0.0.0.0
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
```

### 7.3 Activar Servicios
```bash
sudo systemctl daemon-reload
sudo systemctl enable meteoai-alertas
sudo systemctl enable meteoai-web
sudo systemctl start meteoai-alertas
sudo systemctl start meteoai-web
```

### 7.4 Verificar Estado
```bash
sudo systemctl status meteoai-alertas
sudo systemctl status meteoai-web
```

---

## 8. VERIFICACIÓN DEL SISTEMA

### 8.1 Verificar API
```bash
# Health check
curl http://localhost:5050/api/salud

# Debe retornar:
# {"estado":"ok","servicio":"alertas-ia-cordoba","version":"v6.0"}
```

### 8.2 Verificar Login Admin
```bash
curl -X POST http://localhost:5050/admin/login \
  -H "Content-Type: application/json" \
  -d '{"username":"DavidMeteoAi","password":"ChatGPTyLaMamas"}'

# Debe retornar token JWT
```

### 8.3 Verificar Panel Web
Abrir en navegador: `http://IP_SERVIDOR:8083/admin.html`

### 8.4 Verificar Endpoints API
```bash
# Estado del sistema
curl http://localhost:5050/admin/estado

# Alertas activas
curl http://localhost:5050/api/alertas

# Municipios
curl http://localhost:5050/api/municipios
```

### 8.5 Verificar Puertos
```bash
ss -tlnp | grep -E "5050|8083|3306"
```

### 8.6 Verificar Logs
```bash
tail -f /root/alertas-cordoba/logs/sistema_alertas_v6.log
```

---

## 9. SOLUCIÓN DE PROBLEMAS

### 9.1 Error: "No module named..."
```bash
source /root/alertas-cordoba/python/venv_alertas/bin/activate
pip install <modulo_faltante>
```

### 9.2 Error: "Connection refused" MySQL
```bash
sudo systemctl start mysql
sudo systemctl status mysql
```

### 9.3 Error: "Port already in use"
```bash
# Ver qué proceso usa el puerto
sudo lsof -i :5050
# Matar el proceso
sudo kill -9 <PID>
```

### 9.4 Error: "Permission denied"
```bash
chmod +x /root/alertas-cordoba/python/*.py
chown -R root:root /root/alertas-cordoba
```

### 9.5 El sistema no genera alertas
1. Verificar API keys de AEMET
2. Verificar conexión a SAIH
3. Revisar logs: `tail -100 /root/alertas-cordoba/logs/sistema_alertas_v6.log`

### 9.6 Panel web no carga
```bash
# Verificar que está corriendo
ps aux | grep "http.server 8083"
# Reiniciar si es necesario
pkill -f "http.server 8083"
cd /root/alertas-cordoba/web && python3 -m http.server 8083 --bind 0.0.0.0 &
```

---

## 10. MANTENIMIENTO

### 10.1 Backup de Base de Datos
```bash
# Crear backup
mysqldump -u alertas_user -pAlertasCordoba2026 alertas_cordoba > /root/backup_alertas_$(date +%Y%m%d).sql

# Restaurar backup
mysql -u alertas_user -pAlertasCordoba2026 alertas_cordoba < backup_alertas.sql
```

### 10.2 Rotación de Logs
```bash
# Limpiar logs antiguos (más de 30 días)
find /root/alertas-cordoba/logs -name "*.log" -mtime +30 -delete
```

### 10.3 Actualizar Sistema
```bash
# Detener servicios
sudo systemctl stop meteoai-alertas
sudo systemctl stop meteoai-web

# Actualizar archivos...

# Reiniciar
sudo systemctl start meteoai-alertas
sudo systemctl start meteoai-web
```

### 10.4 Monitorización
```bash
# Ver uso de recursos
htop

# Ver logs en tiempo real
journalctl -u meteoai-alertas -f

# Ver estado de servicios
systemctl list-units | grep meteoai
```

---

## RESUMEN DE PUERTOS Y SERVICIOS

| Servicio | Puerto | Descripción |
|----------|--------|-------------|
| API Flask | 5050 | Backend principal con IA |
| Panel Web | 8083 | Administración |
| MySQL | 3306 | Base de datos |

## CREDENCIALES POR DEFECTO

| Servicio | Usuario | Contraseña |
|----------|---------|------------|
| Panel Admin | DavidMeteoAi | ChatGPTyLaMamas |
| MySQL | alertas_user | AlertasCordoba2026 |

---

**Documento generado para el TFG: Sistema de Alertas Tempranas ante Inundaciones en Córdoba**
**Versión**: 6.0
**Fecha**: Febrero 2026
