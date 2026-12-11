#!/bin/bash
# ============================================================================
# deploy.sh - Script de despliegue automatizado
# ============================================================================

set -e  # Salir si algún comando falla

# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}============================================${NC}"
echo -e "${GREEN}Sistema de Alertas de Inundaciones - Córdoba${NC}"
echo -e "${GREEN}Script de Despliegue Automatizado${NC}"
echo -e "${GREEN}============================================${NC}"
echo ""

# Verificar que Docker está instalado
if ! command -v docker &> /dev/null; then
    echo -e "${RED}Error: Docker no está instalado${NC}"
    exit 1
fi

# Verificar que Docker Compose está instalado
if ! command -v docker-compose &> /dev/null; then
    echo -e "${RED}Error: Docker Compose no está instalado${NC}"
    exit 1
fi

# Verificar archivo .env
if [ ! -f .env ]; then
    echo -e "${YELLOW}Advertencia: No se encontró archivo .env${NC}"
    echo -e "${YELLOW}Copiando .env.example a .env...${NC}"
    cp .env.example .env
    echo -e "${RED}Por favor, configura las variables en .env antes de continuar${NC}"
    exit 1
fi

# Parar contenedores existentes
echo -e "${YELLOW}Deteniendo contenedores existentes...${NC}"
docker-compose down

# Limpiar volúmenes antiguos (opcional)
read -p "¿Deseas limpiar volúmenes existentes? (y/N): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${YELLOW}Limpiando volúmenes...${NC}"
    docker-compose down -v
fi

# Construir imágenes
echo -e "${YELLOW}Construyendo imágenes Docker...${NC}"
docker-compose build --no-cache

# Iniciar servicios
echo -e "${YELLOW}Iniciando servicios...${NC}"
docker-compose up -d

# Esperar a que MySQL esté listo
echo -e "${YELLOW}Esperando a que MySQL esté listo...${NC}"
sleep 10

# Verificar estado de servicios
echo -e "${YELLOW}Verificando estado de servicios...${NC}"
docker-compose ps

# Mostrar logs del backend
echo -e "${YELLOW}Mostrando logs del backend (Ctrl+C para salir)...${NC}"
docker-compose logs -f backend

echo ""
echo -e "${GREEN}============================================${NC}"
echo -e "${GREEN}Despliegue completado exitosamente${NC}"
echo -e "${GREEN}============================================${NC}"
echo -e "Backend disponible en: ${GREEN}http://localhost:8080${NC}"
echo -e "Swagger UI: ${GREEN}http://localhost:8080/swagger-ui.html${NC}"
echo -e "MySQL: ${GREEN}localhost:3306${NC}"
echo ""


# ============================================================================
# backup.sh - Script de backup de base de datos
# ============================================================================
#!/bin/bash

set -e

# Configuración
BACKUP_DIR="./backups"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILE="backup_${TIMESTAMP}.sql"

# Crear directorio de backups si no existe
mkdir -p $BACKUP_DIR

echo "Iniciando backup de base de datos..."

# Realizar backup
docker exec alertas-mysql mysqldump \
    -u alertas_user \
    -palertas_password_segura \
    sistema_alertas_cordoba > "${BACKUP_DIR}/${BACKUP_FILE}"

# Comprimir backup
gzip "${BACKUP_DIR}/${BACKUP_FILE}"

echo "Backup completado: ${BACKUP_DIR}/${BACKUP_FILE}.gz"

# Limpiar backups antiguos (mantener últimos 7 días)
find $BACKUP_DIR -name "backup_*.sql.gz" -mtime +7 -delete

echo "Backups antiguos eliminados"


# ============================================================================
# restore.sh - Script de restauración de base de datos
# ============================================================================
#!/bin/bash

set -e

if [ -z "$1" ]; then
    echo "Uso: ./restore.sh <archivo_backup.sql.gz>"
    exit 1
fi

BACKUP_FILE=$1

if [ ! -f "$BACKUP_FILE" ]; then
    echo "Error: Archivo $BACKUP_FILE no encontrado"
    exit 1
fi

echo "Restaurando base de datos desde $BACKUP_FILE..."

# Descomprimir si es necesario
if [[ $BACKUP_FILE == *.gz ]]; then
    gunzip -c $BACKUP_FILE | docker exec -i alertas-mysql mysql \
        -u alertas_user \
        -palertas_password_segura \
        sistema_alertas_cordoba
else
    docker exec -i alertas-mysql mysql \
        -u alertas_user \
        -palertas_password_segura \
        sistema_alertas_cordoba < $BACKUP_FILE
fi

echo "Restauración completada exitosamente"


# ============================================================================
# logs.sh - Script para ver logs de servicios
# ============================================================================
#!/bin/bash

# Mostrar menú
echo "=== Sistema de Logs ==="
echo "1. Backend Spring Boot"
echo "2. MySQL"
echo "3. Python IA"
echo "4. Nginx"
echo "5. Todos los servicios"
echo "6. Salir"
echo ""

