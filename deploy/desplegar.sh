#!/bin/bash
# =============================================================
# MeteoAI - Script de despliegue completo
# Despliega todo el sistema en una VM Ubuntu 24.04 LTS limpia
# Tiempo estimado: 60-90 minutos
# 
# Uso: sudo bash desplegar.sh
# 
# Autor: David Alberto Cruz Barranco
# =============================================================

set -e  # Abortar al primer error

# === Colores para la salida ===
ROJO='\033[0;31m'
VERDE='\033[0;32m'
AZUL='\033[0;34m'
AMARILLO='\033[1;33m'
NC='\033[0m' # No Color

# === Configuración ===
DIR_BASE="/root/alertas-cordoba"
DIR_BACKEND="$DIR_BASE/backend"
DIR_PYTHON="$DIR_BASE/python"
DIR_WEB="$DIR_BASE/web"
DIR_LOGS="$DIR_BASE/logs"
DIR_BACKUP="$DIR_BASE/backup"

DB_NOMBRE="alertas_cordoba"
DB_USER="alertas_user"
DB_PASS="AlertasCordoba2026"

# === Funciones ===
log() {
    echo -e "${AZUL}[$(date '+%H:%M:%S')]${NC} $1"
}

ok() {
    echo -e "${VERDE}[OK]${NC} $1"
}

aviso() {
    echo -e "${AMARILLO}[AVISO]${NC} $1"
}

error() {
    echo -e "${ROJO}[ERROR]${NC} $1"
    exit 1
}

verificar_root() {
    if [[ $EUID -ne 0 ]]; then
        error "Este script debe ejecutarse como root o con sudo"
    fi
}

verificar_sistema() {
    if ! grep -q "Ubuntu 24" /etc/os-release; then
        aviso "Este script está diseñado para Ubuntu 24.04 LTS"
    fi
}

# === FASE 1: Preparación del sistema ===
fase1_preparar() {
    log "FASE 1/8: Preparación del sistema"

    apt update -qq
    apt upgrade -y -qq
    apt install -y -qq \
        curl wget unzip git build-essential ca-certificates \
        software-properties-common

    timedatectl set-timezone Europe/Madrid
    
    mkdir -p "$DIR_BASE" "$DIR_BACKEND" "$DIR_PYTHON" "$DIR_WEB" "$DIR_LOGS" "$DIR_BACKUP"
    mkdir -p /etc/meteoai /var/log/meteoai

    ok "Sistema preparado"
}

# === FASE 2: Firewall ===
fase2_firewall() {
    log "FASE 2/8: Configuración del firewall"

    ufw --force default deny incoming
    ufw --force default allow outgoing
    ufw allow 22/tcp comment 'SSH'
    ufw allow 80/tcp comment 'HTTP'
    ufw allow 443/tcp comment 'HTTPS'
    ufw --force enable

    ok "Firewall configurado"
}

# === FASE 3: Java 17 + Maven ===
fase3_java() {
    log "FASE 3/8: Instalando Java 17 y Maven"

    apt install -y -qq openjdk-17-jdk maven
    
    if ! grep -q "JAVA_HOME" /etc/environment; then
        echo 'JAVA_HOME="/usr/lib/jvm/java-17-openjdk-amd64"' >> /etc/environment
    fi

    java -version 2>&1 | grep -q '17\.' || error "Java 17 no se instaló correctamente"
    mvn -v 2>&1 | grep -q 'Apache Maven' || error "Maven no se instaló correctamente"

    ok "Java 17 y Maven OK"
}

# === FASE 4: Python ===
fase4_python() {
    log "FASE 4/8: Instalando Python y entorno virtual"

    apt install -y -qq python3 python3-pip python3-venv python3-dev

    cd "$DIR_PYTHON"
    if [ ! -d "venv_alertas" ]; then
        python3 -m venv venv_alertas
    fi

    source venv_alertas/bin/activate
    pip install --quiet --upgrade pip

    if [ -f "$DIR_PYTHON/requirements.txt" ]; then
        pip install --quiet -r "$DIR_PYTHON/requirements.txt"
    else
        pip install --quiet \
            flask==3.0.0 flask-cors==4.0.0 \
            scikit-learn==1.3.2 pandas==2.1.4 numpy==1.26.2 \
            joblib==1.3.2 requests==2.31.0 \
            mysql-connector-python==8.2.0 \
            matplotlib==3.8.2 seaborn==0.13.0 \
            schedule==1.2.0 PyJWT==2.8.0
        pip freeze > requirements.txt
    fi

    deactivate
    ok "Python OK"
}

