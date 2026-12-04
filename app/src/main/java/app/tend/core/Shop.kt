package app.tend.core

import java.time.LocalDate

/** When something is sold: always, in its season, or during its special time. */
internal fun soldOn(date: LocalDate, season: Season?, special: SpecialTime?): Boolean = when {
    special != null -> special.on(date)
    season != null -> season == Season.of(date)
    else -> true
}

/** When it's sold, in a few words ("In winter", "Only at Advent"); null when always. */
internal fun soldWhen(season: Season?, special: SpecialTime?): String? =
    special?.title
        ?: season?.let { when (it) { Season.SPRING -> tr("In spring", "Tavasszal"); Season.SUMMER -> tr("In summer", "Nyáron"); Season.AUTUMN -> tr("In autumn", "Ősszel"); Season.WINTER -> tr("In winter", "Télen") } }

/** Things for the garden, standing along its front edge once bought. */
enum class Decor(val title: String, val price: Int, val season: Season? = null, val special: SpecialTime? = null) {
    WATERING_CAN(tr("Watering can", "Locsolókanna"), 120),
    FENCE(tr("Picket fence", "Léckerítés"), 150),
    LANTERN(tr("Lantern", "Lámpás"), 220),
    BENCH(tr("Garden bench", "Kerti pad"), 300),
    BIRDHOUSE(tr("Birdhouse", "Madárodú"), 350),
    BIRDBATH(tr("Bird bath", "Madáritató"), 420),
    GNOME(tr("Garden gnome", "Kerti törpe"), 520),
    SCARECROW(tr("Scarecrow", "Madárijesztő"), 650),
    SNOWMAN(tr("Snowman", "Hóember"), 280, season = Season.WINTER),
    JACK_O_LANTERN(tr("Jack-o'-lantern", "Töklámpás"), 380, special = SpecialTime.HALLOWEEN),
    ADVENT_TREE(tr("Little fir with lights", "Kis fenyő fényekkel"), 450, special = SpecialTime.ADVENT),
    FIREFLY_JAR(tr("Jar of fireflies", "Szentjánosbogaras üveg"), 400, special = SpecialTime.MIDSUMMER),
    ;

    fun forSale(date: LocalDate) = soldOn(date, season, special)
    val whenSold: String? get() = soldWhen(season, special)
}

/**
 * What Bo wears through the year, by himself: the special time's thing when there is one, else the
 * season's. Not sold: Bo dresses for the time of year, the shop is for the garden.
 */
enum class Outfit(val accessory: Accessory, val title: String, val season: Season? = null, val special: SpecialTime? = null) {
    FLOWER_CROWN(Accessory.FLOWER_CROWN, tr("Flower crown", "Virágkoszorú"), season = Season.SPRING),
    SUNGLASSES(Accessory.SUNGLASSES, tr("Sunglasses", "Napszemüveg"), season = Season.SUMMER),
    SCARF(Accessory.SCARF, tr("Knitted scarf", "Kötött sál"), season = Season.AUTUMN),
    BOBBLE_HAT(Accessory.BOBBLE_HAT, tr("Bobble hat", "Bojtos sapka"), season = Season.WINTER),
    WITCH_HAT(Accessory.WITCH_HAT, tr("Witch's hat", "Boszorkánykalap"), special = SpecialTime.HALLOWEEN),
    SANTA_HAT(Accessory.SANTA_HAT, tr("Santa hat", "Mikulássapka"), special = SpecialTime.ADVENT),
    GARLAND(Accessory.GARLAND, tr("Flower garland", "Virágfüzér"), special = SpecialTime.MIDSUMMER),
    ;

    companion object {
        /** What Bo wears on [date]. */
        fun of(date: LocalDate): Outfit = entries.firstOrNull { it.special?.on(date) == true } ?: entries.first { it.special == null && it.season == Season.of(date) }
    }
}
