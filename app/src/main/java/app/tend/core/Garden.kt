package app.tend.core

import java.time.LocalDate
import java.time.MonthDay

/** The garden's seasons (as the months go, north of the equator): the look changes, and each has a seed of its own. */
enum class Season(val title: String) {
    SPRING(tr("Spring", "Tavasz")), SUMMER(tr("Summer", "Nyár")), AUTUMN(tr("Autumn", "Ősz")), WINTER(tr("Winter", "Tél"));

    companion object {
        fun of(date: LocalDate): Season = when (date.monthValue) { 3, 4, 5 -> SPRING; 6, 7, 8 -> SUMMER; 9, 10, 11 -> AUTUMN; else -> WINTER }
    }
}

/** A few times in the year the garden celebrates, each with a seed sold only then (and kept once bought). */
enum class SpecialTime(val title: String, private val from: MonthDay, private val to: MonthDay, val line: String) {
    HALLOWEEN(tr("Pumpkin night", "Töklámpás-este"), MonthDay.of(10, 25), MonthDay.of(11, 1), tr("Carved pumpkins glow in the garden.", "Faragott tökök világítanak a kertben.")),
    ADVENT(tr("Advent", "Advent"), MonthDay.of(12, 1), MonthDay.of(12, 26), tr("The Christmas rose blooms, and Bo wears his Santa hat until Christmas.", "Nyílik a karácsonyi rózsa, Bo pedig karácsonyig mikulássapkát hord.")),
    MIDSUMMER(tr("Midsummer", "Szent Iván-éj"), MonthDay.of(6, 19), MonthDay.of(6, 24), tr("The longest days: fireflies at dusk.", "A leghosszabb napok: szentjánosbogarak alkonyatkor.")),
    ;

    fun on(date: LocalDate): Boolean = MonthDay.from(date).let { !it.isBefore(from) && !it.isAfter(to) }

    /** Days left, today counted (1 on the last day). */
    fun daysLeft(date: LocalDate): Int = (to.atYear(date.year).toEpochDay() - date.toEpochDay() + 1).toInt()

    companion object {
        fun on(date: LocalDate): SpecialTime? = entries.firstOrNull { it.on(date) }
    }
}

/**
 * What can grow: three are everyone's from the start (price 0); the rest are bought with coins. A season's
 * seed is sold only in its season, a special time's only then; once bought, it can be planted any time.
 */
enum class Species(
    val title: String, val price: Int, val season: Season? = null, val special: SpecialTime? = null, val together: Boolean = false,
    /** Never sold: a gift for bringing a friend to tend (both of you get one to plant, splendid however long it grows). */
    val gift: Boolean = false,
) {
    // Three to start with; then prices for a buy every few days of use (a 45-minute plant pays 30).
    DAISY(tr("Daisy", "Százszorszép"), 0),
    LAVENDER(tr("Lavender", "Levendula"), 0),
    POPPY(tr("Poppy", "Pipacs"), 0),
    CACTUS(tr("Cactus", "Kaktusz"), 180),
    STRAWBERRY(tr("Strawberry", "Eper"), 260),
    TULIP(tr("Tulip", "Tulipán"), 220, season = Season.SPRING),
    SUNFLOWER(tr("Sunflower", "Napraforgó"), 220, season = Season.SUMMER),
    ASTER(tr("Aster", "Őszirózsa"), 220, season = Season.AUTUMN),
    SNOWDROP(tr("Snowdrop", "Hóvirág"), 220, season = Season.WINTER),
    PUMPKIN(tr("Pumpkin", "Tök"), 380, special = SpecialTime.HALLOWEEN),
    HELLEBORE(tr("Christmas rose", "Karácsonyi rózsa"), 380, special = SpecialTime.ADVENT),
    ST_JOHNS_WORT(tr("St John's wort", "Orbáncfű"), 380, special = SpecialTime.MIDSUMMER),
    // Sold all year: something to save up for once the first ones are bought.
    CORNFLOWER(tr("Cornflower", "Búzavirág"), 200),
    BLUEBELL(tr("Bellflower", "Harangvirág"), 240),
    ROSE(tr("Rose", "Rózsa"), 320),
    PEONY(tr("Peony", "Bazsarózsa"), 420),
    FORGET_ME_NOT(tr("Forget-me-not", "Nefelejcs"), 160),
    DANDELION(tr("Dandelion", "Pitypang"), 140),
    FERN(tr("Fern", "Páfrány"), 220),
    HYDRANGEA(tr("Hydrangea", "Hortenzia"), 360),
    // More of the year's own: a season's, or a special time's.
    LILY_OF_THE_VALLEY(tr("Lily of the valley", "Gyöngyvirág"), 260, season = Season.SPRING),
    FIR(tr("Little fir", "Kis fenyő"), 260, season = Season.WINTER),
    MUSHROOM(tr("Fairy mushroom", "Mesegomba"), 380, special = SpecialTime.HALLOWEEN),
    POINSETTIA(tr("Poinsettia", "Mikulásvirág"), 380, special = SpecialTime.ADVENT),
    // Never sold: it grows beside your plant when a friend planted at the same time.
    TWINFLOWER(tr("Twinflower", "Ikervirág"), 0, together = true),
    // Added later (at the end, so every plant already grown keeps its look).
    MARIGOLD(tr("Marigold", "Körömvirág"), 180),
    IRIS(tr("Iris", "Írisz"), 300),
    HEATHER(tr("Heather", "Hanga"), 240, season = Season.AUTUMN),
    BLEEDING_HEART(tr("Bleeding heart", "Szívvirág"), 0, gift = true),
    ;

    /** Can be bought on [date]: always, in its season, or during its special time. */
    fun forSale(date: LocalDate): Boolean = !together && !gift && soldOn(date, season, special)

    /** "the tulip", "az eper": the name with its article, in lower case. */
    val the: String
        get() = title.lowercase().let { t -> tr("the $t", (if (t.first() in "aáeéiíoóöőuúüű") "az " else "a ") + t) }

    /** When it's sold, in a few words ("In spring", "Only at Advent"); null when always. */
    val whenSold: String? get() = soldWhen(season, special)
}

