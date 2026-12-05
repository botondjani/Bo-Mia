package app.tend.data

import app.tend.core.tr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Friends: added with an invite (a link, a QR code or a 6-letter code), seen with their name and
 * companion, and at the fire while they're phone-free. All calls need an account; each returns null when it can't reach the
 * server, so the UI can say so.
 */
object Friends {
    data class Friend(
        val id: String, val name: String, val companion: String,
        /** Phone-free right now: since and until when (epoch ms), and doing what (a task id); null when not. */
        val focusStarted: Long? = null,
        val focusUntil: Long? = null,
        val focusTask: String? = null,
        /** You asked them to be your buddy ("asked", "yes"), and they asked you; null when not. */
        val buddyOut: String? = null,
        val buddyIn: String? = null,
        /** Their garden, as [app.tend.core.GardenShare] writes it. */
        val garden: String = "",
    )

    /** A friend at your campfire: phone-free right now. */
    data class AtFire(val id: String, val name: String, val companion: String, val started: Long, val until: Long, val task: String)

    /** The web page that opens tend on an invite (and sends people without tend to Google Play). */
    fun inviteLink(code: String) = "https://tend.hu/i/?c=$code"

    /** A code from a link (tend://invite?c=…, or the web page's ?c=…) or as typed; null when it isn't one. */
    fun codeFrom(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val raw = Regex("[?&]c=([A-Za-z0-9]{6})").find(text)?.groupValues?.get(1) ?: text.trim()
        return raw.uppercase().takeIf { Regex("^[A-Z2-9]{6}$").matches(it) }
    }

    /** Your invite code (it changes by itself when you remove a friend, so old links stop working). */
    suspend fun myInvite(c: Context): String? =
        Account.rpc(c, "tend_my_invite", JSONObject().put("p_new", false))?.takeIf { it.ok }?.body?.trim('"')?.takeIf { it.length == 6 }

    /** Who a code belongs to, before adding them; null when unknown (or your own). */
    suspend fun owner(c: Context, code: String): Friend? {
        val reply = Account.rpc(c, "tend_invite_owner", JSONObject().put("p_code", code))?.takeIf { it.ok } ?: return null
        return parse(reply.body).firstOrNull()
    }

    /** Adds the code's owner as a friend; true when you're friends now. */
    suspend fun accept(c: Context, code: String): Boolean {
        val reply = Account.rpc(c, "tend_accept_invite", JSONObject().put("p_code", code)) ?: return false
        return reply.ok && reply.body.trim() != "null"
    }

    /** Your friends, oldest friendship first; null when the server can't be reached. Who's at the fire is kept too. */
    suspend fun list(c: Context): List<Friend>? {
        val reply = Account.rpc(c, "tend_friends")?.takeIf { it.ok } ?: return null
        // How many sit at a fire anywhere (null while tend is too small for it to say nothing about anyone).
        fireCount = Account.rpc(c, "tend_fire_count")?.takeIf { it.ok }?.body?.trim()?.toIntOrNull()
        // Kept, so the friends page shows them at once next time (then refreshes).
        prefs(c).edit().putString("friends_cache", reply.body).apply()
        return parse(reply.body).also { keepAtFire(c, it); celebrate(c, it) }
    }

    /** The friends as last heard from the server (instantly, before [list] answers); null if never. */
    fun cached(c: Context): List<Friend>? = prefs(c).getString("friends_cache", null)?.let { runCatching { parse(it) }.getOrNull() }

    /** People phone-free at a fire right now, anywhere; null until tend has 20 people a day. */
    @Volatile var fireCount: Int? = null
        private set

    /** Removes a friend for good: they can't add you again, nor you them. */
    suspend fun block(c: Context, id: String): Boolean =
        Account.rpc(c, "tend_block", JSONObject().put("p_friend", id))?.ok == true

    /** Sends what friends may see. Quietly does nothing offline. */
    suspend fun saveSettings(c: Context) {
        if (Account.user(c) == null) return
        val s = TendStore(c)
        Account.rpc(c, "tend_save_settings", JSONObject().put("p_pranks", false).put("p_share_done", false).put("p_share_level", false).put("p_share_fire", s.shareFire))
    }

    // ---- Buddies: a friend who's told when you slip ----

    /** How many buddies you can have: one, three with Plus. */
    fun buddiesMax(c: Context) = if (TendStore(c).isPlus) 3 else 1

    suspend fun buddyAsk(c: Context, to: String): Boolean =
        Account.rpc(c, "tend_buddy_ask", JSONObject().put("p_to", to).put("p_max", buddiesMax(c)))?.takeIf { it.ok }?.body?.trim() == "true"

