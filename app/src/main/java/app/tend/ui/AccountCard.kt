package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import app.tend.data.Account
import kotlinx.coroutines.launch

/**
 * Settings → Account. Signed out: one big "Continue with Google", and a small "Log in with e-mail
 * instead" that asks for the address, then the code from the e-mail (6 to 8 digits, as Supabase is set). Signed in: who, sign out, delete.
 * [onChanged] runs after signing in or out, so the app can save the profile and redraw.
 */
@Composable
fun AccountCard(onChanged: () -> Unit, onRestored: () -> Unit = {}, onSignedIn: () -> Unit = {}, onStartOver: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by androidx.compose.runtime.remember { mutableStateOf(Account.user(context)) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var useEmail by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var codeSent by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var lastBackup by androidx.compose.runtime.remember { mutableStateOf(app.tend.data.Backup.lastBackupAt(context)) }
    // A backup found on the server right after logging in, waiting for "Restore" or "Keep this phone's".
    var found by androidx.compose.runtime.remember { mutableStateOf<app.tend.data.Backup.Saved?>(null) }

    /** Right after logging in: offer the server's backup, or send this phone's if there's none. */
    suspend fun afterLogin() {
        // Couldn't reach the server: nothing is sent (it might hold an older camp); the 12-hourly backup asks again later.
        val saved = try { app.tend.data.Backup.fetch(context) } catch (_: app.tend.data.Backup.Unreachable) { onSignedIn(); return }
        // A phone with next to nothing on it yet (a new phone, a reinstall): the old camp comes back by itself.
        val fresh = app.tend.data.TendStore(context).daysTended <= 1 &&
            !context.getSharedPreferences("tend", android.content.Context.MODE_PRIVATE).getBoolean("started_over", false)
        if (saved != null && fresh) {
            app.tend.data.Backup.markChecked(context)
            app.tend.data.Backup.restore(context, saved.data)
            onRestored()
        } else if (saved != null) found = saved
        else {
            if (app.tend.data.Backup.upload(context)) lastBackup = app.tend.data.Backup.lastBackupAt(context)
            onSignedIn()
        }
    }

    fun run(block: suspend () -> Account.Result) {
        busy = true; message = null
        scope.launch {
            when (val r = block()) {
                Account.Result.Ok -> {
                    val wasSignedIn = user != null
                    user = Account.user(context)
                    onChanged()
                    if (!wasSignedIn && user != null) afterLogin()
                }
                is Account.Result.Failed -> message = r.message.ifBlank { null }
            }
            busy = false
        }
    }

    // Signed in earlier without having looked at the server's backup (offline then): look now.
    androidx.compose.runtime.LaunchedEffect(Unit) { if (user != null && !app.tend.data.Backup.checked(context)) afterLogin() }

    val u = user
    if (u != null) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Who: Bo, the name, the address.
        Row(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            CharacterView(app.tend.data.TendStore(context).avatar, app.tend.core.Mood.HAPPY, 52.dp, lightweight = true)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 12.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(u.name.ifBlank { u.email }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (u.name.isNotBlank()) Text(u.email, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
            }
        }
        val ago = if (lastBackup > 0) android.text.format.DateUtils.getRelativeTimeSpanString(lastBackup, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString() else null
        Group(tr("BACKUP", "MENTÉS"), key = "backup", open = true, summary = ago?.let { tr("Backed up $it", "Mentve: $it") } ?: tr("Not backed up yet", "Még nincs mentés")) {
            SettingItem(
                "chest", tr("Your garden, backed up", "A kerted mentése"),
                (ago?.let { tr("Backed up $it", "Mentve: $it") } ?: tr("Not backed up yet", "Még nincs mentés")) + tr(" · twice a day by itself", " · naponta kétszer magától"),
                onClick = if (busy) null else ({
                    busy = true; message = null
                    scope.launch {
                        if (app.tend.data.Backup.upload(context)) lastBackup = app.tend.data.Backup.lastBackupAt(context)
                        else message = tr("Couldn't back up. Check the connection and try again.", "Nem sikerült menteni. Nézd meg a kapcsolatot, és próbáld újra.")
                        busy = false
                    }
                }),
            ) { Value(if (busy) tr("Saving…", "Mentés…") else tr("Back up now", "Mentés most")) }
        }
        // What friends see of you (never your screen time or apps).
        val store = androidx.compose.runtime.remember { app.tend.data.TendStore(context) }
        var fire by androidx.compose.runtime.remember { mutableStateOf(store.shareFire) }
        Group(tr("WHAT FRIENDS SEE", "MIT LÁTNAK A BARÁTAID"), key = "friendsSee", open = true, summary = if (fire) tr("When you're planting", "Amikor ültetsz") else tr("Only your garden", "Csak a kerted")) {
            SwitchItem("friends", tr("When you're planting", "Amikor ültetsz"), tr("They see it growing, and can plant alongside", "Látják, hogy nő, és ültethetnek melléd"), fire) {
                fire = it; store.shareFire = it; scope.launch { app.tend.data.Friends.saveSettings(context) }
            }
            Text(tr("Your name, Bo and your garden show. Your minutes and apps never do.", "A neved, Bo és a kerted látszik. A perceid és az appjaid soha."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(start = 48.dp, bottom = 10.dp))
        }
        Group(tr("ACCOUNT", "FIÓK"), key = "account", open = true, summary = u.email) {
            SettingItem("person", tr("Sign out", "Kijelentkezés"), tr("Your garden stays on this phone", "A kerted ezen a telefonon marad"), onClick = { scope.launch { Account.signOut(context); user = null; onChanged() } }) { Chevron() }
            Divider()
            SettingItem("alert", tr("Delete account", "Fiók törlése"), tr("The account and its backup, from our server", "A fiók és a mentése, a szerverünkről"), onClick = { confirmDelete = true }, danger = true) { Chevron() }
            onStartOver?.let { start ->
                Divider()
                SettingItem("alert", tr("Start over", "Előről kezdem"), tr("Everything on this phone, gone", "Minden törlődik erről a telefonról"), onClick = start, danger = true) { Chevron() }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Coral) }
    } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Signed out: what an account gives, and the two ways in.
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().surface(radius = 22.dp).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            CharacterView(app.tend.data.TendStore(context).avatar, app.tend.core.Mood.HAPPY, 72.dp, lightweight = true)
            Text(tr("Keep your garden safe", "Őrizd meg a kerted"), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(tr("Back up your garden, and plant with friends. Optional: tend works fully without it.", "Mentsd el a kerted, és ültess a barátaiddal. Nem kötelező: a tend enélkül is teljes."), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (!useEmail) {
                PrimaryButton(if (busy) tr("Opening Google…", "Google megnyitása…") else tr("Continue with Google", "Folytatás Google-lel"), {
                    // Inside a popup the context is a wrapper: the activity is found under it.
                    generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull()
                        ?.let { a -> run { Account.signInWithGoogle(a) } }
                }, enabled = !busy, modifier = Modifier.padding(top = 6.dp))
                Text(
                    tr("Log in with e-mail instead", "Inkább e-maillel lépek be"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tappable { useEmail = true; message = null }.padding(vertical = 8.dp),
                )
            } else {
                OutlinedTextField(
                    email, { email = it; codeSent = false }, placeholder = { Text(tr("you@example.com", "te@pelda.hu")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (codeSent) OutlinedTextField(
                    code, { code = it.filter(Char::isDigit).take(8) }, placeholder = { Text(tr("Code from the e-mail", "Kód a levélből")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!codeSent) PrimaryButton(if (busy) tr("Sending…", "Küldés…") else tr("Send me a code", "Kérek egy kódot"), {
                    run { Account.sendEmailCode(email).also { if (it == Account.Result.Ok) { codeSent = true; message = tr("Check your inbox for the code.", "Nézd meg a postaládád: küldtünk egy kódot.") } } }
                }, enabled = !busy && "@" in email && "." in email.substringAfter('@'))
                else PrimaryButton(if (busy) tr("Logging in…", "Belépés…") else tr("Log in", "Belépés"), { run { Account.verifyEmailCode(context, email, code) } }, enabled = !busy && code.length >= 6)
                Text(
                    tr("Use Google instead", "Inkább Google-lel"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tappable { useEmail = false; codeSent = false; message = null }.padding(vertical = 8.dp),
                )
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (it == tr("Check your inbox for the code.", "Nézd meg a postaládád: küldtünk egy kódot.")) Brand.Moss else Brand.Coral) }
        }
        onStartOver?.let { start ->
            Group(tr("THIS PHONE", "EZ A TELEFON"), key = "thisPhone", open = true, summary = tr("Start over", "Előről kezdem")) {
                SettingItem("alert", tr("Start over", "Előről kezdem"), tr("Everything on this phone, gone", "Minden törlődik erről a telefonról"), onClick = start, danger = true) { Chevron() }
            }
        }
    }

    found?.let { saved ->
        val date = runCatching { java.time.OffsetDateTime.parse(saved.updatedAt).toLocalDate().toString() }.getOrDefault("")
        // What's in the backup, so it's clear what "Keep this phone's" would throw away.
        val prefs = saved.data.optJSONObject("prefs")
        fun pref(key: String) = prefs?.optJSONObject(key)?.opt("v")
        val coins = (pref("coins") as? Number)?.toInt() ?: 0
        val plants = saved.data.optJSONObject("files")?.optString("garden.csv").orEmpty().lines().count { it.isNotBlank() }
        var sure by androidx.compose.runtime.remember { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text(if (sure) tr("Replace the backup?", "Felülírod a mentést?") else tr("Restore your garden?", "Visszaállítod a kerted?")) },
            text = {
                Text(
                    if (sure) tr("The garden in the backup ($plants plants, $coins coins) will be gone for good.", "A mentett kert ($plants növény, $coins érme) végleg elvész.")
                    else tr("There's a backup from $date: $plants plants, $coins coins. Restoring brings it to this phone.", "Van egy mentésed ($date): $plants növény, $coins érme. A visszaállítás ezt hozza vissza erre a telefonra."),
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    found = null
                    app.tend.data.Backup.markChecked(context)
                    app.tend.data.Backup.restore(context, saved.data)
                    onRestored()
                }) { Text(tr("Restore", "Visszaállítás"), color = Brand.Moss) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    // Twice: the first tap only asks again.
                    if (!sure) { sure = true; return@TextButton }
                    found = null
                    scope.launch { if (app.tend.data.Backup.upload(context)) lastBackup = app.tend.data.Backup.lastBackupAt(context); onSignedIn() }
                }) { Text(if (sure) tr("Yes, replace it", "Igen, felülírom") else tr("Keep this phone's", "A telefoné marad"), color = if (sure) Brand.Coral else Brand.Muted) }
            },
            containerColor = Brand.Card,
        )
    }

    if (confirmDelete) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr("Delete your account?", "Törlöd a fiókod?")) },
        text = { Text(tr("This deletes your account and its backup on our server. What's on this phone stays.", "Ez törli a fiókod és a mentését a szerverünkről. Ami ezen a telefonon van, megmarad.")) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { confirmDelete = false; run { Account.deleteAccount(context).also { if (it == Account.Result.Ok) user = null } } }) {
                Text(tr("Delete", "Törlés"), color = Brand.Warn)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text(tr("Keep", "Mégsem")) } },
        containerColor = Brand.Card,
    )
}