/** One planted session: when it started, how long it ran, what grew, and whether it made it (or wilted). */
data class Plant(val start: Long, val minutes: Int, val species: Species, val grown: Boolean) {
    /** How fine it grew, by the minutes: 1 (a small one) to 5 (a splendid one, at two hours). */
    val size: Int get() = Bloom.of(species, minutes).size

    fun date(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): LocalDate = java.time.Instant.ofEpochMilli(start).atZone(zone).toLocalDate()

    fun line(): String = "$start,$minutes,${species.name},$grown"

    companion object {
        fun parse(line: String): Plant? = line.split(',').takeIf { it.size == 4 }?.let { p ->
            runCatching { Plant(p[0].toLong(), p[1].toInt(), Species.valueOf(p[2]), p[3].toBoolean()) }.getOrNull()
        }
    }
}

/**
 * How fine a plant grows, by how long the phone was down: the longer, the more it flowers. Each step
 * starts at [from] minutes.
 */
enum class Bloom(val from: Int, val title: String, val coins: Int) {
    // The coins grow faster than the minutes: two hours at once is worth more than four half hours.
    SMALL(0, tr("Small", "Kicsi"), 5),
    BUDDING(25, tr("Budding", "Bimbós"), 15),
    BUNCH(45, tr("A bunch", "Csokor"), 30),
    BUSH(75, tr("A bush", "Bokor"), 55),
    SPLENDID(120, tr("Splendid", "Pompás"), 90),
    ;

    val size: Int get() = ordinal + 1

    /** The next step up, if any. */
    val next: Bloom? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun of(minutes: Int): Bloom = entries.last { minutes >= it.from }
        /** As [species] grows in [minutes]: a gift always grows splendid. */
        fun of(species: Species, minutes: Int): Bloom = if (species.gift) entries.last() else of(minutes)
    }
}

object Garden {
    /** Coins a grown plant gives, by how fine it grew ([Bloom.coins]). A wilted one gives none. */
    fun coinsFor(p: Plant): Int = if (p.grown) Bloom.of(p.minutes).coins else 0

    /** The coins of a few plants. */
    fun coinsFor(plants: List<Plant>): Int = plants.sumOf { coinsFor(it) }

    /** What planting together adds: a quarter of the plant's coins (at least 5). */
    fun togetherBonus(p: Plant): Int = maxOf(5, Bloom.of(p.minutes).coins / 4)

    /** What a stretch of days grew: plants, minutes grown, and how many wilted. */
    data class Summary(val grown: Int, val wilted: Int, val minutes: Int)

    fun summary(plants: List<Plant>): Summary =
        // A twinflower grows beside a plant, in the same minutes: counted as a plant, not as more time.
        Summary(plants.count { it.grown }, plants.count { !it.grown }, plants.filter { it.grown && !it.species.together }.sumOf { it.minutes })

    /** The plants of [from] to [to] (inclusive). */
    fun between(plants: List<Plant>, from: LocalDate, to: LocalDate) = plants.filter { it.date() in from..to }
}

/**
 * What friends see of a garden, in a short text: the latest plants (species, minutes, grown or not),
 * the decorations and what the companion wears ("TULIP:45:1,DAISY:25:0;FENCE,BENCH;SANTA_HAT").
 */
object GardenShare {
    data class Shared(val plants: List<Plant>, val decor: Set<Decor>, val worn: Set<Outfit>)

    /** The last [SHOWN] plants are enough to see how the garden is doing. */
    const val SHOWN = 30

    fun encode(plants: List<Plant>, decor: Set<Decor>, worn: Set<Outfit>): String =
        plants.takeLast(SHOWN).joinToString(",") { "${it.species.name}:${it.minutes}:${if (it.grown) 1 else 0}" } + ";" +
            decor.joinToString(",") { it.name } + ";" + worn.joinToString(",") { it.name }

    fun decode(text: String): Shared {
        val parts = text.split(';')
        val plants = parts.getOrNull(0).orEmpty().split(',').mapNotNull { e ->
            e.split(':').takeIf { it.size == 3 }?.let { (s, m, g) ->
                runCatching { Plant(0, m.toInt(), Species.valueOf(s), g == "1") }.getOrNull()
            }
        }
        fun <E> names(i: Int, of: (String) -> E?) = parts.getOrNull(i).orEmpty().split(',').mapNotNull { n -> runCatching { of(n) }.getOrNull() }.toSet()
        return Shared(plants, names(1) { Decor.valueOf(it) }, names(2) { Outfit.valueOf(it) })
    }
}