# === FASE 5: MySQL ===
fase5_mysql() {
    log "FASE 5/8: Instalando y configurando MySQL"

    apt install -y -qq mysql-server
    systemctl enable --now mysql

    # Crear BD y usuario
    mysql -u root <<EOF
CREATE DATABASE IF NOT EXISTS $DB_NOMBRE 
    CHARACTER SET utf8mb4 COLLATE utf8mb4_spanish_ci;
CREATE USER IF NOT EXISTS '$DB_USER'@'localhost' IDENTIFIED BY '$DB_PASS';
GRANT ALL PRIVILEGES ON $DB_NOMBRE.* TO '$DB_USER'@'localhost';
FLUSH PRIVILEGES;
EOF

    # Importar esquema si está disponible
    if [ -f "$DIR_BASE/sql/sistema_alertas_cordoba_sql.sql" ]; then
        mysql -u "$DB_USER" -p"$DB_PASS" "$DB_NOMBRE" < \
            "$DIR_BASE/sql/sistema_alertas_cordoba_sql.sql"
        ok "Esquema BD importado"
    else
        aviso "No se encontró el script SQL. Importarlo manualmente"
    fi

    ok "MySQL OK"
}

# === FASE 6: nginx + TLS ===
fase6_nginx() {
    log "FASE 6/8: Instalando y configurando nginx"

    apt install -y -qq nginx

    # Generar certificado autofirmado si no existe
    if [ ! -f "/etc/ssl/certs/meteoai.crt" ]; then
        openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
            -keyout /etc/ssl/private/meteoai.key \
            -out /etc/ssl/certs/meteoai.crt \
            -subj "/C=ES/ST=Andalucia/L=Cordoba/O=MeteoAI/CN=meteoai.local" \
            2>/dev/null
        chmod 600 /etc/ssl/private/meteoai.key
        ok "Certificado TLS generado"
    fi

    # Copiar configuración nginx si está disponible
    if [ -f "$DIR_BASE/deploy/nginx-meteoai.conf" ]; then
        cp "$DIR_BASE/deploy/nginx-meteoai.conf" /etc/nginx/sites-available/meteoai
        ln -sf /etc/nginx/sites-available/meteoai /etc/nginx/sites-enabled/
        rm -f /etc/nginx/sites-enabled/default
        nginx -t && systemctl reload nginx
        ok "nginx configurado"
    else
        aviso "No se encontró nginx-meteoai.conf"
    fi
}

# === FASE 7: Variables de entorno y secretos ===
fase7_secretos() {
    log "FASE 7/8: Configurando secretos"

    if [ ! -f "/etc/meteoai/secrets.env" ]; then
        # Generar JWT secret aleatorio
        JWT_SECRET=$(openssl rand -base64 64 | tr -d '\n')

        cat > /etc/meteoai/secrets.env <<EOF
DB_USER=$DB_USER
DB_PASS=$DB_PASS
JWT_SECRET=$JWT_SECRET
AEMET_API_KEY=PENDIENTE_DE_CONFIGURAR
GOOGLE_MAPS_API_KEY=PENDIENTE_DE_CONFIGURAR
EOF
        chmod 600 /etc/meteoai/secrets.env
        ok "secrets.env creado"
    else
        aviso "secrets.env ya existe, no se sobrescribe"
    fi
}

