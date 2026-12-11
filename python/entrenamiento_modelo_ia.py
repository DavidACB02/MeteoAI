"""
============================================================================
SISTEMA DE ALERTAS TEMPRANAS DE INUNDACIONES - CÓRDOBA
Módulo de Entrenamiento del Modelo de Inteligencia Artificial
============================================================================

Este módulo entrena un modelo Random Forest para predecir el nivel de riesgo
de inundación en la provincia de Córdoba basándose en datos meteorológicos,
hidrológicos e históricos.

Autor: Sistema de Alertas Córdoba
Fecha: 2026
Versión: 1.0.3
"""

import pandas as pd
import numpy as np
import joblib
import json
from datetime import datetime
from sklearn.ensemble import RandomForestClassifier
from sklearn.model_selection import train_test_split, cross_val_score, GridSearchCV
from sklearn.preprocessing import StandardScaler, LabelEncoder
from sklearn.metrics import (classification_report, confusion_matrix, 
                             accuracy_score, precision_score, recall_score, 
                             f1_score, roc_auc_score, roc_curve)
import matplotlib.pyplot as plt
import seaborn as sns
import warnings

warnings.filterwarnings('ignore')

# ============================================================================
# CONFIGURACIÓN GLOBAL
# ============================================================================

SEMILLA_ALEATORIA = 42
RUTA_DATOS = './datos/datos_historicos_cordoba.csv'
RUTA_MODELO = './modelo_exportado/modelo_riesgo_inundacion.pkl'
RUTA_SCALER = './modelo_exportado/scaler.pkl'
RUTA_ENCODER = './modelo_exportado/encoder.pkl'
RUTA_METADATA = './modelo_exportado/metadata.json'
RUTA_GRAFICOS = './resultados/'

# Límites geográficos de Córdoba
LIMITES_CORDOBA = {
    'latitud_min': 37.0,
    'latitud_max': 38.7,
    'longitud_min': -5.6,
    'longitud_max': -4.0
}

# ============================================================================
# CLASE PRINCIPAL: ENTRENADOR DEL MODELO
# ============================================================================