    suspend fun buddyAnswer(c: Context, from: String, yes: Boolean): Boolean =
        Account.rpc(c, "tend_buddy_answer", JSONObject().put("p_from", from).put("p_yes", yes))?.ok == true

    suspend fun buddyLeave(c: Context, other: String): Boolean =
        Account.rpc(c, "tend_buddy_leave", JSONObject().put("p_other", other))?.ok == true

    /** Tells your buddies you slipped: [STRICT_OFF] or [OVER_3]. Once a day per reason (the server keeps to it). */
    suspend fun buddyAlert(c: Context, reason: String) {
        if (Account.user(c) == null) return
        Account.rpc(c, "tend_buddy_alert", JSONObject().put("p_reason", reason))
    }
    const val STRICT_OFF = "strict_off"
    const val OVER_3 = "over_3"

    /**
     * Over the day's minutes on 3 days this week: your buddies hear of it, once a week. Checked
     * from the background; quietly does nothing offline.
     */
    suspend fun checkOver(c: Context) {
        val store = TendStore(c)
        if (Account.user(c) == null || !store.markOverToday()) return
        val week = java.time.LocalDate.now().let { "${it.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR)}-W${it.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)}" }
        if (store.overDaysThisWeek() >= 3 && store.overToldWeek != week) {
            buddyAlert(c, OVER_3)
            store.overToldWeek = week
        }
    }

    /** New friends since last heard: said once ([takeNewFriends]). */
    private fun celebrate(c: Context, friends: List<Friend>) {
        val store = TendStore(c)
        val fresh = store.celebrateFriends(friends.map { it.id })
        if (fresh.isEmpty()) return
        val names = friends.filter { it.id in fresh }.joinToString(tr(" and ", " és ")) { it.name }
        prefs(c).edit().putString("friend_news", tr("You and $names are friends now.", "Mostantól barátok vagytok: $names.")).apply()
        Stats.log(c, "friend_made", mapOf("first" to (fresh.size == store.friendsCelebrated.size)))
    }

    /** What to say about a new friendship, once. */
    fun takeNewFriends(c: Context): String? = prefs(c).getString("friend_news", null)?.also { prefs(c).edit().remove("friend_news").apply() }

    /** A friend calling you to the campfire in the last half hour (the newest one), or null. */
    fun fireCall(c: Context, now: Long = System.currentTimeMillis()): Note? {
        val done = prefs(c).getLong("fire_call_done", 0)
        return notes(c).firstOrNull { it.kind == Kind.FIRE && it.id > done && now - it.at < FIRE_CALL_MS }
    }

