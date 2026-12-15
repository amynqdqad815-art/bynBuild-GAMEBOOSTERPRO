package com.gemonville.app

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class GameAdapter(
    private val pm: PackageManager,
    private var items: List<Game>,
    private val onLaunch: (Game) -> Unit,
    private val onFav: (Game) -> Unit,
    private val onDelete: (Game) -> Unit
) : RecyclerView.Adapter<GameAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.gameIcon)
        val name: TextView = v.findViewById(R.id.gameName)
        val pkg: TextView = v.findViewById(R.id.gamePkg)
        val fav: TextView = v.findViewById(R.id.gameFav)
        val del: TextView = v.findViewById(R.id.gameDel)
    }

    fun submit(list: List<Game>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_game, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val g = items[position]
        h.name.text = g.name
        h.pkg.text = g.pkg
        try {
            h.icon.setImageDrawable(pm.getApplicationIcon(g.pkg))
        } catch (e: Exception) {
            h.icon.setImageDrawable(null)
        }
        h.fav.text = if (g.fav) "★" else "☆"
        h.itemView.setOnClickListener { onLaunch(g) }
        h.fav.setOnClickListener { onFav(g) }
        h.del.setOnClickListener { onDelete(g) }
    }
}
