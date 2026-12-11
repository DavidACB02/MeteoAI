package es.cordoba.alertas.ui

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import es.cordoba.alertas.R
import es.cordoba.alertas.data.model.MensajeChat
import es.cordoba.alertas.data.repository.ChatRepositorio
import es.cordoba.alertas.ui.adapter.MensajeChatAdapter
import es.cordoba.alertas.util.PreferenciasManager
import kotlinx.coroutines.launch

class ChatActivity : AppCompatActivity() {

    private lateinit var rvMensajes: RecyclerView
    private lateinit var etMensaje: EditText
    private lateinit var btnEnviar: ImageButton
    private lateinit var progressBar: ProgressBar

    private val repositorio = ChatRepositorio()
    private val mensajes = mutableListOf<MensajeChat>()
    private lateinit var adapter: MensajeChatAdapter
    private lateinit var prefs: PreferenciasManager
    private var conversacionId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        prefs = PreferenciasManager(this)

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar_chat)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "🤖 Asistente IA Córdoba"
            setDisplayHomeAsUpEnabled(true)
        }

        // Vistas
        rvMensajes  = findViewById(R.id.rv_mensajes)
        etMensaje   = findViewById(R.id.et_mensaje)
        btnEnviar   = findViewById(R.id.btn_enviar)
        progressBar = findViewById(R.id.progress_chat)

        // RecyclerView con scroll hacia abajo
        adapter = MensajeChatAdapter(mensajes)
        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = true
        rvMensajes.layoutManager = layoutManager
        rvMensajes.adapter = adapter

        // Mensaje de bienvenida
        agregarMensaje(
            MensajeChat(
                origen = "ASISTENTE",
                contenido = "Hola, soy el asistente de alertas de inundaciones de Córdoba.\n\n" +
                    "Puedo informarte sobre el nivel de riesgo actual en cualquier municipio " +
                    "de la provincia. Prueba a preguntarme:\n\n" +
                    "  • ¿Hay riesgo en Palma del Río?\n" +
                    "  • ¿Cómo está Montoro?\n" +
                    "  • Nivel de riesgo en Posadas\n\n" +
                    "También recibirás aquí alertas automáticas de tus municipios favoritos."
            )
        )

        // Enviar al pulsar el botón
        btnEnviar.setOnClickListener { enviarMensaje() }

        // Enviar al pulsar Enter en el teclado
        etMensaje.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                    event.action == KeyEvent.ACTION_DOWN)
            ) {
                enviarMensaje()
                true
            } else {
                false
            }
        }
    }

    private fun enviarMensaje() {
        val texto = etMensaje.text.toString().trim()
        if (texto.isEmpty()) return

        val token = prefs.getToken()
        if (token == null) {
            Toast.makeText(
                this,
                "Inicia sesión para usar el chat",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // Limpiar campo y mostrar mensaje del usuario
        etMensaje.text.clear()
        agregarMensaje(MensajeChat(origen = "USUARIO", contenido = texto))

        // Mostrar indicador de carga
        progressBar.visibility = View.VISIBLE
        btnEnviar.isEnabled = false

        lifecycleScope.launch {
            val resultado = repositorio.enviarPregunta(token, texto, conversacionId)

            progressBar.visibility = View.GONE
            btnEnviar.isEnabled = true

            resultado.fold(
                onSuccess = { respuesta ->
                    // Guardar ID de conversación para continuidad
                    conversacionId = respuesta.conversacionId

                    agregarMensaje(
                        MensajeChat(
                            id = respuesta.idMensaje,
                            conversacionId = respuesta.conversacionId,
                            origen = "ASISTENTE",
                            contenido = respuesta.respuesta,
                            nivelRiesgo = respuesta.nivelRiesgo,
                            esAlertaAutomatica = respuesta.esAlertaAutomatica
                        )
                    )
                },
                onFailure = { error ->
                    agregarMensaje(
                        MensajeChat(
                            origen = "ASISTENTE",
                            contenido = "❌ Error al conectar con el servidor.\n" +
                                "Comprueba tu conexión e inténtalo de nuevo.\n" +
                                "(${error.message})"
                        )
                    )
                }
            )
        }
    }

    private fun agregarMensaje(mensaje: MensajeChat) {
        mensajes.add(mensaje)
        adapter.notifyItemInserted(mensajes.size - 1)
        rvMensajes.scrollToPosition(mensajes.size - 1)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
