package app.tend.core

/** Little things the companion can wear (drawn by the character's painter and the Rive rig). */
enum class Accessory {
    LEAF, BOWTIE, HEADBAND, GLASSES, HAT, FLOWER, NIGHTCAP,
    FLOWER_CROWN, SUNGLASSES, SCARF, BOBBLE_HAT,
    BERET, PARTY_HAT, BANDANA, HEADPHONES, CROWN, HAIR_BOW, CHEF_HAT, CAPTAIN_HAT, COWBOY_HAT, WIZARD_HAT, MUSTACHE, MONOCLE, STAR_GLASSES,
    WITCH_HAT, SANTA_HAT, GARLAND,
}

/** Where on the companion a thing goes: one thing per place. */
enum class Slot { HEAD, EYES, NECK, DECOR }

val Accessory.slot: Slot get() = when (this) {
    Accessory.GLASSES, Accessory.SUNGLASSES, Accessory.MONOCLE, Accessory.STAR_GLASSES -> Slot.EYES
    Accessory.BOWTIE, Accessory.SCARF, Accessory.BANDANA, Accessory.GARLAND -> Slot.NECK
    Accessory.LEAF, Accessory.FLOWER, Accessory.HAIR_BOW, Accessory.MUSTACHE -> Slot.DECOR
    else -> Slot.HEAD
}

object Accessories {
    /** What actually shows of [all]: one thing per place. */
    fun shown(all: Set<Accessory>): Set<Accessory> = all.groupBy { it.slot }.values.map { it.first() }.toSet()
}
