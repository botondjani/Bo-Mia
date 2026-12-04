package app.tend.ui

import app.tend.core.tr

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.sp
import app.tend.core.Avatar
import app.tend.data.Account
import app.tend.data.Friends
import kotlinx.coroutines.launch

/**
 * Friends: who they are (companion, name), calling them to the fire, buddies, inviting someone
 * (link, QR code, 6-letter code), typing a friend's code, and accepting an invite that was opened.
 * Without an account it says what an account gives and links to Settings.
 */
@Composable
fun FriendsCard(onOpenSettings: () -> Unit, onChanged: () -> Unit = {}, openInvite: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn = Account.user(context) != null
    var friends by remember { mutableStateOf<List<Friends.Friend>?>(null) }
    var offline by remember { mutableStateOf(false) }
    var inviting by rememberSaveable { mutableStateOf(openInvite && signedIn) }
    LaunchedEffect(openInvite) { if (openInvite && signedIn) inviting = true }
    var typing by rememberSaveable { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Pair<String, Friends.Friend>?>(null) }
    var removing by remember { mutableStateOf<Friends.Friend?>(null) }
    var blocking by remember { mutableStateOf<Friends.Friend?>(null) }
    var buddyAbout by remember { mutableStateOf<Friends.Friend?>(null) }
    var visiting by remember { mutableStateOf<Friends.Friend?>(null) }
    var note by rememberSaveable { mutableStateOf<String?>(null) }
    // Called to the fire in the last hour.
    var called by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) {
        Friends.sent(context)?.let { s ->
            called = s.used.filterValues { Friends.Kind.FIRE in it }.keys
        }
    }

    suspend fun reload() {
        val list = Friends.list(context)
        offline = list == null
        if (list != null) friends = list
        // A new friendship: said here too.
        Friends.takeNewFriends(context)?.let { note = it; onChanged() }
    }
    /** Looks a code up and asks before adding; says so when it's unknown. */
    suspend fun lookUp(code: String) {
        val owner = Friends.owner(context, code)
        if (owner != null) asking = code to owner else note = tr("That code isn't anyone's (or it's yours). Check it and try again.", "Ez a kód senkié (vagy a tiéd). Nézd meg, és próbáld újra.")
    }

    // What's new since you last looked (then it's seen): a few lines, not a history.
    val notes = remember { Friends.unseenNotes(context).take(4) }
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        Friends.markSeen(context)
        reload()
        Friends.pendingCode(context)?.let { code -> Friends.setPendingCode(context, null); lookUp(code) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        if (!signedIn) Card {
            Text(
                if (Friends.pendingCode(context) != null) tr("Someone invited you. Log in to accept.", "Valaki meghívott. Lépj be, hogy elfogadhasd.")
                else tr("Friends need an account, so you can find each other.", "A barátokhoz fiók kell, hogy megtaláljátok egymást."),
                style = MaterialTheme.typography.bodyMedium,
            )
            PrimaryButton(tr("Log in", "Belépés"), onOpenSettings)
        } else {
            // What to do first, at the top: invite, or type the code someone sent.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(tr("Invite a friend", "Meghívás"), { inviting = true }, modifier = Modifier.weight(1f))
                SecondaryButton(tr("Enter a code", "Kód megadása"), { typing = true }, modifier = Modifier.weight(1f))
            }
        }
        // What friends can do together, said once, plainly.
        Card {
            Text(tr("TOGETHER", "EGYÜTT"), style = MaterialTheme.typography.labelSmall)
            Together("fire", tr("Call to the fire", "Hívás a tűzhöz"), tr("They get a note; put your phones down at the same time.", "Értesítést kap, és egyszerre teszitek le a telefont."))
            Together("flower", tr("Visit their garden", "Kertlátogatás"), tr("See what grew for them this week.", "Megnézed, mi nőtt nála a héten."))
            Together("heart", tr("A buddy", "Pajtás"), tr("Hears from tend if you turn Strict off, or go over 3 times in a week.", "Szólunk neki, ha kikapcsolod a Szigorút, vagy egy héten 3-szor túllépsz."))
        }
        if (signedIn) {
            val list = friends.orEmpty()
            if (notes.isNotEmpty()) Card { notes.forEach { n -> NoteRow(n) } }
            // Asked to be someone's buddy: yes or no, right here.
            list.filter { it.buddyIn == "asked" }.forEach { f ->
                Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr("${f.name} asks you to be their buddy: you'll hear from tend if they turn Strict off or go over their minutes 3 times in a week. Nothing else, and either of you can stop it any time.",
                            "${f.name} a pajtásának kér: szólunk neked, ha kikapcsolja a Szigorút, vagy egy héten háromszor túllépi a keretét. Mást nem, és bármelyikőtök bármikor kiléphet."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipButton(tr("Yes", "Vállalom"), { scope.launch { if (Friends.buddyAnswer(context, f.id, true)) { note = tr("You're ${f.name}'s buddy now.", "Mostantól ${f.name} pajtása vagy."); reload() } } })
                        ChipButton(tr("No", "Most nem"), { scope.launch { if (Friends.buddyAnswer(context, f.id, false)) reload() } }, filled = false)
                    }
                }
            }
            Text(if (list.isEmpty()) tr("YOUR FRIENDS", "A BARÁTAID") else tr("YOUR FRIENDS · ${list.size}", "A BARÁTAID · ${list.size}"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            if (list.isEmpty()) Text(
                if (offline) tr("Can't reach the server right now.", "Most nem érjük el a szervert.") else tr("No friends yet. Invite someone: when they accept, they show up here.", "Még nincs barátod. Hívj meg valakit: ha elfogadja, itt jelenik meg."),
                style = MaterialTheme.typography.bodyMedium,
            )
            list.forEach { f ->
                FriendRow(
                    f, onVisit = { visiting = f },
                    called = f.id in called,
                    onCall = {
                        called = called + f.id
                        scope.launch {
                            if (Friends.send(context, f.id, Friends.Kind.FIRE)) { note = tr("${f.name} hears the call. Put your phone down and meet at the fire.", "${f.name} hallja a hívást. Tedd le a telefont, és találkoztok a tűznél."); app.tend.data.Stats.log(context, "fire_call") }
                            else { called = called - f.id; note = tr("Couldn't call ${f.name} right now (once an hour to each friend).", "Most nem sikerült hívni: ${f.name} (egy barátot óránként egyszer lehet).") }
                        }
                    },
                    onBuddy = { buddyAbout = f },
                    onBlock = { blocking = f },
                ) { removing = f }
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
    }

    if (inviting) InviteDialog { inviting = false }
    visiting?.let { f -> FriendGarden(f) { visiting = null } }
    if (typing) EnterCodeDialog(onDismiss = { typing = false }) { code -> typing = false; note = null; scope.launch { lookUp(code) } }
    asking?.let { (code, owner) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { asking = null },
            icon = { Face(owner.companion, 72) },
            title = { Text(tr("Add ${owner.name} as a friend?", "Felveszed barátnak: ${owner.name}?")) },
            text = { Text(tr("You'll see each other's name, companion and garden, and when the other one puts the phone down. Nothing else: not your apps or minutes.", "Látjátok majd egymás nevét, társát és kertjét, és azt, ha a másik leteszi a telefont. Mást nem: sem az appjaidat, sem a perceidet.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    asking = null
                    scope.launch { if (Friends.accept(context, code)) reload() else note = tr("Couldn't add them. Try again in a moment.", "Nem sikerült felvenni. Próbáld újra egy pillanat múlva.") }
                }) { Text(tr("Add", "Hozzáadás"), color = Brand.Moss) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { asking = null }) { Text(tr("Not now", "Most nem")) } },
            containerColor = Brand.Card,
        )
    }
    blocking?.let { f ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { blocking = null },
            title = { Text(tr("Block ${f.name}?", "Letiltod: ${f.name}?")) },
            text = { Text(tr("You stop being friends, and neither of you can add the other again. They won't be told.", "Nem lesztek többé barátok, és egyikőtök sem veheti fel újra a másikat. Ő nem kap róla értesítést.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { blocking = null; scope.launch { Friends.block(context, f.id); reload() } }) { Text(tr("Block", "Tiltás"), color = Brand.Warn) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { blocking = null }) { Text(tr("Keep", "Mégsem")) } },
            containerColor = Brand.Card,
        )
    }
    // A buddy: asking, taking it back, or ending it.
    buddyAbout?.let { f ->
        val mine = friends.orEmpty().count { it.buddyOut != null }
        val max = Friends.buddiesMax(context)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { buddyAbout = null },
            icon = { Face(f.companion, 56) },
            title = { Text(if (f.buddyOut == null && f.buddyIn == null) tr("Ask ${f.name} to be your buddy?", "Pajtásnak kéred: ${f.name}?") else tr("${f.name} and you", "${f.name} és te")) },
            text = {
                Text(
                    when {
                        f.buddyOut == "yes" -> tr("${f.name} is your buddy: they hear when you turn Strict off or go over your minutes 3 times in a week.", "${f.name} a pajtásod: szólunk neki, ha kikapcsolod a Szigorút, vagy egy héten háromszor túllépted a keretet.")
                        f.buddyOut == "asked" -> tr("Asked. Waiting for ${f.name} to say yes.", "Elküldve. Várjuk, hogy ${f.name} igent mondjon.")
                        f.buddyIn == "yes" -> tr("You're ${f.name}'s buddy.", "Te vagy ${f.name} pajtása.")
                        mine >= max -> if (max == 1) tr("You have a buddy already. With Plus you can have three.", "Már van pajtásod. Plusszal három is lehet.") else tr("You have three buddies already.", "Már három pajtásod van.")
                        else -> tr("If you agree, ${f.name} hears from tend when you turn Strict off or go over your minutes 3 times in a week. Nothing else: not your apps or minutes. Either of you can stop it any time.", "Ha elfogadja, ${f.name} értesítést kap, ha kikapcsolod a Szigorút, vagy egy héten háromszor túllépted a keretet. Mást nem: sem az appjaidat, sem a perceidet. Bármelyikőtök bármikor kiléphet.")
                    },
                )
            },
            confirmButton = {
                val pact = f.buddyOut != null || f.buddyIn != null
                when {
                    pact -> androidx.compose.material3.TextButton(onClick = { buddyAbout = null; scope.launch { Friends.buddyLeave(context, f.id); reload() } }) {
                        Text(if (f.buddyOut == "asked" && f.buddyIn == null) tr("Take it back", "Visszavonom") else tr("End it", "Kilépek"), color = Brand.Warn)
                    }
                    mine < max -> androidx.compose.material3.TextButton(onClick = {
                        buddyAbout = null
                        scope.launch { note = if (Friends.buddyAsk(context, f.id)) tr("Asked ${f.name}.", "Elküldve: ${f.name}.") else tr("Couldn't ask right now.", "Most nem sikerült elküldeni."); reload() }
                    }) { Text(tr("Ask", "Kérem"), color = Brand.Moss) }
                    else -> {}
                }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { buddyAbout = null }) { Text(tr("Close", "Bezárás"), color = Brand.Muted) } },
            containerColor = Brand.Card,
        )
    }
    removing?.let { f ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("Remove ${f.name}?", "Eltávolítod: ${f.name}?")) },
            text = { Text(tr("You'll stop being friends. They won't be told, and your invite code changes so an old link can't add you back.", "Nem lesztek többé barátok. Ő nem kap róla értesítést, a meghívókódod pedig megváltozik, hogy egy régi linkkel ne vehessen fel újra.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { removing = null; scope.launch { Friends.remove(context, f.id); reload() } }) { Text(tr("Remove", "Eltávolítás"), color = Brand.Warn) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text(tr("Keep", "Mégsem")) } },
            containerColor = Brand.Card,
        )
    }
}


