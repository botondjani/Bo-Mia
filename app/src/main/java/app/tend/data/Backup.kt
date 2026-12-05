package app.tend.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * A backup of what makes tend yours: settings, today, coins and the camp (the "tend" preferences)
 * and the logs behind the history, levels and patterns. Not included: the background monitor's
 * moment-to-moment state, crash reports, the anonymous stats queue, the account itself, and no
 * health readings: today's steps, exercise and sleep stay on the phone (Health Connect fills them
 * again); only which activities were done is saved. And never which apps are on the phone or used:
 * the paused apps, their limits and their minutes stay here too, and the answers go without the app.
 */
object Backup {
    private const val VERSION = 1
    /** Which apps are paused, limited or were just opened: this phone's own business. */
    private val APP_KEYS = setOf("blocked", "app_limits", "app_sec", "app_sec_day", "pass_pkg", "borrow_pkg", "pause_off", "pause_apps", "app_modes")
    private val FILES = listOf("history.csv", "answers.csv", "coins.csv", "garden.csv")

    /** answers.csv lines are "time,kind,app,answer,seconds": the same without the app. */
    private fun withoutApps(answers: String) = answers.lineSequence().joinToString("\n") { line ->
        line.split(',').let { p -> if (p.size >= 4) (p.take(2) + "" + p.drop(3)).joinToString(",") else line }
    }

