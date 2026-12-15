package com.gemonville.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class Game(val pkg: String, val name: String, val manual: Boolean, val fav: Boolean)

class GameRepository(private val ctx: Context) {

    private val p = Prefs.of(ctx)

    private fun get(k: String): MutableSet<String> =
        HashSet(p.getStringSet(k, emptySet()) ?: emptySet())

    private fun put(k: String, s: Set<String>) {
        p.edit().putStringSet(k, s).apply()
    }

    @Suppress("DEPRECATION")
    private fun flagGame(ai: ApplicationInfo) = (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0

    fun detect(): List<Game> {
        val pm = ctx.packageManager
        val manual = get("manual")
        val hidden = get("hidden")
        val favs = get("favs")
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val result = LinkedHashMap<String, Game>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val ai = ri.activityInfo.applicationInfo
            val pkg = ai.packageName
            if (pkg == ctx.packageName || pkg in hidden) continue
            val isGame = ai.category == ApplicationInfo.CATEGORY_GAME || flagGame(ai)
            if (isGame || pkg in manual) {
                result[pkg] = Game(pkg, ri.loadLabel(pm).toString(), pkg in manual, pkg in favs)
            }
        }
        return result.values.sortedWith(
            compareByDescending<Game> { it.fav }.thenBy { it.name.lowercase() }
        )
    }

    fun launchables(): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    fun add(pkg: String) {
        put("manual", get("manual").apply { add(pkg) })
        put("hidden", get("hidden").apply { remove(pkg) })
    }

    fun remove(pkg: String) {
        put("manual", get("manual").apply { remove(pkg) })
        put("hidden", get("hidden").apply { add(pkg) })
        put("favs", get("favs").apply { remove(pkg) })
    }

    fun toggleFav(pkg: String) {
        val f = get("favs")
        if (!f.remove(pkg)) f.add(pkg)
        put("favs", f)
    }
}