/** One thing friends can do together: an icon, what it is, what it does. */
@Composable
private fun Together(icon: String, title: String, what: String) = Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
    TendIcons.Badge(icon, 36.dp)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(what, style = MaterialTheme.typography.bodySmall)
    }
}

/** A friend: their face, how they're doing, and the two things to do with them; the rest behind ⋮. */
@Composable
private fun FriendRow(f: Friends.Friend, onVisit: () -> Unit, called: Boolean = false, onCall: () -> Unit = {}, onBuddy: () -> Unit = {}, onBlock: () -> Unit = {}, onRemove: () -> Unit) = Column(
    Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Face(f.companion, 44)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            val now = System.currentTimeMillis()
            val grown = app.tend.core.GardenShare.decode(f.garden).plants.count { it.grown }
            val line = listOfNotNull(
                tr("Phone down now", "Most leteszi a telefont").takeIf { (f.focusUntil ?: 0) > now },
                tr("$grown plants", "$grown növény"),
                tr("Your buddy", "Pajtás").takeIf { f.buddyOut == "yes" || f.buddyIn == "yes" },
            ).joinToString(" · ")
            Text(line, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        Box {
            var more by remember { mutableStateOf(false) }
            Box(Modifier.size(44.dp).clip(CircleShape).tappable(label = tr("More", "Egyebek")) { more = true }.semantics { contentDescription = tr("More", "Egyebek") }, contentAlignment = Alignment.Center) {
                Text("\u22EE", style = MaterialTheme.typography.titleLarge, color = Brand.Muted)
            }
            androidx.compose.material3.DropdownMenu(expanded = more, onDismissRequest = { more = false }, containerColor = Brand.Card) {
                androidx.compose.material3.DropdownMenuItem(text = { Text(if (f.buddyOut != null || f.buddyIn == "yes") tr("Buddy", "Pajtás") else tr("Ask to be your buddy", "Pajtásnak kérem")) }, onClick = { more = false; onBuddy() })
                androidx.compose.material3.DropdownMenuItem(text = { Text(tr("Remove ${f.name}", "Eltávolítás: ${f.name}"), color = Brand.Warn) }, onClick = { more = false; onRemove() })
                androidx.compose.material3.DropdownMenuItem(text = { Text(tr("Block ${f.name}", "Tiltás: ${f.name}"), color = Brand.Warn) }, onClick = { more = false; onBlock() })
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(if (called) Brand.Sage else Brand.Moss)
                .then(if (called) Modifier else Modifier.tappable(onClick = onCall)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            TendIcons.Glyph("fire", 16.dp, tint = if (called) Brand.Muted else Brand.OnMoss)
            Spacer(Modifier.width(6.dp))
            Text(if (called) tr("Called", "Hívva") else tr("Call to the fire", "Hívás a tűzhöz"), style = MaterialTheme.typography.labelMedium, color = if (called) Brand.Muted else Brand.OnMoss, maxLines = 1)
        }
        Row(
            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(Brand.Sage).tappable(onClick = onVisit),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            TendIcons.Glyph("flower", 16.dp, tint = Brand.Moss)
            Spacer(Modifier.width(6.dp))
            Text(tr("Their garden", "A kertje"), style = MaterialTheme.typography.labelMedium, color = Brand.Moss, maxLines = 1)
        }
    }
}

/** The friends page: what to do first at the top, what you can do together, then your friends. */
@Composable
fun FriendsScreen(onOpenSettings: () -> Unit, onChanged: () -> Unit, openInvite: Boolean, onBack: () -> Unit) = Column(
    Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(top = Space.s, bottom = Space.xl),
    verticalArrangement = Arrangement.spacedBy(Space.m),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
        Spacer(Modifier.width(Space.m))
        Text(tr("Friends", "Barátok"), style = MaterialTheme.typography.headlineMedium)
    }
    FriendsCard(onOpenSettings, onChanged, openInvite)
}

/** "Anna calls you to the campfire · 2 hours ago" */
@Composable
private fun NoteRow(n: Friends.Note) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Face(n.companion, 28)
    Spacer(Modifier.width(10.dp))
    Text(n.kind.received(n.name), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Text(
        android.text.format.DateUtils.getRelativeTimeSpanString(n.at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(),
        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
    )
}

/** A friend's garden: their companion as they're dressed, and their latest plants with their decorations. */
@Composable
private fun FriendGarden(f: Friends.Friend, onClose: () -> Unit) = androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
    val shared = remember(f.garden) { app.tend.core.GardenShare.decode(f.garden) }
    Column(Modifier.fillMaxWidth().surface(radius = 28.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides shared.worn.map { it.accessory }.toSet()) {
                CharacterView(runCatching { Avatar.valueOf(f.companion) }.getOrDefault(Avatar.BO), app.tend.core.Mood.HAPPY, 56.dp, lightweight = true)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("${f.name}'s garden", "${f.name} kertje"), style = MaterialTheme.typography.titleLarge)
                Text(
                    if (shared.plants.isEmpty()) tr("Nothing growing yet.", "Még nem nő benne semmi.") else gardenLine(shared.plants),
                    style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                )
            }
        }
        GardenBed(shared.plants, minRows = 2, decor = shared.decor)
        SecondaryButton(tr("Close", "Bezárás"), onClose)
    }
}

