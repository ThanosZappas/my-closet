package com.mycloset.data.model

import java.time.LocalDate

/** A preset tag stored as one bit of an Int column, so an outfit can carry several. */
interface BitFlag {
    val bit: Int
}

/** Temperature ranges from the spec, in °C. [minC] inclusive, [maxC] exclusive. */
enum class TemperatureBand(override val bit: Int, val minC: Int?, val maxC: Int?) : BitFlag {
    COLD(1, null, 5),
    COOL(2, 5, 15),
    WARM(4, 15, 25),
    HOT(8, 25, null);

    companion object {
        fun forCelsius(celsius: Double): TemperatureBand = when {
            celsius < 5 -> COLD
            celsius < 15 -> COOL
            celsius < 25 -> WARM
            else -> HOT
        }
    }
}

enum class Season(override val bit: Int) : BitFlag {
    WINTER(1), SPRING(2), SUMMER(4), AUTUMN(8);

    companion object {
        /** Meteorological seasons; flipped for the southern hemisphere. */
        fun of(date: LocalDate, southernHemisphere: Boolean = false): Season {
            val north = when (date.monthValue) {
                12, 1, 2 -> WINTER
                3, 4, 5 -> SPRING
                6, 7, 8 -> SUMMER
                else -> AUTUMN
            }
            if (!southernHemisphere) return north
            return when (north) {
                WINTER -> SUMMER
                SUMMER -> WINTER
                SPRING -> AUTUMN
                AUTUMN -> SPRING
            }
        }
    }
}

enum class Occasion(override val bit: Int) : BitFlag {
    CASUAL(1), EXERCISE(2), SEMI_FORMAL(4), FORMAL(8)
}

fun <E> Set<E>.toMask(): Int where E : Enum<E>, E : BitFlag = fold(0) { acc, e -> acc or e.bit }

inline fun <reified E> maskToSet(mask: Int): Set<E> where E : Enum<E>, E : BitFlag =
    enumValues<E>().filterTo(linkedSetOf()) { mask and it.bit != 0 }

data class Tag(val id: Long, val name: String)

data class Wear(val id: Long, val outfitId: Long, val day: LocalDate)

/** What the closet grid, Today and Insights need about an outfit. */
data class OutfitSummary(
    val id: Long,
    val name: String,
    val notes: String,
    val coverFile: String?,
    val temperatures: Set<TemperatureBand>,
    val seasons: Set<Season>,
    val occasions: Set<Occasion>,
    val tagIds: Set<Long>,
    val layers: Int,
    val rating: Int,
    val favorite: Boolean,
    val wornCount: Int,
    val lastWorn: LocalDate?,
    val createdAt: Long,
)

data class OutfitDetail(
    val summary: OutfitSummary,
    val photos: List<String>,
    val tags: List<Tag>,
    val wears: List<Wear>,
)

/** The editable state of an outfit, new (id = 0) or existing. */
data class OutfitDraft(
    val id: Long = 0,
    val name: String = "",
    val notes: String = "",
    val photos: List<String> = emptyList(),
    val temperatures: Set<TemperatureBand> = emptySet(),
    val seasons: Set<Season> = emptySet(),
    val occasions: Set<Occasion> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
    val layers: Int = 2,
    /** Half stars, 0–10. */
    val rating: Int = 0,
    val favorite: Boolean = false,
    val createdAt: Long = 0,
)

data class Place(val id: Long, val name: String, val detail: String?, val latitude: Double, val longitude: Double)
