# =============================================================
# MeteoAI - Makefile
# Simplifica tareas comunes de compilación, ejecución y tests
# 
# Uso:
#   make help        # ver comandos disponibles
#   make backend     # compilar backend
#   make tests       # ejecutar todos los tests
#   make desplegar   # despliegue completo
# =============================================================

.PHONY: help backend tests desplegar limpiar reiniciar logs estado

# Colores
ROJO := \033[0;31m
VERDE := \033[0;32m
AZUL := \033[0;34m
NC := \033[0m

help:
	@echo ""
	@echo "$(AZUL)MeteoAI - Comandos disponibles$(NC)"
	@echo ""
	@echo "  $(VERDE)make backend$(NC)        - Compilar backend Spring Boot"
	@echo "  $(VERDE)make ia-entrenar$(NC)    - Entrenar el modelo de IA"
	@echo "  $(VERDE)make tests$(NC)          - Ejecutar todos los tests"
	@echo "  $(VERDE)make tests-backend$(NC)  - Tests del backend (JUnit)"
	@echo "  $(VERDE)make desplegar$(NC)      - Despliegue completo"
	@echo "  $(VERDE)make reiniciar$(NC)      - Reiniciar todos los servicios"
	@echo "  $(VERDE)make logs$(NC)           - Ver logs en tiempo real"
	@echo "  $(VERDE)make estado$(NC)         - Estado de los servicios"
	@echo "  $(VERDE)make limpiar$(NC)        - Limpiar archivos generados"
	@echo ""

backend:
	@echo "$(AZUL)Compilando backend Spring Boot...$(NC)"
	cd backend && mvn clean package -DskipTests
	@echo "$(VERDE)JAR generado en backend/target/$(NC)"

ia-entrenar:
	@echo "$(AZUL)Entrenando modelo de IA...$(NC)"
	cd python && \
		. venv_alertas/bin/activate && \
		python3 entrenamiento_modelo_ia.py
	@echo "$(VERDE)Modelo entrenado$(NC)"

tests-backend:
	@echo "$(AZUL)Ejecutando tests del backend...$(NC)"
	cd backend && mvn test

tests-android:
	@echo "$(AZUL)Ejecutando tests de Android...$(NC)"
	cd android && ./gradlew test

tests-python:
	@echo "$(AZUL)Ejecutando tests del motor IA...$(NC)"
	cd python && \
		. venv_alertas/bin/activate && \
		python3 -m pytest tests/

tests: tests-backend tests-android tests-python
	@echo "$(VERDE)Todos los tests completados$(NC)"

desplegar:
	@echo "$(AZUL)Iniciando despliegue completo...$(NC)"
	sudo bash deploy/desplegar.sh

reiniciar:
	@echo "$(AZUL)Reiniciando servicios...$(NC)"
	sudo systemctl restart meteoai-backend meteoai-alertas meteoai-web nginx
	@echo "$(VERDE)Servicios reiniciados$(NC)"

logs:
	@echo "$(AZUL)Logs en tiempo real (Ctrl+C para salir)$(NC)"
	sudo tail -f /root/alertas-cordoba/logs/*.log

estado:
	@echo "$(AZUL)Estado de servicios:$(NC)"
	@for svc in meteoai-backend meteoai-alertas meteoai-web mysql nginx; do \
		echo -n "  $$svc: "; \
		systemctl is-active $$svc; \
	done

limpiar:
	@echo "$(AZUL)Limpiando...$(NC)"
	cd backend && mvn clean
	rm -rf python/__pycache__ python/**/__pycache__
	rm -f python/*.pyc
	@echo "$(VERDE)Limpieza completada$(NC)"

git-status:
	@git status --short

git-stats:
	@echo "$(AZUL)Estadísticas del repositorio:$(NC)"
	@echo -n "  Commits totales: "; git rev-list --count HEAD
	@echo -n "  Líneas de código: "
	@find . -name '*.java' -o -name '*.kt' -o -name '*.py' -o -name '*.html' -o -name '*.css' -o -name '*.js' | xargs wc -l 2>/dev/null | tail -1 | awk '{print $$1}'