    /** Everything to save, as one JSON object. */
    fun snapshot(c: Context): JSONObject {
        val prefs = JSONObject()
        c.getSharedPreferences("tend", Context.MODE_PRIVATE).all.filterKeys { it !in APP_KEYS && !it.startsWith("health_") }.forEach { (key, value) ->
            val entry = when (value) {
                is String -> JSONObject().put("t", "s").put("v", value)
                is Int -> JSONObject().put("t", "i").put("v", value)
                is Long -> JSONObject().put("t", "l").put("v", value)
                is Boolean -> JSONObject().put("t", "b").put("v", value)
                is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
                is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(value.map { it.toString() }))
                else -> null
            }
            entry?.let { prefs.put(key, it) }
        }
        val files = JSONObject()
        FILES.forEach { name -> File(c.filesDir, name).takeIf { it.exists() }?.let { files.put(name, if (name == "answers.csv") withoutApps(it.readText()) else it.readText()) } }
        return JSONObject().put("v", VERSION).put("prefs", prefs).put("files", files)
    }

    /** Replaces this phone's data with [data]. The caller restarts the app afterwards. */
    fun restore(c: Context, data: JSONObject) {
        val prefs = data.optJSONObject("prefs") ?: return
        val here = c.getSharedPreferences("tend", Context.MODE_PRIVATE)
        // The apps picked on this phone stay as they are: a backup doesn't carry them.
        val apps = here.all.filterKeys { it in APP_KEYS }
        val editor = here.edit().clear()
        apps.forEach { (key, value) ->
            @Suppress("UNCHECKED_CAST")
            when (value) { is String -> editor.putString(key, value); is Set<*> -> editor.putStringSet(key, value as Set<String>) }
        }
        prefs.keys().forEach { key ->
            if (key in APP_KEYS) return@forEach // from a backup made before these were left out
            val e = prefs.optJSONObject(key) ?: return@forEach
            when (e.optString("t")) {
                "s" -> editor.putString(key, e.optString("v"))
                "i" -> editor.putInt(key, e.optInt("v"))
                "l" -> editor.putLong(key, e.optLong("v"))
                "b" -> editor.putBoolean(key, e.optBoolean("v"))
                "f" -> editor.putFloat(key, e.optDouble("v").toFloat())
                "set" -> editor.putStringSet(key, e.optJSONArray("v")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet())
            }
        }
        editor.commit()
        val files = data.optJSONObject("files") ?: JSONObject()
        FILES.forEach { name ->
            val f = File(c.filesDir, name)
            if (files.has(name)) f.writeText(files.getString(name)) else f.delete()
        }
    }

    // ---- With the server ----

    private fun accountPrefs(c: Context) = c.getSharedPreferences(Account.PREFS_NAME, Context.MODE_PRIVATE)

    /** When the last backup went up (epoch ms), 0 for never. */
    fun lastBackupAt(c: Context): Long = accountPrefs(c).getLong("last_backup", 0)

    /** Sends a backup now; true when it's saved. */
    /**
     * Whether this phone has looked at the account's backup since signing in (and restored it, offered it,
     * or found none). Until then nothing is sent on its own, so an older camp on the server is never
     * replaced by a phone that just signed in without being able to look (offline at the time).
     */
    fun checked(c: Context): Boolean = accountPrefs(c).getBoolean("backup_checked", false) || lastBackupAt(c) > 0 // backed up from here before: it's this phone's
    fun markChecked(c: Context) = accountPrefs(c).edit().putBoolean("backup_checked", true).apply()

    suspend fun upload(c: Context): Boolean {
        val args = JSONObject().put("p_data", snapshot(c)).put("p_version", app.tend.BuildConfig.VERSION_NAME)
        val ok = Account.rpc(c, "tend_save_backup", args)?.ok == true
        if (ok) accountPrefs(c).edit().putLong("last_backup", System.currentTimeMillis()).putBoolean("backup_checked", true).apply()
        return ok
    }

    /**
     * What progress is: the plants, the coins and what they bought. When it differs from the last
     * backup's, [uploadIfChanged] sends one at once (the rest, settings and the like, go every few hours).
     */
    private fun progress(c: Context): Int {
        val p = c.getSharedPreferences("tend", Context.MODE_PRIVATE)
        val files = listOf("garden.csv", "coins.csv").joinToString("|") { File(c.filesDir, it).takeIf { f -> f.exists() }?.readText().orEmpty() }
        return (files + p.getInt("coins", -1) + p.getStringSet("seeds", emptySet())!!.sorted() + p.all.filterKeys { it.startsWith("owned") || it.startsWith("worn") }.toSortedMap()).hashCode()
    }

    /**
     * Sends a backup when the progress changed since the last one (a plant grew or wilted, coins came
     * or went): a lost or reset phone then loses nothing. Quietly does nothing offline or signed out.
     */
    suspend fun uploadIfChanged(c: Context) {
        if (Account.user(c) == null || !checked(c)) return
        val now = progress(c)
        if (accountPrefs(c).getInt("backup_progress", 0) == now && lastBackupAt(c) > 0) return
        if (upload(c)) accountPrefs(c).edit().putInt("backup_progress", now).apply()
    }

    /** At most once every 6 hours, quietly, when signed in; progress goes at once ([uploadIfChanged]). */
    suspend fun uploadIfDue(c: Context) {
        if (Account.user(c) == null) return
        if (System.currentTimeMillis() - lastBackupAt(c) < 6 * 3_600_000L) { uploadIfChanged(c); return }
        if (!checked(c)) {
            // Not looked yet: a camp on the server waits for the user's choice (the account card offers it).
            val saved = try { fetch(c) } catch (_: Unreachable) { return }
            if (saved != null) return
        }
        upload(c)
    }

    class Saved(val data: JSONObject, val updatedAt: String)

    /** The server couldn't be asked (offline, an error): not the same as "no backup there". */
    class Unreachable : Exception()

    /** The account's backup on the server, or null when there's none. Throws [Unreachable] when it can't tell. */
    suspend fun fetch(c: Context): Saved? {
        val reply = Account.rpc(c, "tend_load_backup") ?: throw Unreachable()
        if (!reply.ok) throw Unreachable()
        val row = runCatching { JSONArray(reply.body).optJSONObject(0) }.getOrNull() ?: return null
        val data = row.optJSONObject("data") ?: return null
        return Saved(data, row.optString("updated_at"))
    }
}