    /** The call to the fire is answered or put away (or a timer of your own started): it's gone, here and in the notifications. */
    fun doneFireCall(c: Context) {
        val newest = notes(c).filter { it.kind == Kind.FIRE }.maxOfOrNull { it.id } ?: return
        prefs(c).edit().putLong("fire_call_done", newest).apply()
        c.getSystemService(android.app.NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    /** A call to the fire is worth answering for half an hour. */
    private const val FIRE_CALL_MS = 30 * 60_000L

    private fun time(s: String?): Long? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

    // ---- The shared campfire ----

    /** Tells friends you're phone-free until [until] (epoch ms), doing [task]; null clears it. Quietly does nothing offline. */
    suspend fun setFocus(c: Context, until: Long?, task: String?) {
        if (Account.user(c) == null) return
        val args = JSONObject().put("p_until", until?.let { java.time.Instant.ofEpochMilli(it).toString() } ?: JSONObject.NULL).put("p_task", task ?: JSONObject.NULL)
        Account.rpc(c, "tend_set_focus", args)
    }

    /**
     * Keeps who's at the fire now, and (for the together bonus) who was there in the last four hours:
     * a friend who finished a few minutes before you still counts.
     */
    private fun keepAtFire(c: Context, friends: List<Friend>) {
        val now = System.currentTimeMillis()
        val fresh = friends.filter { (it.focusUntil ?: 0) > now }.map { f ->
            AtFire(f.id, f.name, f.companion, f.focusStarted ?: now, f.focusUntil!!, f.focusTask ?: "")
        }
        // Earlier sessions not in the fresh list end at the latest now (stopped early, or over).
        val earlier = atFire(c, now - 4 * 3_600_000L).filter { old -> fresh.none { it.id == old.id && it.started == old.started } }
            .map { if (it.until > now) it.copy(until = now) else it }
        val a = JSONArray()
        (fresh + earlier).forEach { f -> a.put(JSONObject().put("id", f.id).put("name", f.name).put("companion", f.companion).put("started", f.started).put("until", f.until).put("task", f.task)) }
        prefs(c).edit().putString("at_fire", a.toString()).apply()
        app.tend.health.TaskSync.noteTogether(c)
    }

    /** "Anna put her phone down": one note per friend's session, with "Join her" (opens tend to join). */
    fun notifyAtFire(c: Context) {
        val fresh = newAtFire(c)
        val store = TendStore(c)
        if (fresh.isEmpty() || store.notesLevel == app.tend.core.NotesLevel.QUIET || !app.tend.reminder.RecapReminder.canNotify(c) || store.focusStartedAt > 0 || !app.tend.reminder.Notes.underCap(store)) return
        store.countNote()
        val f = fresh.first()
        val minutes = ((f.until - System.currentTimeMillis()) / 60_000L).toInt()
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, tr("Friends", "Barátok"), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val open = android.app.PendingIntent.getActivity(
            c, 22, android.content.Intent(c, app.tend.MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, OPEN_JOIN).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            23,
            android.app.Notification.Builder(c, CHANNEL).setSmallIcon(app.tend.R.drawable.ic_notification)
                .setContentTitle(tr("${f.name} is planting", "${f.name} most ültet"))
                .setContentText(tr("$minutes more minutes. Plant alongside, and a twinflower grows for you both.", "Még $minutes percig nő a növénye. Ültess mellé, és mindkettőtöknél ikervirág is nő."))
                .addAction(android.app.Notification.Action.Builder(null, tr("Plant alongside", "Ültetek mellé"), open).build())
                .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(f.until - System.currentTimeMillis()).build(),
        )
        Stats.log(c, "fire_note")
    }

    const val OPEN_JOIN = "join_fire"

    /** Friends phone-free right now, as last heard (no network). */
    fun atFire(c: Context, now: Long = System.currentTimeMillis()): List<AtFire> = runCatching {
        val a = JSONArray(prefs(c).getString("at_fire", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i) }.map { o ->
            AtFire(o.optString("id"), o.optString("name"), o.optString("companion", "BO"), o.optLong("started"), o.optLong("until"), o.optString("task"))
        }.filter { it.until > now }
    }.getOrDefault(emptyList())

    /**
     * New ones at the fire since last asked (each friend's session once): for "Anna put her phone
     * down", worth saying only with a while still to go.
     */
    fun newAtFire(c: Context, now: Long = System.currentTimeMillis()): List<AtFire> {
        val told = prefs(c).getStringSet("fire_told", emptySet())!!
        val fresh = atFire(c, now).filter { "${it.id}:${it.started}" !in told && it.until - now > 5 * 60_000L }
        if (fresh.isNotEmpty()) prefs(c).edit().putStringSet("fire_told", (told + fresh.map { "${it.id}:${it.started}" }).toList().takeLast(50).toSet()).apply()
        return fresh
    }

    suspend fun remove(c: Context, id: String): Boolean =
        Account.rpc(c, "tend_remove_friend", JSONObject().put("p_friend", id))?.ok == true

    private fun parse(body: String): List<Friend> = runCatching {
        val a = JSONArray(body)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Friend(
                o.optString("user_id"), o.optString("name").ifBlank { tr("A friend", "Egy barátod") }, o.optString("companion", "BO"),
                time(o.optString("focus_started")), time(o.optString("focus_until")), o.optString("focus_task").ifBlank { null },
                o.optString("buddy_out").takeIf { it == "asked" || it == "yes" }, o.optString("buddy_in").takeIf { it == "asked" || it == "yes" },
                o.optString("garden"),
            )
        }
    }.getOrDefault(emptyList())

    // ---- Notes: a call to the fire, buddies ----

    /** What friends send each other. */
    enum class Kind(val id: String) {
        /** "Come to the fire": let's put the phones down together, now. */
        FIRE("fire"),
        /** Asks you to be their buddy. */
        BUDDY_ASK("buddy_ask"),
        /** Your buddy slipped (the note's thing says how: [STRICT_OFF] or [OVER_3]). */
        BUDDY_ALERT("buddy_alert");

        /** How it reads for whoever got it: "Anna waved at you". */
        fun received(name: String) = when (this) {
            FIRE -> tr("$name asks you to plant together", "$name hív, hogy ültessetek együtt")
            BUDDY_ASK -> tr("$name asks you to be their buddy", "$name a pajtásának kér")
            BUDDY_ALERT -> tr("Your buddy $name could use you now", "$name pajtásod most rád számít")
        }

        companion object { fun of(id: String) = entries.firstOrNull { it.id == id } }
    }

    data class Note(val id: Long, val from: String, val name: String, val companion: String, val kind: Kind, val at: Long, val cleared: Boolean = false, val thing: String? = null)

    /** Sends [kind] to a friend; true when it went (false: not friends, already sent, or offline). */
    suspend fun send(c: Context, to: String, kind: Kind): Boolean {
        val reply = Account.rpc(c, "tend_send_note", JSONObject().put("p_to", to).put("p_kind", kind.id)) ?: return false
        return reply.ok && reply.body.trim() == "true"
    }

    /** What you sent friends: kinds used in the last day. */
    class Sent(val used: Map<String, Set<Kind>>)

    suspend fun sent(c: Context): Sent? {
        val reply = Account.rpc(c, "tend_sent")?.takeIf { it.ok } ?: return null
        return runCatching {
            val a = JSONArray(reply.body)
            val hourAgo = System.currentTimeMillis() - 3_600_000L
            val rows = (0 until a.length()).mapNotNull { i -> a.getJSONObject(i).let { o -> Kind.of(o.optString("kind"))?.let { Triple(o.optString("to_id"), it, o.optBoolean("cleared")) }
                // A call to the fire can be made again after an hour.
                ?.takeIf { it.second != Kind.FIRE || (time(o.optString("created_at")) ?: 0) > hourAgo } } }
            Sent(rows.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() })
        }.getOrNull()
    }

