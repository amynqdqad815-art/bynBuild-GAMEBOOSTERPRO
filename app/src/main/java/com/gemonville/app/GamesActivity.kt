package com.gemonville.app

import android.view.View
import android.os.Bundle
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class GamesActivity : AppCompatActivity() {

    private lateinit var repo: GameRepository
    private lateinit var adapter: GameAdapter
    private lateinit var chkFav: CheckBox
    private lateinit var empty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_games)
        repo = GameRepository(this)
        chkFav = findViewById(R.id.chkFav)
        empty = findViewById(R.id.emptyText)

        adapter = GameAdapter(
            packageManager, emptyList(),
            onLaunch = { launch(it) },
            onFav = { repo.toggleFav(it.pkg); reload() },
            onDelete = { confirmDelete(it) }
        )
        val rv = findViewById<RecyclerView>(R.id.recycler)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnAdd).setOnClickListener { showPicker() }
        chkFav.setOnCheckedChangeListener { _, _ -> reload() }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        var list = repo.detect()
        if (chkFav.isChecked) list = list.filter { it.fav }
        adapter.submit(list)
        empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun launch(g: Game) {
        val i = packageManager.getLaunchIntentForPackage(g.pkg)
        if (i != null) startActivity(i)
        else Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show()
    }

    private fun showPicker() {
        val apps = repo.launchables()
        val names = apps.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.choose_app)
            .setItems(names) { _, which ->
                repo.add(apps[which].first)
                reload()
            }
            .show()
    }

    private fun confirmDelete(g: Game) {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.remove_confirm_fmt, g.name))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                repo.remove(g.pkg)
                reload()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
