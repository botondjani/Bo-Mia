package app.tend.core

import java.time.LocalDate
import java.time.temporal.IsoFields

/**
 * Days in a row something grew. Kind on purpose: today counts once something grew today, and until
 * then the run up to yesterday still stands (a day isn't missed before it's over). Nothing is lost
 * when it breaks; the best run is kept.
 */
object Streak {
    private fun days(plants: List<Plant>): Set<LocalDate> = plants.filter { it.grown && !it.species.together }.map { it.date() }.toSet()

    fun current(plants: List<Plant>, today: LocalDate): Int {
        val grew = days(plants)
        var d = if (today in grew) today else today.minusDays(1)
        var n = 0
        while (d in grew) { n++; d = d.minusDays(1) }
        return n
    }

    fun best(plants: List<Plant>): Int {
        var best = 0; var run = 0; var last: LocalDate? = null
        for (d in days(plants).sorted()) {
            run = if (last != null && d == last.plusDays(1)) run + 1 else 1
            best = maxOf(best, run); last = d
        }
        return best
    }
}

/**
 * The week's goal shared with friends: everyone who planted this week adds their plants up, towards
 * [PER_PERSON] each (and never fewer than two people's worth). Friends see only the number (and the week it's for), never apps or minutes.
 */
object WeeklyGoal {
    const val PER_PERSON = 5
    /** Coins each of you gets once the goal is reached (once a week). */
    const val REWARD = 30

    /** "2026-W49": the ISO week, as the server keeps it. */
    fun key(date: LocalDate): String = "%d-W%02d".format(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

    /** Your plants grown this week (a twinflower isn't one more: it grows beside one). */
    fun mine(plants: List<Plant>, today: LocalDate): Int {
        val week = Period.WEEK.range(today)
        return plants.count { it.grown && !it.species.together && it.date() in week }
    }

    data class Member(val name: String, val companion: String, val plants: Int, val me: Boolean = false)

    data class Progress(val members: List<Member>, val target: Int) {
        val total: Int get() = members.sumOf { it.plants }
        val done: Boolean get() = total >= target
    }

    /** You and the friends who planted this week (their [weeks] must be this week's [key]). */
    fun of(me: Member, friends: List<Triple<Member, String, Int>>, today: LocalDate): Progress {
        val k = key(today)
        val active = friends.filter { (_, week, n) -> week == k && n > 0 }.map { (m, _, n) -> m.copy(plants = n) }.sortedByDescending { it.plants }
        val members = listOf(me) + active
        // It's shared: at least two people's worth, so it can't be done alone.
        return Progress(members, PER_PERSON * maxOf(2, members.size))
    }

    /** Days left of the week, today counted (Sunday: 1). */
    fun daysLeft(today: LocalDate): Int = 8 - today.dayOfWeek.value
}

/** What the collection says of one kind of plant: how often it grew, the finest, and when first. */
data class Collected(val species: Species, val grown: Int, val minutes: Int, val finest: Bloom?, val first: LocalDate?) {
    val found: Boolean get() = grown > 0

