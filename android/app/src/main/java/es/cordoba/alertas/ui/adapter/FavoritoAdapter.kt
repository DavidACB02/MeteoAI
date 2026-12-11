package es.cordoba.alertas.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import es.cordoba.alertas.R
import es.cordoba.alertas.data.model.Favorito

class FavoritoAdapter(
    private val favoritos: List<Favorito>,
    private val onEliminar: (Favorito) -> Unit,
    private val onNotificaciones: (Favorito, Boolean) -> Unit
) : RecyclerView.Adapter<FavoritoAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView       = view.findViewById(R.id.tv_nombre_favorito)
        val tvNivel: TextView        = view.findViewById(R.id.tv_nivel_favorito)
        val viewDot: View            = view.findViewById(R.id.view_nivel_dot)
        val switchNotif: Switch      = view.findViewById(R.id.switch_notificaciones)
        val btnEliminar: ImageButton = view.findViewById(R.id.btn_eliminar_favorito)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_favorito, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val favorito = favoritos[position]

        holder.tvNombre.text = favorito.nombreMunicipio
        holder.tvNivel.text  = favorito.getNivelTexto()
        holder.viewDot.setBackgroundColor(favorito.getNivelColor())

        // Evitar que el listener se dispare al hacer bind
        holder.switchNotif.setOnCheckedChangeListener(null)
        holder.switchNotif.isChecked = favorito.notificacionesActivas
        holder.switchNotif.setOnCheckedChangeListener { _: CompoundButton, isChecked: Boolean ->
            onNotificaciones(favorito, isChecked)
        }

        holder.btnEliminar.setOnClickListener {
            onEliminar(favorito)
        }
    }

    override fun getItemCount() = favoritos.size
}
