"""
Tests del motor de IA de MeteoAI.

Ejecución:
    cd python && python3 -m pytest tests/ -v

Autor: David Alberto Cruz Barranco
"""
import json
import sys
from pathlib import Path
from unittest.mock import patch, MagicMock

import pytest

# Importar el módulo a testear
sys.path.insert(0, str(Path(__file__).parent.parent))
import predictor_produccion as predictor


class TestValidacionGeografica:
    """Verifica que el sistema rechaza coordenadas fuera de Córdoba."""

    def test_coordenadas_centro_cordoba_son_validas(self):
        assert predictor.es_zona_cordoba(37.88, -4.78) is True

    def test_coordenadas_palma_del_rio_son_validas(self):
        assert predictor.es_zona_cordoba(37.70, -5.27) is True

    def test_coordenadas_madrid_son_invalidas(self):
        assert predictor.es_zona_cordoba(40.41, -3.70) is False

    def test_coordenadas_sevilla_son_invalidas(self):
        assert predictor.es_zona_cordoba(37.39, -5.99) is False  # fuera por longitud

    def test_coordenadas_fuera_por_latitud_norte(self):
        assert predictor.es_zona_cordoba(39.0, -4.5) is False

    def test_coordenadas_fuera_por_longitud_oeste(self):
        assert predictor.es_zona_cordoba(37.5, -6.0) is False

    def test_limites_exactos_son_validos(self):
        assert predictor.es_zona_cordoba(37.0, -5.6) is True
        assert predictor.es_zona_cordoba(38.7, -4.0) is True


class TestCaracteristicasDerivadas:
    """Verifica el cálculo de las features derivadas."""

    def test_ratio_precip_caudal_normal(self):
        datos = {
            'precipitacionAcumulada': 50.0,
            'caudalRio': 100.0,
            'nivelEmbalse': 80.0,
            'intensidadLluvia': 5.0,
            'mes': 11,
        }
        derivadas = predictor.calcular_caracteristicas_derivadas(datos)
        # 50 / (100 + 1) ≈ 0.495
        assert abs(derivadas['ratio_precip_caudal'] - 0.495) < 0.01

    def test_saturacion_embalse(self):
        datos = {
            'precipitacionAcumulada': 0,
            'caudalRio': 0,
            'nivelEmbalse': 75.0,
            'intensidadLluvia': 0,
            'mes': 6,
        }
        derivadas = predictor.calcular_caracteristicas_derivadas(datos)
        assert derivadas['saturacion_embalse'] == 0.75

    def test_temporada_lluvias_noviembre(self):
        datos = {
            'precipitacionAcumulada': 0, 'caudalRio': 0,
            'nivelEmbalse': 0, 'intensidadLluvia': 0,
            'mes': 11
        }
        derivadas = predictor.calcular_caracteristicas_derivadas(datos)
        assert derivadas['es_temporada_lluvias'] == 1

    def test_no_es_temporada_lluvias_julio(self):
        datos = {
            'precipitacionAcumulada': 0, 'caudalRio': 0,
            'nivelEmbalse': 0, 'intensidadLluvia': 0,
            'mes': 7
        }
        derivadas = predictor.calcular_caracteristicas_derivadas(datos)
        assert derivadas['es_temporada_lluvias'] == 0

    def test_division_por_cero_protegida(self):
        """Si caudalRio es 0, no debe haber división por cero."""
        datos = {
            'precipitacionAcumulada': 50,
            'caudalRio': 0.0,
            'nivelEmbalse': 0, 'intensidadLluvia': 0,
            'mes': 6
        }
        derivadas = predictor.calcular_caracteristicas_derivadas(datos)
        assert derivadas['ratio_precip_caudal'] == 50.0


class TestPrediccion:
    """Tests de inferencia con modelo mockeado."""

    @patch('predictor_produccion.cargar_modelo')
    def test_prediccion_fuera_cordoba_devuelve_error(self, mock_modelo):
        datos = {
            'latitud': 40.41,
            'longitud': -3.70,
            'precipitacionAcumulada': 80,
            'caudalRio': 1000,
            'nivelEmbalse': 95,
            'intensidadLluvia': 25,
        }
        resultado = predictor.predecir(datos)
        assert 'error' in resultado
        assert 'fuera del ámbito' in resultado['error'].lower()
        mock_modelo.assert_not_called()  # No debe ni cargar el modelo

    @patch('predictor_produccion.cargar_modelo')
    def test_prediccion_zona_valida_devuelve_nivel(self, mock_cargar):
        # Mock del modelo y escalador
        mock_modelo = MagicMock()
        mock_modelo.predict.return_value = [3]  # ROJO
        mock_modelo.predict_proba.return_value = [[0.05, 0.10, 0.20, 0.65]]
        mock_modelo.feature_importances_ = [0.1, 0.05, 0.2, 0.15] + [0.02] * 14

        mock_escalador = MagicMock()
        mock_escalador.transform.return_value = [[0.0] * 18]

        mock_cargar.return_value = (mock_modelo, mock_escalador)

        datos = {
            'latitud': 37.7,
            'longitud': -5.27,
            'precipitacionAcumulada': 80,
            'caudalRio': 1000,
            'nivelEmbalse': 95,
            'intensidadLluvia': 25,
            'altitudZona': 56, 'pendienteTerreno': 1.2,
            'mes': 11, 'estacion': 4,
            'eventosHistoricos': 5,
        }

        resultado = predictor.predecir(datos)

        assert resultado['nivelRiesgo'] == 'ROJO'
        assert resultado['nivelIndice'] == 3
        assert 'confianza' in resultado
        assert 'factoresPrincipales' in resultado
        assert len(resultado['factoresPrincipales']) == 3


class TestCodificacionNiveles:
    """Verifica el mapeo numérico ↔ texto."""

    def test_mapeo_completo(self):
        assert predictor.NIVELES[0] == 'VERDE'
        assert predictor.NIVELES[1] == 'AMARILLO'
        assert predictor.NIVELES[2] == 'NARANJA'
        assert predictor.NIVELES[3] == 'ROJO'

    def test_son_4_niveles_exactos(self):
        assert len(predictor.NIVELES) == 4


if __name__ == '__main__':
    pytest.main([__file__, '-v'])