    companion object {
        fun of(plants: List<Plant>): Map<Species, Collected> {
            val by = plants.filter { it.grown }.groupBy { it.species }
            return Species.entries.associateWith { sp ->
                val mine = by[sp].orEmpty()
                Collected(sp, mine.size, mine.sumOf { it.minutes }, mine.maxOfOrNull { it.minutes }?.let { Bloom.of(sp, it) }, mine.minByOrNull { it.start }?.date())
            }
        }
    }
}

/** A line about each kind, for the collection. */
val Species.line: String get() = when (this) {
    Species.DAISY -> tr("Small but brave: it grows anywhere, even between the stones.", "Kicsi, de bátor: bárhol kinő, még a kövek között is.")
    Species.LAVENDER -> tr("Smells of summer evenings. The bees love it.", "Nyári esték illata. A méhek imádják.")
    Species.POPPY -> tr("Red as a field in June, and just as cheerful.", "Piros, mint egy júniusi mező, és ugyanolyan vidám.")
    Species.CACTUS -> tr("Patient: it waits a long time for a little water.", "Türelmes: sokáig vár egy kis vízre.")
    Species.STRAWBERRY -> tr("Sweet things take time. This one is worth it.", "Az édes dolgokhoz idő kell. Ez megéri.")
    Species.TULIP -> tr("The first colour of spring.", "A tavasz első színe.")
    Species.SUNFLOWER -> tr("Always turns to the light.", "Mindig a fény felé fordul.")
    Species.ASTER -> tr("It blooms when everything else gets ready to rest.", "Akkor nyílik, amikor minden más pihenni készül.")
    Species.SNOWDROP -> tr("The first to come up through the snow.", "Elsőként bújik ki a hó alól.")
    Species.PUMPKIN -> tr("Grows big and round, then glows on pumpkin night.", "Nagyra és kerekre nő, aztán világít a töklámpás-estén.")
    Species.HELLEBORE -> tr("Blooms in the middle of winter, right at Advent.", "Tél közepén nyílik, épp adventkor.")
    Species.ST_JOHNS_WORT -> tr("Picked on the longest days of the year.", "Az év leghosszabb napjain szedik.")
    Species.CORNFLOWER -> tr("As blue as the sky over a wheat field.", "Olyan kék, mint az ég a búzamező fölött.")
    Species.BLUEBELL -> tr("It rings quietly when nobody is listening.", "Csendben csilingel, amikor senki sem figyel.")
    Species.ROSE -> tr("It needs a little care, and gives back a lot.", "Kell neki egy kis törődés, de sokat ad vissza.")
    Species.PEONY -> tr("Big, soft and generous: the queen of the garden.", "Nagy, puha és bőkezű: a kert királynője.")
    Species.FORGET_ME_NOT -> tr("Tiny and sky-blue: it asks you to remember the good moments.", "Apró és égkék: arra kér, emlékezz a jó pillanatokra.")
    Species.DANDELION -> tr("Gold in the morning, a wish on the wind by evening.", "Reggel arany, estére kívánság a szélben.")
    Species.FERN -> tr("Older than the flowers: it unrolls slowly, one curl at a time.", "Régebbi a virágoknál: lassan bomlik ki, tekercsről tekercsre.")
    Species.HYDRANGEA -> tr("Hundreds of little flowers make one big cloud.", "Száz apró virágból lesz egy nagy felhő.")
    Species.LILY_OF_THE_VALLEY -> tr("Tiny bells in the shade of May.", "Apró harangok a májusi árnyékban.")
    Species.FIR -> tr("Stays green all winter long.", "Egész télen zöld marad.")
    Species.MUSHROOM -> tr("Pops up overnight, as if by magic.", "Egyik napról a másikra bukkan fel, mint egy varázslat.")
    Species.POINSETTIA -> tr("Its red stars light up December.", "Piros csillagai bevilágítják a decembert.")
    Species.TWINFLOWER -> tr("It only grows when two friends plant at the same time.", "Csak akkor nő, ha két barát egyszerre ültet.")
    Species.MARIGOLD -> tr("Orange as a late afternoon, and it closes when the sun goes.", "Narancs, mint a késő délután, és becsukódik, ha lemegy a nap.")
    Species.IRIS -> tr("Three petals up, three hanging down, and a golden beard.", "Három szirom fel, három lefelé, és egy arany szakáll.")
    Species.HEATHER -> tr("Thousands of tiny bells on the autumn hills.", "Ezernyi apró harang az őszi dombokon.")
    Species.BLEEDING_HEART -> tr("A row of little hearts on an arching stem: only ever a gift, for a friend brought along.", "Apró szívek sora egy hajló száron: csak ajándékba jár, egy elhozott barátért.")
}