read -p "Selecciona una opción: " option

case $option in
    1)
        docker-compose logs -f backend
        ;;
    2)
        docker-compose logs -f mysql
        ;;
    3)
        docker-compose logs -f python-ia
        ;;
    4)
        docker-compose logs -f nginx
        ;;
    5)
        docker-compose logs -f
        ;;
    6)
        exit 0
        ;;
    *)
        echo "Opción inválida"
        exit 1
        ;;
esac


# ============================================================================
# setup.sh - Script de configuración inicial
# ============================================================================
#!/bin/bash

set -e

echo "=== Configuración Inicial del Proyecto ==="
echo ""

# Verificar Java
echo "Verificando Java..."
if command -v java &> /dev/null; then
    JAVA_VERSION=$(java -version 2>&1 | awk -F '"' '/version/ {print $2}')
    echo "✓ Java detectado: $JAVA_VERSION"
else
    echo "✗ Java no encontrado. Instala JDK 17 o superior"
    exit 1
fi

# Verificar Maven
echo "Verificando Maven..."
if command -v mvn &> /dev/null; then
    MVN_VERSION=$(mvn -version | head -1)
    echo "✓ Maven detectado: $MVN_VERSION"
else
    echo "✗ Maven no encontrado. Instalando..."
    # Aquí iría la instalación de Maven
fi

# Verificar MySQL
echo "Verificando MySQL..."
if command -v mysql &> /dev/null; then
    echo "✓ MySQL detectado"
else
    echo "✗ MySQL no encontrado"
fi

# Verificar Python
echo "Verificando Python..."
if command -v python3 &> /dev/null; then
    PYTHON_VERSION=$(python3 --version)
    echo "✓ Python detectado: $PYTHON_VERSION"
else
    echo "✗ Python no encontrado. Instala Python 3.10 o superior"
    exit 1
fi

# Instalar dependencias Python
echo ""
echo "Instalando dependencias Python..."
pip3 install -r python/requirements.txt

# Configurar .env
if [ ! -f .env ]; then
    echo ""
    echo "Creando archivo .env..."
    cp .env.example .env
    echo "✓ Archivo .env creado. Por favor, configúralo con tus valores"
fi

# Crear base de datos
echo ""
read -p "¿Deseas crear la base de datos ahora? (y/N): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo "Creando base de datos..."
    mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS sistema_alertas_cordoba;"
    mysql -u root -p sistema_alertas_cordoba < sql/sistema_alertas_cordoba_sql.sql
    echo "✓ Base de datos creada"
fi

# Entrenar modelo IA
echo ""
read -p "¿Deseas entrenar el modelo de IA ahora? (y/N): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo "Entrenando modelo..."
    cd python && python3 entrenamiento_modelo_ia.py && cd ..
    echo "✓ Modelo entrenado"
fi

# Compilar backend
echo ""
read -p "¿Deseas compilar el backend ahora? (y/N): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo "Compilando backend..."
    mvn clean install -DskipTests
    echo "✓ Backend compilado"
fi

echo ""
echo "=== Configuración completada ==="
echo ""
echo "Próximos pasos:"
echo "1. Configura las variables en el archivo .env"
echo "2. Ejecuta: ./deploy.sh para desplegar con Docker"
echo "   O ejecuta: mvn spring-boot:run para desarrollo local"
echo ""


# ============================================================================
# test.sh - Script para ejecutar tests
# ============================================================================
#!/bin/bash

set -e

echo "=== Ejecutando Tests ==="
echo ""

# Tests unitarios del backend
echo "1. Tests unitarios del backend..."
mvn test

# Tests de integración
echo ""
echo "2. Tests de integración..."
mvn verify

# Coverage
echo ""
echo "3. Generando reporte de cobertura..."
mvn jacoco:report

echo ""
echo "✓ Todos los tests completados"
echo "Reporte de cobertura disponible en: target/site/jacoco/index.html"


# ============================================================================
# monitor.sh - Script de monitorización
# ============================================================================
#!/bin/bash

echo "=== Monitor del Sistema ==="
echo ""

# Función para obtener métricas
get_metrics() {
    echo "=== Estado de Contenedores ==="
    docker-compose ps
    echo ""
    
    echo "=== Uso de CPU y Memoria ==="
    docker stats --no-stream --format "table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}"
    echo ""
    
    echo "=== Logs recientes (últimas 20 líneas) ==="
    docker-compose logs --tail=20
    echo ""
    
    echo "=== Health Checks ==="
    curl -s http://localhost:8080/actuator/health | python3 -m json.tool
    echo ""
}

# Monitorización continua
while true; do
    clear
    get_metrics
    echo "Actualizando en 30 segundos... (Ctrl+C para salir)"
    sleep 30
done