/** A friend's companion, as a small round face. */
@Composable
internal fun Face(companion: String, sizeDp: Int) {
    val avatar = runCatching { Avatar.valueOf(companion) }.getOrDefault(Avatar.BO)
    val bmp = remember(avatar) { CharacterPainter.bitmap(avatar, app.tend.core.Mood.HAPPY, sizeDp * 3).asImageBitmap() }
    Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(Brand.Sage), contentAlignment = Alignment.Center) {
        Image(bmp, null, Modifier.size((sizeDp * 0.85f).dp))
    }
}

/** Your invite: the code, a QR code to scan side by side, and a link to send. */
@Composable
private fun InviteDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { code = Friends.myInvite(context); failed = code == null }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().surface(radius = 28.dp).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Invite a friend", "Hívj meg egy barátot"), style = MaterialTheme.typography.titleLarge)
            val c = code
            when {
                c != null -> {
                    val qr = remember(c) { qrBitmap(Friends.inviteLink(c), 480).asImageBitmap() }
                    Box(Modifier.size(200.dp).clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color.White).padding(12.dp)) {
                        Image(qr, tr("QR code for your invite", "QR-kód a meghívódhoz"), Modifier.fillMaxWidth())
                    }
                    Text(tr("Scan it with their phone's camera, or send the link.", "Olvassa be a telefonja kamerájával, vagy küldd el a linket."), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Text(c.chunked(3).joinToString(" "), style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp), color = Brand.Moss)
                    PrimaryButton(tr("Send the link", "Link küldése"), {
                        val text = tr("Let's put our phones down together in tend! Open this on your phone: ${Friends.inviteLink(c)}\nOr in tend: Friends → Enter a code: $c", "Tegyük le együtt a telefont a tendben! Nyisd meg ezt a telefonodon: ${Friends.inviteLink(c)}\nVagy a tendben: Barátok → Kód megadása: $c")
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Invite a friend", "Hívj meg egy barátot")))
                    })
                }
                failed -> Text(tr("Can't reach the server right now. Try again in a moment.", "Most nem érjük el a szervert. Próbáld újra egy pillanat múlva."), style = MaterialTheme.typography.bodyMedium)
                else -> Text(tr("Getting your code…", "Kérjük a kódod…"), style = MaterialTheme.typography.bodyMedium)
            }
            SecondaryButton(tr("Close", "Bezárás"), onDismiss)
        }
    }
}

@Composable
private fun EnterCodeDialog(onDismiss: () -> Unit, onCode: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val code = Friends.codeFrom(text)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().surface(radius = 28.dp).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Enter a friend's code", "Add meg egy barátod kódját"), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                text, { text = it.take(80) }, placeholder = { Text(tr("ABC 234, or their link", "ABC 234, vagy a linkje")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(tr("Find", "Keresés"), { code?.let(onCode) }, enabled = code != null)
            SecondaryButton(tr("Close", "Bezárás"), onDismiss)
        }
    }
}

/** A QR code as a bitmap (black on white, no margin). */
fun qrBitmap(text: String, size: Int): Bitmap {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 0))
    val bmp = Bitmap.createBitmap(m.width, m.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until m.width) for (y in 0 until m.height) bmp.setPixel(x, y, if (m[x, y]) 0xFF1D2A23.toInt() else 0xFFFFFFFF.toInt())
    return bmp
}