    /**
     * Fetches what friends sent and keeps it for the app and the widget; tells
     * you with a notification when something new happened. True when something new came.
     */
    suspend fun syncInbox(c: Context): Boolean {
        if (Account.user(c) == null) return false
        val reply = Account.rpc(c, "tend_inbox")?.takeIf { it.ok } ?: return false
        val notes = parseNotes(reply.body)
        val p = prefs(c)
        val known = p.getLong("notes_newest", 0)
        p.edit().putString("notes", reply.body).putLong("notes_newest", maxOf(known, notes.maxOfOrNull { it.id } ?: 0)).apply()
        val fresh = notes.filter { it.id > known && System.currentTimeMillis() - it.at < 6 * 3_600_000L }
        // A call to the fire goes out at once (while it's on); everything else waits for the day's one summary.
        val call = fresh.filter { it.kind == Kind.FIRE && System.currentTimeMillis() - it.at < FIRE_CALL_MS }
        if (call.isNotEmpty()) notify(c, call)
        digest(c)
        return notes.any { it.id > known }
    }

    /** Notes not yet seen in the app (from the last day), newest first. */
    fun unseenNotes(c: Context, now: Long = System.currentTimeMillis()): List<Note> {
        val seen = prefs(c).getLong("notes_seen", 0)
        return notes(c).filter { it.id > seen && now - it.at < DAY_MS && (it.kind != Kind.FIRE || now - it.at < FIRE_CALL_MS) }
    }

    /** Notes kept from the last sync, newest first. */
    fun notes(c: Context): List<Note> = parseNotes(prefs(c).getString("notes", null) ?: "[]")

    /**
     * For the widget: the newest note still worth a look: a call to the fire while it's on, the rest
     * until it's been seen in the app (or a day has gone by).
     */
    fun unseen(c: Context, now: Long = System.currentTimeMillis()): Note? {
        val seen = prefs(c).getLong("notes_seen", 0)
        return notes(c).firstOrNull { n ->
            when (n.kind) {
                Kind.FIRE -> n.id > seen && now - n.at < FIRE_CALL_MS
                else -> n.id > seen && now - n.at < DAY_MS
            }
        }
    }

    /** Where a note is answered: the call joined, the rest in the friends list. */
    fun openFor(kind: Kind): String = when (kind) {
        Kind.FIRE -> OPEN_JOIN
        else -> OPEN_NOTES
    }

    const val OPEN_NOTES = "friend_notes"

    fun markSeen(c: Context) {
        val newest = notes(c).maxOfOrNull { it.id } ?: return
        // Seen in the app: the note in the notifications has done its job.
        c.getSystemService(android.app.NotificationManager::class.java).cancel(NOTIFICATION_ID)
        if (newest > prefs(c).getLong("notes_seen", 0)) {
            prefs(c).edit().putLong("notes_seen", newest).apply()
            app.tend.widget.Widgets.refresh(c)
        }
    }

