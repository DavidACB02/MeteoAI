# MeteoAI · Alertas tempranas de inundación para la provincia de Córdoba

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F) ![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF) ![Python](https://img.shields.io/badge/Python-scikit--learn-3776AB) ![MySQL](https://img.shields.io/badge/MySQL-8-4479A1)

MeteoAI es mi Trabajo Fin de Grado del CFGS de **Desarrollo de Aplicaciones Multiplataforma (DAM)**, curso 2025/2026. Es un sistema que recoge datos meteorológicos e hidrológicos, los pasa por un modelo de inteligencia artificial y avisa a los vecinos de los municipios de Córdoba cuando hay riesgo de inundación, antes de que salgan los avisos oficiales.

## Qué hace

- Recoge cada 20 minutos datos de **AEMET OpenData** y del **SAIH Guadalquivir** (nivel de ríos y embalses).
- Un modelo **Random Forest** (scikit-learn) calcula el nivel de riesgo de cada zona.
- El backend genera alertas por municipio y las envía como **notificaciones push** (Firebase Cloud Messaging).
- La **app Android** muestra las alertas, el mapa de riesgo, el historial y los municipios favoritos.
- Incluye un **chat con IA** para preguntar por la previsión de un lugar y una fecha concretos.
- Un **panel web** público y otro de administración para gestionar usuarios, zonas y alertas.

## Arquitectura

```
App Android (Kotlin, MVVM) ─┐
                            ├──► API REST (Spring Boot, JWT) ──► MySQL 8
Panel web (HTML/CSS/JS) ────┘            │
                                         └──► Servicio IA (Python, Flask, Random Forest)
                                                   ▲
                               AEMET OpenData + SAIH Guadalquivir
```

## Tecnologías

| Parte | Tecnologías |
|---|---|
| Backend | Java 17, Spring Boot 3, Spring Security, JWT, JPA/Hibernate, Maven |
| Inteligencia artificial | Python, scikit-learn (Random Forest), pandas, Flask |
| App móvil | Kotlin, MVVM, Retrofit, Room, Firebase Cloud Messaging, Google Maps |
| Web | HTML5, CSS3, JavaScript, Chart.js |
| Base de datos | MySQL 8 (12 tablas, vistas y procedimientos) |
| Despliegue | Ubuntu Server en VMware, systemd, nginx, Docker |

## Estructura

```
backend/   API REST en Spring Boot
android/   App Android en Kotlin
python/    Entrenamiento del modelo y servicio de predicción
web/       Panel público y panel de administración
sql/       Esquema de la base de datos
deploy/    Servicios systemd, nginx y script de despliegue
docs/      Manual de usuario, guía de instalación, API REST y diagramas UML
```

## Cómo ponerlo en marcha

1. Crea la base de datos con `sql/schema.sql`.
2. Define las variables de entorno: `DB_PASSWORD`, `JWT_SECRET`, `AEMET_API_KEY` y, para la app, `MAPS_API_KEY`.
3. Backend: `cd backend && mvn spring-boot:run`
4. IA: `cd python && pip install -r requirements.txt && python entrenamiento_modelo_ia.py`
5. App: abre `android/` en Android Studio y cambia la IP del servidor en `ApiConfig.kt`.

Para un despliegue completo en Ubuntu Server tienes `deploy/desplegar.sh` y la guía en `docs/GUIA_INSTALACION.md`.

## Lo que aprendí

Con este proyecto monté por primera vez un sistema completo de principio a fin: una API con seguridad JWT, una app Android nativa, un modelo de machine learning entrenado con datos reales y toda la infraestructura en una máquina virtual con Ubuntu Server. Mi parte de administración de sistemas (vengo de ASIR) me ayudó mucho con el despliegue, nginx y la red.

## Autor

**David Alberto Cruz Barranco** · Técnico Superior en ASIR y DAM · Córdoba
