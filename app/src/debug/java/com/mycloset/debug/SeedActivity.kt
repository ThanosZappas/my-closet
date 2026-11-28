package com.mycloset.debug

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.mycloset.container
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitDraft
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.data.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

private val SAMPLE_NAMES = setOf(
    "Weekend denim", "Gallery afternoon", "Autumn layers", "Easy basics",
    "Linen and loafers", "Night in red", "Studio session", "Soft neutrals",
)
private val SAMPLE_TAGS = setOf("Travel", "Office", "Date night")

/**
 * Debug-only: fills the closet with sample outfits (drawn placeholder flat-lays, no
 * downloads) and a few months of wears, to check layouts. Never part of release builds.
 *   adb shell am start -n com.mycloset/.debug.SeedActivity              add samples
 *   adb shell am start -n com.mycloset/.debug.SeedActivity --ez clear true   remove them
 */
class SeedActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = intent.getBooleanExtra("clear", false)
        Thread {
            runBlocking { if (clear) clearSamples() else seed() }
            runOnUiThread {
                Toast.makeText(this, if (clear) "Sample closet removed" else "Sample closet added", Toast.LENGTH_SHORT).show()
                finish()
            }
        }.start()
    }

    /** Removes only the sample outfits and tags, and undoes the screenshot theme/language. */
    private suspend fun clearSamples() {
        val repo = container.outfits
        repo.outfits.first().filter { it.name in SAMPLE_NAMES }.forEach { repo.softDelete(it.id) }
        repo.purgeDeleted()
        val usage = repo.tagUsage.first()
        repo.tags.first().filter { it.name in SAMPLE_TAGS && (usage[it.id] ?: 0) == 0 }.forEach { repo.deleteTag(it.id) }
        container.settings.setTheme(ThemeMode.SYSTEM)
        getSharedPreferences("locale", MODE_PRIVATE).edit().remove("language").commit()
        cacheDir.listFiles { f -> f.name.startsWith("seed_") }?.forEach { it.delete() }
    }

    private suspend fun seed() {
        val repo = container.outfits
        val random = Random(42)
        val travel = repo.createTag("Travel")
        val office = repo.createTag("Office")
        val date = repo.createTag("Date night")

        data class Sample(
            val name: String, val bg: Int, val colors: List<Int>, val temps: Set<TemperatureBand>,
            val seasons: Set<Season>, val occasions: Set<Occasion>, val tags: Set<Long>,
            val rating: Int, val fav: Boolean, val layers: Int, val photos: Int, val notes: String = "",
        )
        val samples = listOf(
            Sample("Weekend denim", 0xFF8B6A4E.toInt(), listOf(0xFF3E5C86.toInt(), 0xFFC9B79C.toInt(), 0xFFF2F0EA.toInt()),
                setOf(TemperatureBand.WARM), setOf(Season.SPRING, Season.AUTUMN), setOf(Occasion.CASUAL), setOf(travel.id), 9, true, 2, 3,
                "White sneakers or the brown boots both work."),
            Sample("Gallery afternoon", 0xFFE8DDD0.toInt(), listOf(0xFF5A5652.toInt(), 0xFF1E1E1E.toInt(), 0xFFB08D57.toInt()),
                setOf(TemperatureBand.COOL, TemperatureBand.WARM), setOf(Season.AUTUMN), setOf(Occasion.SEMI_FORMAL), setOf(office.id), 10, false, 3, 2),
            Sample("Autumn layers", 0xFF6F665E.toInt(), listOf(0xFF7A3B22.toInt(), 0xFF9C9488.toInt(), 0xFF2B2B2B.toInt()),
                setOf(TemperatureBand.COOL), setOf(Season.AUTUMN, Season.SPRING), setOf(Occasion.CASUAL), emptySet(), 10, true, 3, 2,
                "Pairs well with the camel coat."),
            Sample("Easy basics", 0xFFD9D4CC.toInt(), listOf(0xFFFFFFFF.toInt(), 0xFF6B4A33.toInt(), 0xFF39424E.toInt()),
                emptySet(), Season.entries.toSet(), setOf(Occasion.CASUAL), emptySet(), 7, false, 1, 1),
            Sample("Linen and loafers", 0xFFEFE6D8.toInt(), listOf(0xFFF5F1E6.toInt(), 0xFF8FA6B8.toInt(), 0xFF5C3A21.toInt()),
                setOf(TemperatureBand.HOT), setOf(Season.SUMMER), setOf(Occasion.SEMI_FORMAL), setOf(travel.id), 9, false, 1, 2),
            Sample("Night in red", 0xFF2A2626.toInt(), listOf(0xFF8E1B1B.toInt(), 0xFF121212.toInt(), 0xFFD9C7A3.toInt()),
                setOf(TemperatureBand.COLD), setOf(Season.WINTER), setOf(Occasion.FORMAL), setOf(date.id), 10, true, 3, 2),
            Sample("Studio session", 0xFFCFD6DA.toInt(), listOf(0xFF1C1C1C.toInt(), 0xFF4C6E8A.toInt(), 0xFFEDEDED.toInt()),
                setOf(TemperatureBand.WARM, TemperatureBand.HOT), Season.entries.toSet(), setOf(Occasion.EXERCISE), emptySet(), 9, false, 1, 1),
            Sample("Soft neutrals", 0xFFEAE3DA.toInt(), listOf(0xFFCDBBA7.toInt(), 0xFFF4EFE8.toInt(), 0xFF8C7B6B.toInt()),
                setOf(TemperatureBand.COOL), setOf(Season.SPRING), setOf(Occasion.CASUAL), emptySet(), 0, false, 2, 1),
        )

        val today = LocalDate.now()
        samples.forEachIndexed { i, s ->
            val files = (0 until s.photos).map { p -> container.photos.import(Uri.fromFile(draw(s.bg, s.colors, Random(i * 10 + p)))) }
            val id = repo.save(
                OutfitDraft(
                    name = s.name, notes = s.notes, photos = files, temperatures = s.temps, seasons = s.seasons,
                    occasions = s.occasions, tagIds = s.tags, layers = s.layers, rating = s.rating, favorite = s.fav,
                ),
            )
            if (i == samples.lastIndex) return@forEachIndexed // one outfit stays never-worn
            val wears = random.nextInt(2, 14)
            repeat(wears) { repo.logWear(id, today.minusDays(random.nextLong(1, 120))) }
        }
    }

    /** A flat-lay sketch: top, trousers, shoes and an accessory on a backdrop. */
    private fun draw(bg: Int, colors: List<Int>, r: Random): File {
        val w = 900
        val h = 1200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), lighten(bg, 0.08f), darken(bg, 0.12f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 0, 0, 0) }
        fun piece(rect: RectF, radius: Float, color: Int) {
            c.drawRoundRect(RectF(rect.left + 10, rect.top + 14, rect.right + 10, rect.bottom + 14), radius, radius, shadow)
            paint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, lighten(color, 0.10f), darken(color, 0.10f), Shader.TileMode.CLAMP)
            c.drawRoundRect(rect, radius, radius, paint)
            paint.shader = null
        }
        val dx = r.nextInt(-30, 30).toFloat()
        // Top with sleeves
        piece(RectF(250f + dx, 120f, 650f + dx, 560f), 46f, colors[0])
        piece(RectF(150f + dx, 150f, 270f + dx, 470f), 40f, colors[0])
        piece(RectF(630f + dx, 150f, 750f + dx, 470f), 40f, colors[0])
        // Trousers
        piece(RectF(290f - dx, 600f, 440f - dx, 1060f), 30f, colors[1])
        piece(RectF(460f - dx, 600f, 610f - dx, 1060f), 30f, colors[1])
        // Shoes
        piece(RectF(660f, 900f, 840f, 990f), 45f, colors[2])
        piece(RectF(660f, 1010f, 840f, 1100f), 45f, colors[2])
        // Accessory
        paint.color = colors[2]
        c.drawCircle(150f, 760f + r.nextInt(-40, 40), 62f, paint)
        paint.color = darken(colors[2], 0.3f)
        c.drawCircle(150f, 760f, 26f, paint)
        val file = File(cacheDir, "seed_${System.nanoTime()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file
    }

    private fun lighten(color: Int, f: Float) = blend(color, Color.WHITE, f)
    private fun darken(color: Int, f: Float) = blend(color, Color.BLACK, f)
    private fun blend(a: Int, b: Int, f: Float) = Color.rgb(
        (Color.red(a) * (1 - f) + Color.red(b) * f).toInt(),
        (Color.green(a) * (1 - f) + Color.green(b) * f).toInt(),
        (Color.blue(a) * (1 - f) + Color.blue(b) * f).toInt(),
    )
}