    /**
     * Friends' news in one note a day, from [DIGEST_HOUR] on: what came since the last one and
     * hasn't been seen in the app (not calls to the fire: those go at once). It counts toward the
     * day's cap of notes.
     */
    private fun digest(c: Context, now: java.time.LocalDateTime = java.time.LocalDateTime.now()) {
        val p = prefs(c)
        val today = now.toLocalDate().toString()
        if (now.hour < DIGEST_HOUR || p.getString("digest_day", "") == today) return
        val since = maxOf(p.getLong("digest_upto", 0), p.getLong("notes_seen", 0))
        val news = notes(c).filter { it.id > since && it.kind != Kind.FIRE && System.currentTimeMillis() - it.at < DAY_MS }
        if (news.isEmpty()) return
        val store = TendStore(c)
        // Quiet: only what you start yourself, and calls to the fire.
        if (store.notesLevel == app.tend.core.NotesLevel.QUIET || !app.tend.reminder.Notes.underCap(store)) return
        p.edit().putString("digest_day", today).putLong("digest_upto", news.maxOf { it.id }).apply()
        notify(c, news)
        store.countNote()
    }

    /** Friends' news comes in one note, from this hour of the evening. */
    const val DIGEST_HOUR = 18

    /** One notification for what's new: "Anna calls you to the campfire" (and how many more). */
    private fun notify(c: Context, fresh: List<Note>) {
        if (!app.tend.reminder.RecapReminder.canNotify(c)) return
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, tr("Friends", "Barátok"), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val first = fresh.firstOrNull { it.kind == Kind.FIRE } ?: fresh.first()
        val text = when (first.kind) {
            Kind.FIRE -> tr("Put your phones down at the same time, and something grows for both of you. Tap to start.", "Tegyétek le egyszerre a telefont, és mindkettőtöknél nő valami. Koppints az indításhoz.")
            Kind.BUDDY_ASK -> tr("Say yes or no under Friends.", "A Barátoknál mondhatsz igent vagy nemet.")
            Kind.BUDDY_ALERT -> if (first.thing == STRICT_OFF) tr("They turned Strict off. A cheer might help.", "Kikapcsolta a Szigorút. Egy taps jól jöhet neki.") else tr("Over their minutes 3 times this week. A cheer might help.", "A héten háromszor túllépte a keretét. Egy taps jól jöhet neki.")
        } + if (fresh.size > 1) tr(" And ${fresh.size - 1} more from friends.", " És még ${fresh.size - 1} a barátaidtól.") else ""
        val open = android.app.PendingIntent.getActivity(
            // A call to the fire opens tend ready to join; the rest opens the friends list.
            c, if (first.kind == Kind.FIRE) 24 else 21,
            android.content.Intent(c, app.tend.MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, openFor(first.kind)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            NOTIFICATION_ID,
            android.app.Notification.Builder(c, CHANNEL).setSmallIcon(app.tend.R.drawable.ic_notification)
                .setContentTitle(first.kind.received(first.name)).setContentText(text)
                .setContentIntent(open).setAutoCancel(true)
                // Gone by itself: a call when it's over, the rest by the evening.
                .setTimeoutAfter(if (first.kind == Kind.FIRE) (FIRE_CALL_MS - (System.currentTimeMillis() - first.at)).coerceAtLeast(60_000L) else 12 * 3_600_000L)
                .build(),
        )
    }

    private fun parseNotes(body: String): List<Note> = runCatching {
        val a = JSONArray(body)
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val kind = Kind.of(o.optString("kind")) ?: return@mapNotNull null
            val at = runCatching { java.time.OffsetDateTime.parse(o.optString("created_at")).toInstant().toEpochMilli() }.getOrDefault(0L)
            Note(o.optLong("id"), o.optString("from_id"), o.optString("name").ifBlank { tr("A friend", "Egy barátod") }, o.optString("companion", "BO"), kind, at, o.optBoolean("cleared"), if (o.isNull("thing")) null else o.optString("thing"))
        }
    }.getOrDefault(emptyList())

    private const val CHANNEL = "friends"
    private const val NOTIFICATION_ID = 31
    private const val DAY_MS = 24 * 3_600_000L

    // An invite opened before logging in waits here until there's an account.
    private fun prefs(c: Context) = c.getSharedPreferences(Account.PREFS_NAME, Context.MODE_PRIVATE)
    fun pendingCode(c: Context): String? = prefs(c).getString("pending_invite", null)
    fun setPendingCode(c: Context, code: String?) = prefs(c).edit().apply { if (code == null) remove("pending_invite") else putString("pending_invite", code) }.apply()
}