class EntrenadorModeloInundaciones:
    """
    Clase para entrenar, validar y exportar el modelo de predicción
    de riesgo de inundaciones.
    """
    
    def __init__(self):
        """
        Inicializa el entrenador con los parámetros necesarios.
        """
        self.modelo = None
        self.scaler = StandardScaler()
        self.encoder = LabelEncoder()
        self.caracteristicas = []
        self.metadata = {}
        
        np.random.seed(SEMILLA_ALEATORIA)
        
        print("=" * 80)
        print("SISTEMA DE PREDICCIÓN DE RIESGO DE INUNDACIONES - CÓRDOBA")
        print("=" * 80)
        print(f"Fecha de entrenamiento: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        print(f"Semilla aleatoria: {SEMILLA_ALEATORIA}\n")
    
    def cargar_datos(self, ruta_archivo):
        """
        Carga y preprocesa los datos históricos.
        
        Args:
            ruta_archivo (str): Ruta al archivo CSV con datos históricos
            
        Returns:
            pd.DataFrame: DataFrame con los datos cargados
        """
        print("1. CARGANDO DATOS HISTÓRICOS")
        print("-" * 80)
        
        try:
            datos = pd.read_csv(ruta_archivo)
            print(f"âœ“ Datos cargados correctamente: {datos.shape[0]} registros")
            
            # Filtrar solo datos de Córdoba
            datos = datos[
                (datos['latitud'] >= LIMITES_CORDOBA['latitud_min']) &
                (datos['latitud'] <= LIMITES_CORDOBA['latitud_max']) &
                (datos['longitud'] >= LIMITES_CORDOBA['longitud_min']) &
                (datos['longitud'] <= LIMITES_CORDOBA['longitud_max'])
            ]
            print(f"✓ Registros dentro de Córdoba: {datos.shape[0]}")
            
            # Mostrar información básica
            print(f"âœ“ Columnas: {datos.shape[1]}")
            print(f"âœ“ Rango temporal: {datos['fecha'].min()} a {datos['fecha'].max()}")
            print(f"✓ Municipios únicos: {datos['municipio'].nunique()}")
            
            # Verificar valores nulos
            nulos = datos.isnull().sum()
            if nulos.sum() > 0:
                print(f"\nâš  Valores nulos detectados:")
                print(nulos[nulos > 0])
            
            return datos
            
        except Exception as e:
            print(f"âœ— Error al cargar datos: {str(e)}")
            raise
    
    def ingenieria_caracteristicas(self, datos):
        """
        Realiza ingeniería de características para mejorar el modelo.
        
        Args:
            datos (pd.DataFrame): DataFrame con los datos originales
            
        Returns:
            pd.DataFrame: DataFrame con características procesadas
        """
        print("\n2. INGENIERÍA DE CARACTERÍSTICAS")
        print("-" * 80)
        
        datos_procesados = datos.copy()
        
        # Características temporales
        if 'fecha' in datos_procesados.columns:
            datos_procesados['fecha'] = pd.to_datetime(datos_procesados['fecha'])
            datos_procesados['mes'] = datos_procesados['fecha'].dt.month
            datos_procesados['dia_anyo'] = datos_procesados['fecha'].dt.dayofyear
            
            # Estación del año
            def obtener_estacion(mes):
                if mes in [12, 1, 2]:
                    return 0  # Invierno
                elif mes in [3, 4, 5]:
                    return 1  # Primavera
                elif mes in [6, 7, 8]:
                    return 2  # Verano
                else:
                    return 3  # Otoño
            
            datos_procesados['estacion'] = datos_procesados['mes'].apply(obtener_estacion)
            print("✓ Características temporales creadas (mes, día del año, estación)")
        
        # Intensidad de lluvia
        if 'precipitacion_acumulada' in datos_procesados.columns:
            datos_procesados['intensidad_lluvia'] = (
                datos_procesados['precipitacion_acumulada'] / 24
            )
            print("âœ“ Intensidad de lluvia calculada")
        
        # Ratio caudal vs. umbral de alerta
        if 'caudal_rio' in datos_procesados.columns and 'caudal_alerta' in datos_procesados.columns:
            datos_procesados['ratio_caudal_alerta'] = (
                datos_procesados['caudal_rio'] / 
                datos_procesados['caudal_alerta'].replace(0, 1)
            )
            print("âœ“ Ratio caudal/alerta calculado")
        
        # Índice de saturación del suelo (simplificado)
        if 'precipitacion_acumulada' in datos_procesados.columns and 'humedad' in datos_procesados.columns:
            datos_procesados['indice_saturacion'] = (
                datos_procesados['precipitacion_acumulada'] * 
                (datos_procesados['humedad'] / 100)
            )
            print("✓ Índice de saturación del suelo calculado")
        
        # Factor topográfico (pendiente y altitud)
        if 'pendiente_terreno' in datos_procesados.columns and 'altitud_zona' in datos_procesados.columns:
            datos_procesados['factor_topografico'] = (
                datos_procesados['pendiente_terreno'] * 
                (200 - datos_procesados['altitud_zona']) / 200
            )
            print("✓ Factor topográfico calculado")
        
        # Riesgo histórico por zona
        if 'eventos_historicos' in datos_procesados.columns:
            datos_procesados['tiene_historial'] = (
                datos_procesados['eventos_historicos'] > 0
            ).astype(int)
            print("âœ“ Indicador de historial de eventos creado")
        
        print(f"✓ Total de características: {datos_procesados.shape[1]}")
        
        return datos_procesados
    
    def preparar_datos(self, datos):
        """
        Prepara los datos para el entrenamiento: selecciona características,
        normaliza y divide en conjuntos de entrenamiento y prueba.
        
        Args:
            datos (pd.DataFrame): DataFrame con datos procesados
            
        Returns:
            tuple: (X_train, X_test, y_train, y_test)
        """
        print("\n3. PREPARACIÓN DE DATOS PARA ENTRENAMIENTO")
        print("-" * 80)
        
        # Selección de características
        self.caracteristicas = [
            'precipitacion_acumulada',
            'intensidad_lluvia',
            'caudal_rio',
            'nivel_embalse',
            'altitud_zona',
            'pendiente_terreno',
            'latitud',
            'longitud',
            'mes',
            'estacion',
            'eventos_historicos',
            'humedad',
            'temperatura',
            'indice_saturacion',
            'ratio_caudal_alerta',
            'factor_topografico',
            'tiene_historial'
        ]
        
        # Verificar que todas las características existen
        caracteristicas_disponibles = [c for c in self.caracteristicas if c in datos.columns]
        if len(caracteristicas_disponibles) < len(self.caracteristicas):
            print("⚠ Algunas características no están disponibles")
            self.caracteristicas = caracteristicas_disponibles
        
        print(f"✓ Características seleccionadas: {len(self.caracteristicas)}")
        for i, caract in enumerate(self.caracteristicas, 1):
            print(f"  {i}. {caract}")
        
        # Extraer X e y
        X = datos[self.caracteristicas].copy()
        y = datos['nivel_riesgo'].copy()
        
        # Manejar valores nulos
        X = X.fillna(X.median())
        
        # Codificar etiquetas (verde=0, amarillo=1, naranja=2, rojo=3)
        mapeo_riesgo = {'verde': 0, 'amarillo': 1, 'naranja': 2, 'rojo': 3}
        if y.dtype == 'object':
            y = y.map(mapeo_riesgo)
        
        print(f"\n✓ Distribución de clases:")
        for nivel, valor in mapeo_riesgo.items():
            cantidad = (y == valor).sum()
            porcentaje = (cantidad / len(y)) * 100
            print(f"  {nivel.capitalize()}: {cantidad} ({porcentaje:.1f}%)")
        
        # Normalizar características
        X_normalizado = self.scaler.fit_transform(X)
        X_normalizado = pd.DataFrame(X_normalizado, columns=self.caracteristicas)
        
        print("\n✓ Características normalizadas con StandardScaler")
        
        # Dividir en entrenamiento y prueba (80-20)
        X_train, X_test, y_train, y_test = train_test_split(
            X_normalizado, y, 
            test_size=0.20, 
            random_state=SEMILLA_ALEATORIA,
            stratify=y
        )
        
        print(f"âœ“ Datos divididos:")
        print(f"  Entrenamiento: {X_train.shape[0]} registros ({(len(X_train)/len(X))*100:.1f}%)")
        print(f"  Prueba: {X_test.shape[0]} registros ({(len(X_test)/len(X))*100:.1f}%)")
        
        return X_train, X_test, y_train, y_test
    
    def entrenar_modelo(self, X_train, y_train):
        """
        Entrena el modelo Random Forest con optimización de hiperparámetros.
        
        Args:
            X_train: Características de entrenamiento
            y_train: Etiquetas de entrenamiento
        """
        print("\n4. ENTRENAMIENTO DEL MODELO")
        print("-" * 80)
        
        # Búsqueda de hiperparámetros óptimos
        print("Buscando hiperparámetros óptimos...")
        
        parametros = {
            'n_estimators': [100, 200, 300],
            'max_depth': [10, 20, 30, None],
            'min_samples_split': [2, 5, 10],
            'min_samples_leaf': [1, 2, 4],
            'max_features': ['sqrt', 'log2'],
            'class_weight': ['balanced', 'balanced_subsample']
        }
        
        modelo_base = RandomForestClassifier(random_state=SEMILLA_ALEATORIA)
        
        busqueda = GridSearchCV(
            estimator=modelo_base,
            param_grid=parametros,
            cv=5,
            scoring='recall_macro',  # Priorizar recall
            n_jobs=-1,
            verbose=1
        )
        
        busqueda.fit(X_train, y_train)
        
        self.modelo = busqueda.best_estimator_
        
        print(f"\nâœ“ Modelo entrenado con Random Forest")
        print(f"✓ Mejores hiperparámetros encontrados:")
        for param, valor in busqueda.best_params_.items():
            print(f"  {param}: {valor}")
        
        # Validación cruzada
        print("\nRealizando validación cruzada (5-fold)...")
        scores_cv = cross_val_score(
            self.modelo, X_train, y_train, 
            cv=5, 
            scoring='recall_macro'
        )
        
        print(f"✓ Recall promedio (validación cruzada): {scores_cv.mean():.4f} (+/- {scores_cv.std():.4f})")
    
    def evaluar_modelo(self, X_test, y_test):
        """
        Evalúa el modelo en el conjunto de prueba y genera métricas.
        
        Args:
            X_test: Características de prueba
            y_test: Etiquetas de prueba
            
        Returns:
            dict: Diccionario con las métricas del modelo
        """
        print("\n5. EVALUACIÓN DEL MODELO")
        print("-" * 80)
        
        # Predicciones
        y_pred = self.modelo.predict(X_test)
        y_pred_proba = self.modelo.predict_proba(X_test)
        
        # Métricas generales
        accuracy = accuracy_score(y_test, y_pred)
        precision_macro = precision_score(y_test, y_pred, average='macro')
        recall_macro = recall_score(y_test, y_pred, average='macro')
        f1_macro = f1_score(y_test, y_pred, average='macro')
        
        print("MÉTRICAS GENERALES:")
        print(f"  Exactitud (Accuracy): {accuracy:.4f}")
        print(f"  Precisión (Macro): {precision_macro:.4f}")
        print(f"  Recall (Macro): {recall_macro:.4f}")
        print(f"  F1-Score (Macro): {f1_macro:.4f}")
        
        # Reporte de clasificación detallado
        nombres_clases = ['Verde', 'Amarillo', 'Naranja', 'Rojo']
        print("\nREPORTE DE CLASIFICACIÓN POR CLASE:")
        print(classification_report(y_test, y_pred, target_names=nombres_clases))
        
        # Matriz de confusión
        cm = confusion_matrix(y_test, y_pred)
        print("\nMATRIZ DE CONFUSIÓN:")
        print(cm)
        
        # Importancia de características
        importancias = pd.DataFrame({
            'caracteristica': self.caracteristicas,
            'importancia': self.modelo.feature_importances_
        }).sort_values('importancia', ascending=False)
        
        print("\nIMPORTANCIA DE CARACTERÍSTICAS (Top 10):")
        for idx, row in importancias.head(10).iterrows():
            print(f"  {row['caracteristica']}: {row['importancia']:.4f}")
        
        # Guardar métricas
        metricas = {
            'accuracy': float(accuracy),
            'precision_macro': float(precision_macro),
            'recall_macro': float(recall_macro),
            'f1_macro': float(f1_macro),
            'matriz_confusion': cm.tolist(),
            'importancia_caracteristicas': importancias.to_dict('records')
        }
        
        # Visualizaciones
        self._generar_visualizaciones(y_test, y_pred, cm, importancias)
        
        return metricas
    
    def _generar_visualizaciones(self, y_test, y_pred, cm, importancias):
        """
        Genera visualizaciones de los resultados del modelo.
        
        Args:
            y_test: Etiquetas reales
            y_pred: Etiquetas predichas
            cm: Matriz de confusión
            importancias: DataFrame con importancia de características
        """
        print("\n6. GENERANDO VISUALIZACIONES")
        print("-" * 80)
        
        # Configuración de estilo
        sns.set_style("whitegrid")
        plt.rcParams['figure.figsize'] = (12, 8)
        
        # 1. Matriz de confusión
        plt.figure(figsize=(10, 8))
        sns.heatmap(cm, annot=True, fmt='d', cmap='Blues', 
                   xticklabels=['Verde', 'Amarillo', 'Naranja', 'Rojo'],
                   yticklabels=['Verde', 'Amarillo', 'Naranja', 'Rojo'])
        plt.title('Matriz de Confusión - Modelo de Predicción de Riesgo', fontsize=14, fontweight='bold')
        plt.ylabel('Valor Real')
        plt.xlabel('Valor Predicho')
        plt.tight_layout()
        plt.savefig(f'{RUTA_GRAFICOS}matriz_confusion.png', dpi=300)
        print("✓ Matriz de confusión guardada")
        
        # 2. Importancia de características
        plt.figure(figsize=(12, 8))
        top_15 = importancias.head(15)
        plt.barh(top_15['caracteristica'], top_15['importancia'], color='steelblue')
        plt.xlabel('Importancia')
        plt.title('Top 15 Características Más Importantes', fontsize=14, fontweight='bold')
        plt.gca().invert_yaxis()
        plt.tight_layout()
        plt.savefig(f'{RUTA_GRAFICOS}importancia_caracteristicas.png', dpi=300)
        print("✓ Gráfico de importancia de características guardado")
        
        # 3. Distribución de predicciones
        plt.figure(figsize=(10, 6))
        valores, conteos = np.unique(y_pred, return_counts=True)
        nombres = ['Verde', 'Amarillo', 'Naranja', 'Rojo']
        colores = ['green', 'yellow', 'orange', 'red']
        plt.bar([nombres[v] for v in valores], conteos, color=[colores[v] for v in valores], alpha=0.7)
        plt.title('Distribución de Predicciones del Modelo', fontsize=14, fontweight='bold')
        plt.xlabel('Nivel de Riesgo')
        plt.ylabel('Frecuencia')
        plt.tight_layout()
        plt.savefig(f'{RUTA_GRAFICOS}distribucion_predicciones.png', dpi=300)
        print("✓ Gráfico de distribución de predicciones guardado")
        
        plt.close('all')
    
    def exportar_modelo(self, metricas):
        """
        Exporta el modelo entrenado y sus componentes.
        
        Args:
            metricas (dict): Diccionario con las métricas del modelo
        """
        print("\n7. EXPORTANDO MODELO")
        print("-" * 80)
        
        # Guardar modelo
        joblib.dump(self.modelo, RUTA_MODELO)
        print(f"âœ“ Modelo guardado en: {RUTA_MODELO}")
        
        # Guardar scaler
        joblib.dump(self.scaler, RUTA_SCALER)
        print(f"âœ“ Scaler guardado en: {RUTA_SCALER}")
        
        # Guardar metadata
        self.metadata = {
            'version': '1.0.3',
            'fecha_entrenamiento': datetime.now().strftime('%Y-%m-%d %H:%M:%S'),
            'caracteristicas': self.caracteristicas,
            'clases': ['verde', 'amarillo', 'naranja', 'rojo'],
            'metricas': metricas,
            'limites_geograficos': LIMITES_CORDOBA,
            'hiperparametros': {
                'n_estimators': int(self.modelo.n_estimators),
                'max_depth': int(self.modelo.max_depth) if self.modelo.max_depth else None,
                'min_samples_split': int(self.modelo.min_samples_split),
                'min_samples_leaf': int(self.modelo.min_samples_leaf)
            }
        }
        
        with open(RUTA_METADATA, 'w', encoding='utf-8') as f:
            json.dump(self.metadata, f, indent=4, ensure_ascii=False)
        
        print(f"âœ“ Metadata guardada en: {RUTA_METADATA}")
        print("\n✓ Exportación completada exitosamente")
    
    def ejecutar_pipeline_completo(self, ruta_datos):
        """
        Ejecuta el pipeline completo de entrenamiento.
        
        Args:
            ruta_datos (str): Ruta al archivo de datos
        """
        # 1. Cargar datos
        datos = self.cargar_datos(ruta_datos)
        
        # 2. Ingeniería de características
        datos_procesados = self.ingenieria_caracteristicas(datos)
        
        # 3. Preparar datos
        X_train, X_test, y_train, y_test = self.preparar_datos(datos_procesados)
        
        # 4. Entrenar modelo
        self.entrenar_modelo(X_train, y_train)
        
        # 5. Evaluar modelo
        metricas = self.evaluar_modelo(X_test, y_test)
        
        # 6. Exportar modelo
        self.exportar_modelo(metricas)
        
        print("\n" + "=" * 80)
        print("ENTRENAMIENTO COMPLETADO EXITOSAMENTE")
        print("=" * 80)
        print(f"Recall Macro: {metricas['recall_macro']:.4f}")
        print(f"F1-Score Macro: {metricas['f1_macro']:.4f}")
        print(f"Modelo listo para integración con el backend")
        print("=" * 80)


# ============================================================================
# CLASE: PREDICTOR (para uso en producción)
# ============================================================================

class PredictorRiesgoInundacion:
    """
    Clase para realizar predicciones usando el modelo entrenado.
    Pensada para ser integrada en el backend Spring Boot.
    """
    
    def __init__(self):
        """
        Carga el modelo y componentes entrenados.
        """
        self.modelo = joblib.load(RUTA_MODELO)
        self.scaler = joblib.load(RUTA_SCALER)
        
        with open(RUTA_METADATA, 'r', encoding='utf-8') as f:
            self.metadata = json.load(f)
        
        self.caracteristicas = self.metadata['caracteristicas']
        self.clases = self.metadata['clases']
    
    def predecir(self, datos_entrada):
        """
        Realiza una predicción de riesgo.
        
        Args:
            datos_entrada (dict): Diccionario con las características de entrada
            
        Returns:
            dict: Diccionario con la predicción y probabilidades
        """
        # Validar ubicación
        if not self._validar_ubicacion(datos_entrada.get('latitud'), datos_entrada.get('longitud')):
            return {
                'nivel_riesgo': 'verde',
                'probabilidad': 0.0,
                'confianza': 0.0,
                'fuera_de_zona': True,
                'mensaje': 'Ubicación fuera de la provincia de Córdoba'
            }
        
        # Preparar características
        X = pd.DataFrame([datos_entrada])[self.caracteristicas]
        X = X.fillna(0)
        X_normalizado = self.scaler.transform(X)
        
        # Predecir
        prediccion = self.modelo.predict(X_normalizado)[0]
        probabilidades = self.modelo.predict_proba(X_normalizado)[0]
        
        nivel_riesgo = self.clases[prediccion]
        probabilidad = float(probabilidades[prediccion])
        confianza = float(np.max(probabilidades))
        
        return {
            'nivel_riesgo': nivel_riesgo,
            'probabilidad': probabilidad,
            'confianza': confianza,
            'probabilidades_todas': {
                clase: float(prob) 
                for clase, prob in zip(self.clases, probabilidades)
            },
            'fuera_de_zona': False,
            'version_modelo': self.metadata['version']
        }
    
    def _validar_ubicacion(self, latitud, longitud):
        """
        Valida que las coordenadas estén dentro de Córdoba.
        
        Args:
            latitud (float): Latitud
            longitud (float): Longitud
            
        Returns:
            bool: True si está dentro de los límites
        """
        limites = self.metadata['limites_geograficos']
        return (limites['latitud_min'] <= latitud <= limites['latitud_max'] and
                limites['longitud_min'] <= longitud <= limites['longitud_max'])


# ============================================================================
# FUNCIÓN PRINCIPAL
# ============================================================================

def main():
    """
    Función principal para ejecutar el entrenamiento.
    """
    try:
        entrenador = EntrenadorModeloInundaciones()
        entrenador.ejecutar_pipeline_completo(RUTA_DATOS)
        
    except Exception as e:
        print(f"\nâœ— ERROR: {str(e)}")
        import traceback
        traceback.print_exc()


if __name__ == '__main__':
    main()
