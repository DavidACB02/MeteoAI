/* =============================================================
   MeteoAI - Aplicación del panel público
   ============================================================= */

(function () {
    'use strict';

    const API_BASE = window.location.origin + '/ia';
    const API_LOCAL = '/api';
    let graficoNiveles = null;

    /* === Carga inicial === */
    document.addEventListener('DOMContentLoaded', () => {
        cargarEstadisticas();
        cargarAlertas();
        configurarChat();

        // Refresco automático cada 30s
        setInterval(() => {
            cargarEstadisticas();
            cargarAlertas();
        }, 30000);
    });

    /* === KPIs y gráfico === */
    async function cargarEstadisticas() {
        try {
            const respuesta = await fetch(`${API_BASE}/api/estadisticas`);
            if (!respuesta.ok) throw new Error('Error en la respuesta');
            const datos = await respuesta.json();

            document.getElementById('kpi-rojo').textContent = datos.critico ?? 0;
            document.getElementById('kpi-naranja').textContent = datos.elevado ?? 0;
            document.getElementById('kpi-amarillo').textContent = datos.moderado ?? 0;
            document.getElementById('kpi-verde').textContent = datos.normal ?? 0;

            actualizarGrafico(datos);
        } catch (err) {
            console.error('Error cargando estadísticas:', err);
        }
    }

    function actualizarGrafico(datos) {
        const ctx = document.getElementById('grafico-niveles');
        if (!ctx) return;

        const datasets = {
            labels: ['Crítico', 'Elevado', 'Moderado', 'Normal'],
            datasets: [{
                data: [
                    datos.critico ?? 0,
                    datos.elevado ?? 0,
                    datos.moderado ?? 0,
                    datos.normal ?? 0,
                ],
                backgroundColor: ['#EF4444', '#FB923C', '#FACC15', '#22C55E'],
                borderWidth: 0,
            }],
        };

        if (graficoNiveles) {
            graficoNiveles.data = datasets;
            graficoNiveles.update();
        } else {
            graficoNiveles = new Chart(ctx, {
                type: 'doughnut',
                data: datasets,
                options: {
                    responsive: true,
                    plugins: {
                        legend: {
                            labels: { color: '#F4F8FB', font: { size: 13 } },
                        },
                    },
                },
            });
        }
    }

    /* === Lista de alertas === */
    async function cargarAlertas() {
        const lista = document.getElementById('lista-alertas');

        try {
            const respuesta = await fetch(`${API_BASE}/api/alertas/activas`);
            if (!respuesta.ok) throw new Error('Error en la respuesta');
            const alertas = await respuesta.json();

            if (alertas.length === 0) {
                lista.innerHTML = `
                    <div class="cargando" style="color: var(--verde);">
                        Sin alertas activas en la provincia. Situación normal.
                    </div>`;
                return;
            }

            lista.innerHTML = alertas.map(a => {
                const nivelLow = a.nivelRiesgo.toLowerCase();
                const fecha = new Date(a.fechaEmision);
                const ahora = new Date();
                const diffMin = Math.floor((ahora - fecha) / 60000);
                const tiempo = diffMin < 60
                    ? `hace ${diffMin} min`
                    : `hace ${Math.floor(diffMin / 60)} h`;

                return `
                    <article class="tarjeta-alerta nivel-${nivelLow}">
                        <span class="chip-nivel ${nivelLow}">${a.nivelRiesgo}</span>
                        <div>
                            <div class="alerta-titulo">${escapar(a.zona.municipio)}</div>
                            <div class="alerta-descripcion">${escapar(a.titulo)}</div>
                        </div>
                        <span class="alerta-tiempo">${tiempo}</span>
                    </article>`;
            }).join('');

        } catch (err) {
            console.error('Error cargando alertas:', err);
            lista.innerHTML = `
                <div class="cargando" style="color: var(--rojo);">
                    No se pudieron cargar las alertas. Reintentando…
                </div>`;
        }
    }

    /* === Chat IA === */
    function configurarChat() {
        const boton = document.getElementById('boton-chat');
        const modal = document.getElementById('modal-chat');
        const cerrar = document.getElementById('cerrar-chat');
        const formulario = document.getElementById('formulario-chat');
        const entrada = document.getElementById('entrada-chat');
        const mensajes = document.getElementById('mensajes-chat');

        boton.addEventListener('click', () => modal.classList.remove('oculto'));
        cerrar.addEventListener('click', () => modal.classList.add('oculto'));
        modal.addEventListener('click', (e) => {
            if (e.target === modal) modal.classList.add('oculto');
        });

        formulario.addEventListener('submit', async (e) => {
            e.preventDefault();
            const texto = entrada.value.trim();
            if (!texto) return;

            // Mostrar mensaje del usuario
            agregarMensaje(texto, 'usuario');
            entrada.value = '';

            try {
                const respuesta = await fetch(`${API_BASE}/ia/chat`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ mensaje: texto }),
                });
                const datos = await respuesta.json();
                agregarMensaje(datos.respuesta || 'No he podido procesar tu pregunta.', 'bot');
            } catch (err) {
                agregarMensaje('Error de conexión con el asistente.', 'bot');
            }

            mensajes.scrollTop = mensajes.scrollHeight;
        });

        function agregarMensaje(texto, tipo) {
            const div = document.createElement('div');
            div.className = `mensaje-${tipo}`;
            div.textContent = texto;
            mensajes.appendChild(div);
            mensajes.scrollTop = mensajes.scrollHeight;
        }
    }

    /* === Utilidades === */
    function escapar(str) {
        if (!str) return '';
        const div = document.createElement('div');
        div.textContent = str;
        return div.innerHTML;
    }
})();
