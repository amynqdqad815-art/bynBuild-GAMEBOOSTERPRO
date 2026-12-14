package com.gamebooster.pro

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.gamebooster.pro.core.AppEntry
import com.gamebooster.pro.core.AppRepository
import com.gamebooster.pro.core.Booster
import com.gamebooster.pro.core.Prefs
import com.gamebooster.pro.databinding.ActivityGamesBinding
import com.gamebooster.pro.databinding.ItemGameBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GamesActivity : AppCompatActivity() {
    private lateinit var b: ActivityGamesBinding
    private lateinit var repo: AppRepository
    private lateinit var booster: Booster
    private val adapter = GameAdapter(onPlay = { play(it) }, onLong = { toggleManual(it) })
    private var playing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityGamesBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.btnBack.setOnClickListener { finish() }
        repo = AppRepository(this)
        booster = Booster(this)
        b.recycler.layoutManager = LinearLayoutManager(this)
        b.recycler.adapter = adapter
        b.switchShowAll.setOnCheckedChangeListener { _, _ -> load() }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val showAll = b.switchShowAll.isChecked
            val manual = Prefs.manualGames(this@GamesActivity)
            val list = withContext(Dispatchers.Default) { repo.loadApps(showAll, manual) }
            adapter.submit(list)
            b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun play(e: AppEntry) {
        if (playing) return
        playing = true
        Toast.makeText(this, R.string.boosting, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            booster.boost(Prefs.getMode(this@GamesActivity), keepPackage = e.packageName)
            playing = false
            val intent = packageManager.getLaunchIntentForPackage(e.packageName)
            if (intent != null) startActivity(intent)
            else Toast.makeText(this@GamesActivity, R.string.launch_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleManual(e: AppEntry) {
        val manual = Prefs.manualGames(this).toMutableSet()
        if (e.autoGame && e.packageName !in manual) {
            Toast.makeText(this, R.string.already_game, Toast.LENGTH_SHORT).show()
            return
        }
        if (manual.remove(e.packageName)) {
            Toast.makeText(this, R.string.unmarked_game, Toast.LENGTH_SHORT).show()
        } else {
            manual.add(e.packageName)
            Toast.makeText(this, R.string.marked_game, Toast.LENGTH_SHORT).show()
        }
        Prefs.setManualGames(this, manual)
        load()
    }
}

private class GameAdapter(
    private val onPlay: (AppEntry) -> Unit,
    private val onLong: (AppEntry) -> Unit
) : RecyclerView.Adapter<GameAdapter.VH>() {

    private var items: List<AppEntry> = emptyList()

    class VH(val b: ItemGameBinding) : RecyclerView.ViewHolder(b.root)

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<AppEntry>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemGameBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val e = items[position]
        holder.b.imgIcon.setImageDrawable(e.icon)
        holder.b.tvName.text = e.label
        holder.b.tvPackage.text = e.packageName
        holder.b.tvTag.visibility = if (e.isGame) View.VISIBLE else View.GONE
        holder.b.btnPlay.setOnClickListener { onPlay(e) }
        holder.b.root.setOnLongClickListener {
            onLong(e)
            true
        }
    }
}
