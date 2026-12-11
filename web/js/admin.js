/* =============================================================
   MeteoAI - Aplicación del panel admin
   ============================================================= */

(function () {
    'use strict';

    const API_BACKEND = '/api';
    const API_IA = '/ia';
    const CLAVE_TOKEN = 'meteoai_admin_token';

    /* === Inicio === */
    document.addEventListener('DOMContentLoaded', () => {
        const token = localStorage.getItem(CLAVE_TOKEN);
        if (token) {
            mostrarPanel();
        } else {
            mostrarLogin();
        }
        configurarEventos();
    });

    function configurarEventos() {
        const formulario = document.getElementById('formulario-login');
        if (formulario) {
            formulario.addEventListener('submit', manejarLogin);
        }

        document.getElementById('boton-cerrar-sesion')
                .addEventListener('click', cerrarSesion);

        document.getElementById('boton-forzar-ciclo')
                .addEventListener('click', forzarCiclo);

        document.getElementById('boton-ver-logs')
                .addEventListener('click', verLogs);
    }

    /* === Login === */
    async function manejarLogin(evento) {
        evento.preventDefault();
        const email = document.getElementById('email-admin').value.trim();
        const contrasena = document.getElementById('contrasena-admin').value;
        const error = document.getElementById('error-login');

        try {
            const respuesta = await fetch(`${API_BACKEND}/autenticacion/login`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email, contrasena }),
            });

            if (!respuesta.ok) {
                throw new Error('Credenciales incorrectas');
            }

            const datos = await respuesta.json();

            if (datos.usuario.rol !== 'ADMIN') {
                throw new Error('Esta cuenta no tiene permisos de administrador');
            }

            localStorage.setItem(CLAVE_TOKEN, datos.token);
            localStorage.setItem('meteoai_admin_nombre', datos.usuario.nombre);
            mostrarPanel();
        } catch (err) {
            error.textContent = err.message || 'Error iniciando sesión';
            error.classList.remove('oculto');
        }
    }

    function cerrarSesion() {
        localStorage.removeItem(CLAVE_TOKEN);
        localStorage.removeItem('meteoai_admin_nombre');
        mostrarLogin();
    }

    function mostrarPanel() {
        document.getElementById('pantalla-login').classList.add('oculto');
        document.getElementById('panel-principal').classList.remove('oculto');

        const nombre = localStorage.getItem('meteoai_admin_nombre') || 'Admin';
        document.getElementById('nombre-admin').textContent = nombre;

        cargarDatos();
        setInterval(cargarDatos, 30000);
    }

    function mostrarLogin() {
        document.getElementById('pantalla-login').classList.remove('oculto');
        document.getElementById('panel-principal').classList.add('oculto');
    }

    /* === Carga de datos === */
    async function cargarDatos() {
        await Promise.all([
            cargarEstadisticas(),
            cargarTablaAlertas(),
            cargarEstadoSistema(),
        ]);
    }

    async function cargarEstadisticas() {
        try {
            const respuesta = await fetch(`${API_IA}/api/estadisticas`);
            const datos = await respuesta.json();
            document.getElementById('kpi-admin-rojo').textContent = datos.critico ?? 0;
            document.getElementById('kpi-admin-naranja').textContent = datos.elevado ?? 0;
            document.getElementById('kpi-admin-amarillo').textContent = datos.moderado ?? 0;
            document.getElementById('kpi-admin-verde').textContent = datos.normal ?? 0;
        } catch (err) {
            console.error('Error en estadísticas:', err);
        }
    }

    async function cargarTablaAlertas() {
        const cuerpo = document.getElementById('cuerpo-tabla-alertas');
        try {
            const respuesta = await fetch(`${API_IA}/api/alertas/activas`);
            const alertas = await respuesta.json();

            if (alertas.length === 0) {
                cuerpo.innerHTML = '<tr><td colspan="4" style="text-align:center;color:var(--verde);">Sin alertas activas</td></tr>';
                return;
            }

            cuerpo.innerHTML = alertas.map(a => {
                const fecha = new Date(a.fechaEmision);
                const ahora = new Date();
                const diffMin = Math.floor((ahora - fecha) / 60000);
                const tiempo = diffMin < 60
                    ? `hace ${diffMin} min`
                    : `hace ${Math.floor(diffMin / 60)} h`;

                return `
                    <tr>
                        <td><span class="chip-nivel ${a.nivelRiesgo.toLowerCase()}">${a.nivelRiesgo}</span></td>
                        <td><strong>${escapar(a.zona.municipio)}</strong></td>
                        <td><em>${tiempo}</em></td>
                        <td><span class="punto verde"></span> Activa</td>
                    </tr>`;
            }).join('');
        } catch (err) {
            cuerpo.innerHTML = '<tr><td colspan="4" style="color:var(--rojo);">Error cargando alertas</td></tr>';
        }
    }

    async function cargarEstadoSistema() {
        const token = localStorage.getItem(CLAVE_TOKEN);
        if (!token) return;

        try {
            const respuesta = await fetch(`${API_IA}/admin/estado`, {
                headers: { 'Authorization': `Bearer ${token}` },
            });

            if (respuesta.status === 401) {
                cerrarSesion();
                return;
            }

            const datos = await respuesta.json();
            document.getElementById('info-version').textContent = datos.version || '—';
            document.getElementById('info-intervalo').textContent = `${datos.intervaloMinutos} min`;
            document.getElementById('info-ciclos').textContent = datos.ciclosEjecutados ?? '—';
            document.getElementById('info-ok').textContent = `${datos.municipiosOK} / 75`;
            document.getElementById('info-error').textContent = datos.municipiosError ?? 0;
            document.getElementById('info-alertas24h').textContent = datos.alertasCreadasUltimo24h ?? '—';

            const horas = Math.floor((datos.uptimeSegundos || 0) / 3600);
            const dias = Math.floor(horas / 24);
            document.getElementById('info-uptime').textContent = `${dias} d ${horas % 24} h`;
        } catch (err) {
            console.error('Error estado sistema:', err);
        }
    }

    /* === Acciones === */
    async function forzarCiclo() {
        const token = localStorage.getItem(CLAVE_TOKEN);
        const boton = document.getElementById('boton-forzar-ciclo');
        boton.disabled = true;
        boton.textContent = 'Ejecutando…';

        try {
            const respuesta = await fetch(`${API_IA}/admin/forzar-ciclo`, {
                method: 'POST',
                headers: { 'Authorization': `Bearer ${token}` },
            });
            const datos = await respuesta.json();
            alert(`Ciclo #${datos.cicloId} completado en ${datos.duracionSegundos}s.\nZonas OK: ${datos.zonasOK}\nAlertas generadas: ${datos.alertasGeneradas ?? 0}`);
            cargarDatos();
        } catch (err) {
            alert('Error ejecutando el ciclo');
        }

        boton.disabled = false;
        boton.textContent = 'Forzar ciclo manual';
    }

    async function verLogs() {
        const token = localStorage.getItem(CLAVE_TOKEN);
        const seccion = document.getElementById('seccion-logs');
        const contenido = document.getElementById('contenido-logs');

        try {
            const respuesta = await fetch(`${API_IA}/admin/logs?limite=200`, {
                headers: { 'Authorization': `Bearer ${token}` },
            });
            const datos = await respuesta.json();
            contenido.textContent = (datos.lineas || []).join('\n');
            seccion.classList.remove('oculto');
            seccion.scrollIntoView({ behavior: 'smooth' });
        } catch (err) {
            alert('Error cargando logs');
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
