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
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.sp
import app.tend.core.Avatar
import app.tend.data.Account
import app.tend.data.Friends
import kotlinx.coroutines.launch

/**
 * Friends: who they are (companion, name, their island), planting together (calling them, or joining
 * one planting now, both opening the quick picker), their calls with a "Plant" button, inviting someone
 * (link, QR code, 6-letter code), typing a friend's code, and accepting an invite that was opened.
 * Without an account it says what an account gives and links to Settings.
 */
@Composable
fun FriendsCard(onOpenSettings: () -> Unit, onChanged: () -> Unit = {}, openInvite: Boolean = false, onPlantWith: (String) -> Unit = {}, onCallFriend: (id: String, name: String) -> Unit = { _, n -> onPlantWith(n) }) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn = Account.user(context) != null
    // The last known list straight away; the server's answer replaces it a moment later.
    var friends by remember { mutableStateOf(if (signedIn) Friends.cached(context) else null) }
    var offline by remember { mutableStateOf(false) }
    var inviting by rememberSaveable { mutableStateOf(openInvite && signedIn) }
    LaunchedEffect(openInvite) { if (openInvite && signedIn) inviting = true }
    var typing by rememberSaveable { mutableStateOf(false) }
    // A friend's garden and the invite open out of what was tapped (and close back into it).
    val origins = rememberOrigins()
    var inviteFrom by remember { mutableStateOf("invite") }
    var asking by remember { mutableStateOf<Pair<String, Friends.Friend>?>(null) }
    var removing by remember { mutableStateOf<Friends.Friend?>(null) }
    var blocking by remember { mutableStateOf<Friends.Friend?>(null) }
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
    // Only calls to plant together now (older kinds of notes are gone from the app).
    val notes = remember { Friends.unseenNotes(context).filter { it.kind == Friends.Kind.FIRE }.take(4) }
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        Friends.markSeen(context)
        reload()
        Friends.pendingCode(context)?.let { code -> Friends.setPendingCode(context, null); lookUp(code) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        // What friends are for here, at the top: planting together.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF1F3A2C), Color(0xFF16261D)) else listOf(Color(0xFFDDEFD6), Color(0xFFF1F8EC))))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(84.dp)) { plantOnIsland(app.tend.core.Species.TWINFLOWER, 4, size.width, size.height, 2) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Plant together", "Ültessetek együtt"), style = MaterialTheme.typography.titleLarge)
                Text(tr("Ask a friend: put your phones down at the same time, and a twinflower grows for both of you, with extra coins.", "Hívj egy barátot: tegyétek le egyszerre a telefont, és mindkettőtöknél nő egy ikervirág is, plusz érmékkel."), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (!signedIn) Card {
            Text(
                if (Friends.pendingCode(context) != null) tr("Someone invited you. Log in to accept.", "Valaki meghívott. Lépj be, hogy elfogadhasd.")
                else tr("Friends need an account, so you can find each other.", "A barátokhoz fiók kell, hogy megtaláljátok egymást."),
                style = MaterialTheme.typography.bodyMedium,
            )
            PrimaryButton(tr("Log in", "Belépés"), onOpenSettings)
        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Adding someone: invite, or type the code someone sent.
            SecondaryButton(tr("Invite a friend", "Meghívás"), { inviteFrom = "invite"; inviting = true }, modifier = Modifier.weight(1f).origin(origins, "invite"))
            SecondaryButton(tr("Enter a code", "Kód megadása"), { typing = true }, modifier = Modifier.weight(1f).origin(origins, "code"))
        }
        // The invite's gift: a splendid bleeding heart as both of your next plants (lost if it wilts).
        if (signedIn) {
            val store = remember { app.tend.data.TendStore(context) }
            var giftNew by remember(friends) { mutableStateOf(store.giftNew) }
            val have = remember(friends) { store.giftPending > 0 }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (giftNew) Color(0xFFFDE3EC) else Brand.Card)
                    .tappable(label = if (have) tr("Got it", "Rendben") else tr("Invite a friend", "Meghívás")) {
                        if (have) { giftNew = false; store.giftNew = false } else { inviteFrom = "gift"; inviting = true }
                    }
                    .origin(origins, "gift").padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeciesIcon(app.tend.core.Species.BLEEDING_HEART, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when { giftNew -> tr("A gift: the bleeding heart!", "Ajándék: Szívvirág!"); have -> tr("Your bleeding heart is waiting", "Vár a Szívvirágod"); else -> tr("A plant you can't buy", "Egy növény, amit nem lehet megvenni") },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (have) tr("For bringing a friend. It's among your seeds: however long it grows, it's splendid. If it wilts, it's gone.", "Azért, mert elhoztál egy barátot. Ott van a magjaid között: bármeddig növeszted, pompás lesz. Ha elhervad, elveszik.")
                        else tr("Invite a friend: when you're friends in tend, you both get a bleeding heart to plant, splendid however long it grows.", "Hívj meg egy barátot: ha barátok lesztek a tendben, mindketten kaptok egy Szívvirágot, ami bármeddig növesztitek, pompás lesz."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (signedIn) {
            val list = friends.orEmpty()
            Box(Modifier.origin(origins, "goal")) { WeekGoalCard(list, onInvite = { inviteFrom = "goal"; inviting = true }) { coins -> note = tr("The shared goal is reached: +$coins coins!", "Megvan a közös cél: +$coins érme!"); onChanged() } }
            if (notes.isNotEmpty()) Card { notes.forEach { n -> NoteRow(n) { onPlantWith(n.name) } } }
            Text(if (list.isEmpty()) tr("YOUR FRIENDS", "A BARÁTAID") else tr("YOUR FRIENDS · ${list.size}", "A BARÁTAID · ${list.size}"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            if (list.isEmpty()) Text(
                if (offline) tr("Can't reach the server right now.", "Most nem érjük el a szervert.") else tr("No friends yet. Invite someone: when they accept, they show up here.", "Még nincs barátod. Hívj meg valakit: ha elfogadja, itt jelenik meg."),
                style = MaterialTheme.typography.bodyMedium,
            )
            list.forEach { f ->
                FriendRow(
                    f, onVisit = { visiting = f }, modifier = Modifier.origin(origins, f.id),
                    called = f.id in called,
                    // Planting together: they get a call, and you choose what to plant right away.
                    // Planting together: you choose what to plant; they're called only once your own plant has started.
                    onCall = { onCallFriend(f.id, f.name) },
                    // Already planting: no call needed, just join.
                    onJoin = { onPlantWith(f.name) },
                    onBlock = { blocking = f },
                ) { removing = f }
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
    }

    if (inviting) ExpandFrom(origins, inviteFrom, onClosed = { inviting = false }, overPage = true, color = Brand.Card) { close -> InviteDialog(close) }
    visiting?.let { f ->
        ExpandFrom(origins, f.id, onClosed = { visiting = null }, overPage = true, color = Brand.Card) { close -> FriendGarden(f, onPlant = { visiting = null; onPlantWith(f.name) }, onClose = close) }
    }
    if (typing) ExpandFrom(origins, "code", onClosed = { typing = false }, overPage = true, color = Brand.Card) { close ->
        EnterCodeDialog(onDismiss = close) { code -> close(); note = null; scope.launch { lookUp(code) } }
    }
    // Someone's invite (a QR code scanned, a link, a code typed): who they are, as a small profile —
    // their companion, name, garden and week — and becoming friends with one tap.
    asking?.let { (code, owner) ->
        PopupSheet(onDismiss = { asking = null }, centered = true) {
            val shared = remember(owner.garden) { app.tend.core.GardenShare.decode(owner.garden) }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Face(owner.companion, 80)
                Text(owner.name, style = MaterialTheme.typography.headlineSmall)
                Text(tr("invites you to tend", "meghívott a tendbe"), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                if (shared.plants.isNotEmpty()) GardenBed(finest(shared.plants, 12), Modifier.width(200.dp))
                Text(weekLine(owner), style = MaterialTheme.typography.bodySmall, color = Brand.Moss)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFDE3EC)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpeciesIcon(app.tend.core.Species.BLEEDING_HEART, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("As friends, you both get a bleeding heart: splendid however long it grows.", "Barátként mindketten kaptok egy Szívvirágot: bármeddig növesztitek, pompás lesz."), style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    tr("You'll see each other's name, companion and garden, and when the other one puts the phone down. Not your apps or minutes.", "Látjátok egymás nevét, társát és kertjét, és azt, ha a másik leteszi a telefont. Az appjaidat és a perceidet nem."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(tr("Not now", "Most nem"), { asking = null }, modifier = Modifier.weight(1f))
                    PrimaryButton(tr("Be friends", "Barátok leszünk"), {
                        asking = null
                        scope.launch {
                            if (Friends.accept(context, code)) { reload(); note = tr("You're friends with ${owner.name} now.", "Mostantól barátok vagytok: ${owner.name}.") }
                            else note = tr("Couldn't add them. Try again in a moment.", "Nem sikerült felvenni. Próbáld újra egy pillanat múlva.")
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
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


/** A friend: their week's island, how they're doing, and asking them to plant together; the rest behind ⋮. */
@Composable
private fun FriendRow(f: Friends.Friend, onVisit: () -> Unit, modifier: Modifier = Modifier, called: Boolean = false, onCall: () -> Unit = {}, onJoin: () -> Unit = {}, onBlock: () -> Unit = {}, onRemove: () -> Unit) = Row(
    modifier.fillMaxWidth().surface(radius = 22.dp).tappable(label = tr("See ${f.name}'s garden", "${f.name} kertje"), onClick = onVisit).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val shared = remember(f.garden) { app.tend.core.GardenShare.decode(f.garden) }
    Box(Modifier.width(110.dp)) { GardenBed(finest(shared.plants, 12)) }
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
            Box {
                var more by remember { mutableStateOf(false) }
                Box(Modifier.size(40.dp).clip(CircleShape).tappable(label = tr("More", "Egyebek")) { more = true }.semantics { contentDescription = tr("More", "Egyebek") }, contentAlignment = Alignment.Center) {
                    Text("\u22EE", style = MaterialTheme.typography.titleLarge, color = Brand.Muted)
                }
                androidx.compose.material3.DropdownMenu(expanded = more, onDismissRequest = { more = false }, containerColor = Brand.Card) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text(tr("Remove ${f.name}", "Eltávolítás: ${f.name}"), color = Brand.Warn) }, onClick = { more = false; onRemove() })
                    androidx.compose.material3.DropdownMenuItem(text = { Text(tr("Block ${f.name}", "Tiltás: ${f.name}"), color = Brand.Warn) }, onClick = { more = false; onBlock() })
                }
            }
        }
        val now = System.currentTimeMillis()
        val until = f.focusUntil?.takeIf { it > now }
        Text(
            until?.let { tr("Planting now · ${((it - now) / 60_000).coerceAtLeast(1)} min to go", "Most ültet · még ${((it - now) / 60_000).coerceAtLeast(1)} perc") }
                ?: weekLine(f),
            style = MaterialTheme.typography.bodySmall, color = if (until != null) Brand.Moss else Brand.Muted, maxLines = 1,
        )
        // Planting now: join them. Otherwise: call them (once an hour), and plant yourself.
        val asked = called && until == null
        Row(
            Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (asked) Brand.Sage else Brand.Moss)
                .then(if (asked) Modifier else Modifier.tappable(onClick = if (until != null) onJoin else onCall)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TendIcons.Glyph("sprout", 16.dp, tint = if (asked) Brand.Muted else Brand.OnMoss)
            Spacer(Modifier.width(6.dp))
            Text(
                when { until != null -> tr("Plant alongside", "Ültess mellé"); asked -> tr("Called", "Hívva"); else -> tr("Plant together", "Ültessünk együtt") },
                style = MaterialTheme.typography.labelMedium, color = if (asked) Brand.Muted else Brand.OnMoss, maxLines = 1,
            )
        }
    }
}

/** The friends page: what to do first at the top, what you can do together, then your friends. */
@Composable
fun FriendsScreen(
    onOpenSettings: () -> Unit, onChanged: () -> Unit, openInvite: Boolean, coins: Int, onShop: () -> Unit,
    onPlantWith: (String) -> Unit = {},
    onCallFriend: (id: String, name: String) -> Unit = { _, n -> onPlantWith(n) },
) = androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
    // Like home: it fits the screen, and only gives a little when pulled.
    val screenH = maxHeight
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.m)
            .heightIn(min = screenH - Space.xs - Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        PageHeader(tr("Friends", "Barátok"), coins, onShop, onOpenSettings)
        FriendsCard(onOpenSettings, onChanged, openInvite, onPlantWith, onCallFriend)
    }
}

/** "Anna asks you to plant together · 5 minutes ago", and planting with her right there. */
@Composable
private fun NoteRow(n: Friends.Note, onPlant: () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Face(n.companion, 32)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        Text(n.kind.received(n.name), style = MaterialTheme.typography.bodyMedium)
        Text(
            android.text.format.DateUtils.getRelativeTimeSpanString(n.at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(),
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
    }
    Spacer(Modifier.width(8.dp))
    Box(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(Brand.Moss).tappable(onClick = onPlant).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(tr("Plant", "Ültetek"), style = MaterialTheme.typography.labelMedium, color = Brand.OnMoss, maxLines = 1)
    }
}

/** A friend's garden: their companion as they're dressed, and their latest plants with their decorations. */
@Composable
private fun FriendGarden(f: Friends.Friend, onPlant: () -> Unit, onClose: () -> Unit) {
    val shared = remember(f.garden) { app.tend.core.GardenShare.decode(f.garden) }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides shared.worn.map { it.accessory }.toSet()) {
                CharacterView(runCatching { Avatar.valueOf(f.companion) }.getOrDefault(Avatar.BO), app.tend.core.Mood.HAPPY, 56.dp, lightweight = true)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("${f.name}'s garden", "${f.name} kertje"), style = MaterialTheme.typography.titleLarge)
                Text(weekLine(f), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            }
        }
        GardenBed(shared.plants)
        // What the island shows: their last plantings (up to 30), not a week or a month.
        Text(
            if (shared.plants.isEmpty()) tr("Nothing has grown here yet.", "Itt még nem nőtt semmi.")
            else tr("On the island: their last ${shared.plants.size} plantings", "A szigeten: az utolsó ${shared.plants.size} ültetése") + " · " + gardenLine(shared.plants),
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        val planting = (f.focusUntil ?: 0) > System.currentTimeMillis()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(tr("Close", "Bezárás"), onClose, modifier = Modifier.weight(1f))
            PrimaryButton(if (planting) tr("Plant alongside", "Ültess mellé") else tr("Plant", "Ültetek"), onPlant, modifier = Modifier.weight(1f))
        }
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
    // The code as last known straight away (it doesn't change), then checked; the QR made off the main thread.
    val prefs = remember { context.getSharedPreferences(app.tend.data.Account.PREFS_NAME, android.content.Context.MODE_PRIVATE) }
    var code by remember { mutableStateOf(prefs.getString("my_invite", null)) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val fresh = Friends.myInvite(context)
        if (fresh != null) { code = fresh; prefs.edit().putString("my_invite", fresh).apply() }
        failed = code == null
    }
    val qr by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, code) {
        value = code?.let { c -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { qrBitmap(Friends.inviteLink(c), 480).asImageBitmap() } }
    }
    run {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Invite a friend", "Hívj meg egy barátot"), style = MaterialTheme.typography.titleLarge)
            val c = code
            when {
                c != null -> {
                    Box(Modifier.size(200.dp).clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color.White).padding(12.dp)) {
                        androidx.compose.animation.AnimatedVisibility(qr != null, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200))) {
                            qr?.let { Image(it, tr("QR code for your invite", "QR-kód a meghívódhoz"), Modifier.fillMaxWidth()) }
                        }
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
    run {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

/**
 * The week's goal with friends: everyone's plants grown this week, added up, towards five each. Each
 * of you gets the coins on your own phone once it's reached. Friends see only the number.
 */
@Composable
private fun WeekGoalCard(friends: List<Friends.Friend>, onInvite: () -> Unit, onReward: (Int) -> Unit) {
    val context = LocalContext.current
    val store = remember { app.tend.data.TendStore(context) }
    val today = java.time.LocalDate.now()
    val goal = remember(friends) {
        app.tend.core.WeeklyGoal.of(
            app.tend.core.WeeklyGoal.Member(tr("You", "Te"), store.avatar.name, app.tend.core.WeeklyGoal.mine(store.garden(), today), me = true),
            friends.map { Triple(app.tend.core.WeeklyGoal.Member(it.name, it.companion, 0), it.week, it.weekPlants) },
            today,
        )
    }
    LaunchedEffect(goal.done) {
        if (goal.done && goal.members.size >= 2 && store.claimWeekGoal(app.tend.core.WeeklyGoal.key(today))) onReward(app.tend.core.WeeklyGoal.REWARD)
    }
    // Each person's colour on the bar and by their name: yours is the deep green.
    val colors = listOf(Brand.Moss, Brand.Mint, Brand.Sky, Brand.Sunny, Color(0xFFE9A58F), Color(0xFFB9A3E0))
    Column(Modifier.fillMaxWidth().surface(radius = 24.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("SHARED GOAL THIS WEEK", "KÖZÖS HETI CÉL"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
            val left = app.tend.core.WeeklyGoal.daysLeft(today)
            Text(if (left <= 1) tr("last day", "utolsó nap") else tr("$left days left", "még $left nap"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Text("${goal.total}", style = MaterialTheme.typography.headlineLarge, color = Brand.Moss)
            Text(tr(" / ${goal.target} plants", " / ${goal.target} növény"), style = MaterialTheme.typography.titleMedium, color = Brand.Muted, modifier = Modifier.padding(bottom = 5.dp).weight(1f))
            if (goal.done) Row(
                Modifier.clip(RoundedCornerShape(50)).background(Brand.Sunny.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TendIcons.Glyph("trophy", 14.dp, tint = Brand.Moss); Spacer(Modifier.width(5.dp))
                Text(tr("Reached", "Megvan"), style = MaterialTheme.typography.labelMedium, color = Brand.Moss)
            }
        }
        // The bar: each person's share in their colour, side by side.
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
            drawRoundRect(Brand.Mint.copy(alpha = 0.22f), cornerRadius = r)
            clipPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }) {
                var x = 0f
                goal.members.forEachIndexed { i, m ->
                    val w = size.width * m.plants / goal.target.toFloat()
                    if (w > 0f) drawRect(colors[i % colors.size], androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(minOf(w, size.width - x), size.height))
                    x += w
                    if (x < size.width && w > 0f) drawRect(Brand.Card, androidx.compose.ui.geometry.Offset(x - 1.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height))
                }
            }
        }
        // Who's in it: each with their colour and plants.
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            goal.members.forEachIndexed { i, m ->
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Brand.Sage).padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(colors[i % colors.size]).padding(2.dp)) { Face(m.companion, 22) }
                    Spacer(Modifier.width(6.dp))
                    Text("${m.name} · ${m.plants}", style = MaterialTheme.typography.labelMedium, color = Brand.Ink, maxLines = 1)
                }
            }
        }
        Text(
            when {
                friends.isEmpty() -> tr("Invite a friend: your plants this week add up, and you both get coins when you reach it.", "Hívj meg egy barátot: a heti növényeitek összeadódnak, és ha elérjétek a célt, mindketten érmét kaptok.")
                goal.done -> tr("Well done, together! +${app.tend.core.WeeklyGoal.REWARD} coins each.", "Szép munka, együtt! Mindenkinek +${app.tend.core.WeeklyGoal.REWARD} érme.")
                goal.members.size < 2 -> tr("None of your friends has planted this week yet. Call one to plant together!", "A barátaid még nem ültettek a héten. Hívj egyet, és ültessetek együtt!")
                else -> tr("${app.tend.core.WeeklyGoal.PER_PERSON} plants each, for everyone planting this week. ${goal.target - goal.total} to go: +${app.tend.core.WeeklyGoal.REWARD} coins each at the end.", "Fejenként ${app.tend.core.WeeklyGoal.PER_PERSON} növény mindenkinek, aki a héten ültet. Még ${goal.target - goal.total}, és mindenki +${app.tend.core.WeeklyGoal.REWARD} érmét kap.")
            },
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
        )
        if (friends.isEmpty()) SecondaryButton(tr("Invite a friend", "Barát meghívása"), onInvite)
    }
}

/** A friend's week, said plainly: their plants grown this week (Monday to today). */
private fun weekLine(f: Friends.Friend): String {
    val n = if (f.week == app.tend.core.WeeklyGoal.key(java.time.LocalDate.now())) f.weekPlants else 0
    return if (n == 0) tr("Nothing grown this week yet", "A héten még nem nőtt semmi") else tr("$n plant${if (n == 1) "" else "s"} grown this week", "A héten $n növény nőtt ki")
}