# === FASE 8: Servicios systemd ===
fase8_servicios() {
    log "FASE 8/8: Instalando servicios systemd"

    if [ -d "$DIR_BASE/deploy" ]; then
        cp "$DIR_BASE/deploy/meteoai-backend.service" /etc/systemd/system/ 2>/dev/null || true
        cp "$DIR_BASE/deploy/meteoai-alertas.service" /etc/systemd/system/ 2>/dev/null || true
        cp "$DIR_BASE/deploy/meteoai-web.service"     /etc/systemd/system/ 2>/dev/null || true

        systemctl daemon-reload

        for svc in meteoai-backend meteoai-alertas meteoai-web; do
            if [ -f "/etc/systemd/system/$svc.service" ]; then
                systemctl enable "$svc"
                systemctl start  "$svc" || aviso "No se pudo iniciar $svc"
            fi
        done

        ok "Servicios systemd activos"
    else
        aviso "No se encontraron archivos .service. Configurar manualmente"
    fi
}

# === Programar backup automático ===
configurar_backup() {
    log "Configurando backup automático diario (3:00 AM)"

    cat > /usr/local/bin/backup_meteoai.sh <<'EOF'
#!/bin/bash
FECHA=$(date +%Y%m%d_%H%M%S)
DESTINO="/root/alertas-cordoba/backup"
mkdir -p "$DESTINO"
mysqldump -u alertas_user -pAlertasCordoba2026 alertas_cordoba | \
    gzip > "$DESTINO/alertas_cordoba_$FECHA.sql.gz"
find "$DESTINO" -name "alertas_cordoba_*.sql.gz" -type f -mtime +14 -delete
EOF
    chmod +x /usr/local/bin/backup_meteoai.sh

    echo "0 3 * * * root /usr/local/bin/backup_meteoai.sh >> /var/log/meteoai/backup.log 2>&1" \
        > /etc/cron.d/backup_meteoai

    ok "Backup automático configurado"
}

# === Configurar logrotate ===
configurar_logrotate() {
    log "Configurando rotación de logs"

    cat > /etc/logrotate.d/meteoai <<EOF
$DIR_LOGS/*.log {
    daily
    rotate 30
    compress
    delaycompress
    missingok
    notifempty
    create 644 root root
    postrotate
        systemctl reload meteoai-backend > /dev/null 2>&1 || true
        systemctl reload meteoai-alertas > /dev/null 2>&1 || true
    endscript
}
EOF
    ok "logrotate configurado"
}

# === MAIN ===
main() {
    clear
    cat <<'BANNER'

   __  __      _              _    ___ 
  |  \/  | ___| |_ ___  ___  / \  |_ _|
  | |\/| |/ _ \ __/ _ \/ _ \/ _ \  | | 
  | |  | |  __/ ||  __/ (_) / ___ \ | | 
  |_|  |_|\___|\__\___|\___/_/   \_\___|

  Sistema Inteligente de Alertas Tempranas
  Provincia de Córdoba — David Cruz Barranco
  Despliegue automatizado v1.0
  
BANNER

    verificar_root
    verificar_sistema

    fase1_preparar
    fase2_firewall
    fase3_java
    fase4_python
    fase5_mysql
    fase6_nginx
    fase7_secretos
    fase8_servicios
    configurar_backup
    configurar_logrotate

    echo ""
    echo -e "${VERDE}===========================================${NC}"
    echo -e "${VERDE}     DESPLIEGUE COMPLETADO CON ÉXITO${NC}"
    echo -e "${VERDE}===========================================${NC}"
    echo ""
    echo "Próximos pasos:"
    echo "  1. Editar /etc/meteoai/secrets.env y rellenar las claves de AEMET y Google Maps"
    echo "  2. Compilar el backend: cd $DIR_BACKEND && mvn clean package -DskipTests"
    echo "  3. Reiniciar servicios: systemctl restart meteoai-backend meteoai-alertas"
    echo "  4. Comprobar estado: systemctl status meteoai-backend"
    echo "  5. Ver logs: tail -f $DIR_LOGS/backend.log"
    echo ""
    echo "URLs:"
    echo "  - Panel público:  https://$(hostname -I | awk '{print $1}')/"
    echo "  - Panel admin:    https://$(hostname -I | awk '{print $1}')/admin.html"
    echo "  - API REST:       https://$(hostname -I | awk '{print $1}')/api/"
    echo "  - Swagger UI:     https://$(hostname -I | awk '{print $1}')/api/swagger-ui.html"
    echo ""
}

main "$@"
