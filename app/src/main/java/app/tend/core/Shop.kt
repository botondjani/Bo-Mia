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
    FENCE(tr("Picket fence", "Léckerítés"), 60),
    WATERING_CAN(tr("Watering can", "Locsolókanna"), 80),
    BENCH(tr("Garden bench", "Kerti pad"), 140),
    LANTERN(tr("Lantern", "Lámpás"), 120),
    BIRDHOUSE(tr("Birdhouse", "Madárodú"), 160),
    BIRDBATH(tr("Bird bath", "Madáritató"), 180),
    GNOME(tr("Garden gnome", "Kerti törpe"), 220),
    SCARECROW(tr("Scarecrow", "Madárijesztő"), 260),
    SNOWMAN(tr("Snowman", "Hóember"), 150, season = Season.WINTER),
    JACK_O_LANTERN(tr("Jack-o'-lantern", "Töklámpás"), 200, special = SpecialTime.HALLOWEEN),
    ADVENT_TREE(tr("Little fir with lights", "Kis fenyő fényekkel"), 250, special = SpecialTime.ADVENT),
    FIREFLY_JAR(tr("Jar of fireflies", "Szentjánosbogaras üveg"), 220, special = SpecialTime.MIDSUMMER),
    ;

    fun forSale(date: LocalDate) = soldOn(date, season, special)
    val whenSold: String? get() = soldWhen(season, special)
}

/** What the companion can wear: bought once, put on and taken off at will (one thing per place). */
enum class Outfit(val accessory: Accessory, val title: String, val price: Int, val season: Season? = null, val special: SpecialTime? = null) {
    STRAW_HAT(Accessory.HAT, tr("Straw hat", "Szalmakalap"), 90),
    BOW_TIE(Accessory.BOWTIE, tr("Bow tie", "Csokornyakkendő"), 90),
    GLASSES(Accessory.GLASSES, tr("Reading glasses", "Olvasószemüveg"), 100),
    BERET(Accessory.BERET, tr("Beret", "Svájcisapka"), 120),
    HEADPHONES(Accessory.HEADPHONES, tr("Headphones", "Fejhallgató"), 140),
    BANDANA(Accessory.BANDANA, tr("Bandana", "Kendő"), 120),
    CROWN(Accessory.CROWN, tr("Little crown", "Kis korona"), 300),
    FLOWER_CROWN(Accessory.FLOWER_CROWN, tr("Flower crown", "Virágkoszorú"), 150, season = Season.SPRING),
    SUNGLASSES(Accessory.SUNGLASSES, tr("Sunglasses", "Napszemüveg"), 150, season = Season.SUMMER),
    SCARF(Accessory.SCARF, tr("Knitted scarf", "Kötött sál"), 150, season = Season.AUTUMN),
    BOBBLE_HAT(Accessory.BOBBLE_HAT, tr("Bobble hat", "Bojtos sapka"), 150, season = Season.WINTER),
    WITCH_HAT(Accessory.WITCH_HAT, tr("Witch's hat", "Boszorkánykalap"), 200, special = SpecialTime.HALLOWEEN),
    SANTA_HAT(Accessory.SANTA_HAT, tr("Santa hat", "Mikulássapka"), 200, special = SpecialTime.ADVENT),
    GARLAND(Accessory.GARLAND, tr("Flower garland", "Virágfüzér"), 200, special = SpecialTime.MIDSUMMER),
    ;

    fun forSale(date: LocalDate) = soldOn(date, season, special)
    val whenSold: String? get() = soldWhen(season, special)
}
