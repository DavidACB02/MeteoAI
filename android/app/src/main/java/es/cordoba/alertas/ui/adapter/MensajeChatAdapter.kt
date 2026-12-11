package es.cordoba.alertas.ui.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import es.cordoba.alertas.R
import es.cordoba.alertas.data.model.MensajeChat

class MensajeChatAdapter(
    private val mensajes: List<MensajeChat>
) : RecyclerView.Adapter<MensajeChatAdapter.ViewHolder>() {

    companion object {
        const val TIPO_USUARIO   = 0
        const val TIPO_ASISTENTE = 1
        const val TIPO_ALERTA    = 2
    }

    override fun getItemViewType(position: Int): Int {
        val msg = mensajes[position]
        return when {
            msg.esAlertaAutomatica     -> TIPO_ALERTA
            msg.origen == "USUARIO"    -> TIPO_USUARIO
            else                       -> TIPO_ASISTENTE
        }
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvContenido: TextView  = view.findViewById(R.id.tv_contenido_mensaje)
        val tvNivel: TextView?     = view.findViewById(R.id.tv_nivel_mensaje)
        val cardView: CardView?    = view.findViewById(R.id.card_mensaje)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val layoutId = when (viewType) {
            TIPO_USUARIO   -> R.layout.item_mensaje_usuario
            TIPO_ALERTA    -> R.layout.item_mensaje_alerta
            else           -> R.layout.item_mensaje_asistente
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val mensaje = mensajes[position]
        holder.tvContenido.text = mensaje.contenido

        // Badge de nivel de riesgo si el mensaje lo incluye
        val nivel = mensaje.nivelRiesgo
        if (!nivel.isNullOrBlank() && holder.tvNivel != null) {
            holder.tvNivel.visibility = View.VISIBLE
            holder.tvNivel.text = nivel.uppercase()

            val colorHex = when (nivel.lowercase()) {
                "rojo"     -> "#F44336"
                "naranja"  -> "#FF7043"
                "amarillo" -> "#FFCA28"
                else       -> "#00E676"
            }
            holder.tvNivel.setTextColor(Color.parseColor(colorHex))
        } else {
            holder.tvNivel?.visibility = View.GONE
        }
    }

    override fun getItemCount() = mensajes.size
}
