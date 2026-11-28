package com.mycloset.domain

import com.mycloset.data.SortOrder
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.data.model.Wear
import com.mycloset.data.model.maskToSet
import com.mycloset.data.model.toMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ClosetLogicTest {

    private val today = LocalDate.of(2026, 11, 28)

    private fun outfit(
        id: Long,
        name: String = "Outfit $id",
        temps: Set<TemperatureBand> = emptySet(),
        seasons: Set<Season> = emptySet(),
        occasions: Set<Occasion> = emptySet(),
        tags: Set<Long> = emptySet(),
        rating: Int = 0,
        favorite: Boolean = false,
        worn: Int = 0,
        lastWorn: LocalDate? = null,
        notes: String = "",
    ) = OutfitSummary(id, name, notes, null, temps, seasons, occasions, tags, 2, rating, favorite, worn, lastWorn, id)

    @Test
    fun masksRoundTrip() {
        val set = setOf(Season.WINTER, Season.AUTUMN)
        assertEquals(set, maskToSet<Season>(set.toMask()))
        assertEquals(0, emptySet<Occasion>().toMask())
    }

    @Test
    fun halfStarLabels() {
        assertEquals("4", com.mycloset.ui.common.formatStars(8))
        java.util.Locale.setDefault(java.util.Locale.US)
        assertEquals("4.5", com.mycloset.ui.common.formatStars(9))
        assertEquals("0.5", com.mycloset.ui.common.formatStars(1))
    }

    @Test
    fun temperatureBandBoundaries() {
        assertEquals(TemperatureBand.COLD, TemperatureBand.forCelsius(4.9))
        assertEquals(TemperatureBand.COOL, TemperatureBand.forCelsius(5.0))
        assertEquals(TemperatureBand.WARM, TemperatureBand.forCelsius(15.0))
        assertEquals(TemperatureBand.HOT, TemperatureBand.forCelsius(25.0))
    }

    @Test
    fun seasonsFlipInTheSouth() {
        assertEquals(Season.AUTUMN, Season.of(today))
        assertEquals(Season.SPRING, Season.of(today, southernHemisphere = true))
        assertEquals(Season.WINTER, Season.of(LocalDate.of(2026, 1, 10)))
    }

    @Test
    fun filterMatchesAnyWithinACategoryAndAllAcross() {
        val a = outfit(1, seasons = setOf(Season.WINTER), occasions = setOf(Occasion.FORMAL))
        val b = outfit(2, seasons = setOf(Season.SUMMER), occasions = setOf(Occasion.FORMAL))
        val c = outfit(3, seasons = setOf(Season.WINTER), occasions = setOf(Occasion.CASUAL))
        val f = ClosetFilter(seasons = setOf(Season.WINTER, Season.SUMMER), occasions = setOf(Occasion.FORMAL))
        assertEquals(listOf(1L, 2L), listOf(a, b, c).filter { f.matches(it, emptyMap()) }.map { it.id })
    }

    @Test
    fun searchIgnoresCaseAccentsAndLooksAtTagsAndNotes() {
        val o = outfit(1, name = "Καλοκαιρινό λινό", tags = setOf(9), notes = "Camel coat")
        assertTrue(ClosetFilter(query = "καλοκαιρινο").matches(o, emptyMap()))
        assertTrue(ClosetFilter(query = "TRAVEL").matches(o, mapOf(9L to "Travel")))
        assertTrue(ClosetFilter(query = "camel").matches(o, emptyMap()))
        assertFalse(ClosetFilter(query = "wedding").matches(o, mapOf(9L to "Travel")))
    }

    @Test
    fun longestUnwornPutsNeverWornFirst() {
        val list = listOf(
            outfit(1, lastWorn = today.minusDays(1)),
            outfit(2, lastWorn = null),
            outfit(3, lastWorn = today.minusDays(30)),
        )
        assertEquals(listOf(2L, 3L, 1L), list.sortedBy(SortOrder.LAST_WORN).map { it.id })
    }

    @Test
    fun pickPrefersOutfitsTaggedForTheConditions() {
        val coldCoat = outfit(1, temps = setOf(TemperatureBand.COLD), rating = 10)
        val summer = outfit(2, temps = setOf(TemperatureBand.HOT), seasons = setOf(Season.SUMMER), rating = 10)
        val cool = outfit(3, temps = setOf(TemperatureBand.COOL), seasons = setOf(Season.AUTUMN), rating = 8)
        val ranked = OutfitPicker.rank(listOf(coldCoat, summer, cool), TemperatureBand.COOL, Season.AUTUMN, today)
        assertEquals(3L, ranked.first().id)
        assertFalse(ranked.any { it.id == 2L })
    }

    @Test
    fun pickAvoidsWhatWasJustWorn() {
        val wornToday = outfit(1, temps = setOf(TemperatureBand.COOL), rating = 10, lastWorn = today)
        val rested = outfit(2, temps = setOf(TemperatureBand.COOL), rating = 6, lastWorn = today.minusDays(20))
        val ranked = OutfitPicker.rank(listOf(wornToday, rested), TemperatureBand.COOL, Season.AUTUMN, today)
        assertNotEquals(1L, ranked.first().id)
    }

    @Test
    fun statsCountOnlyThePeriod() {
        val a = outfit(1, occasions = setOf(Occasion.CASUAL), rating = 9, worn = 3)
        val b = outfit(2, occasions = setOf(Occasion.FORMAL), rating = 4, worn = 0)
        val wears = listOf(
            Wear(1, 1, today),
            Wear(2, 1, today.minusDays(29)),
            Wear(3, 1, today.minusDays(30)),
        )
        val s = computeStats(listOf(a, b), wears, StatsPeriod.DAYS_30, today)
        assertEquals(2, s.wearCount)
        assertEquals(3.25, s.averageRating!!, 0.001) // 4.5 and 2 stars
        assertEquals(listOf(1L to 2), s.mostWorn.map { it.first.id to it.second })
        assertEquals(2, s.byOccasion[Occasion.CASUAL])
        assertEquals(listOf(2L), s.neverWorn.map { it.id })
    }
}
