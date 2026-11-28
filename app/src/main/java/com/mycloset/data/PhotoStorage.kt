package com.mycloset.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Outfit photos are copied into the app's private storage, so removing a picture from the
 * gallery never breaks an outfit. Files are immutable: an edit (crop, rotate) writes a new
 * file, which also keeps image caches honest.
 */
class PhotoStorage(private val context: Context) {

    val dir: File = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    /** A fresh URI the camera app can write a full-size picture to. */
    fun newCameraUri(): Uri {
        val folder = File(context.cacheDir, "camera").apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        val target = File(folder, "shot_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }

    /** Decodes [uri] upright, scales it to at most [MAX_EDGE] px and stores a JPEG copy. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not an image: $uri" }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(max(bounds.outWidth, bounds.outHeight), MAX_EDGE)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Couldn't decode $uri")
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val upright = applyExif(decoded, orientation)
        write(scaleDown(upright, MAX_EDGE))
    }

    /**
     * Rotates the photo by [quarterTurns] × 90° clockwise, then keeps [crop] (fractions of the
     * rotated image, 0–1). Returns the new file's name; the original is left untouched.
     */
    suspend fun crop(name: String, quarterTurns: Int, crop: RectF): String = withContext(Dispatchers.IO) {
        val source = BitmapFactory.decodeFile(file(name).path) ?: error("Missing photo $name")
        val rotated = rotate(source, quarterTurns)
        val left = (crop.left * rotated.width).roundToInt().coerceIn(0, rotated.width - 1)
        val top = (crop.top * rotated.height).roundToInt().coerceIn(0, rotated.height - 1)
        val width = (crop.width() * rotated.width).roundToInt().coerceIn(1, rotated.width - left)
        val height = (crop.height() * rotated.height).roundToInt().coerceIn(1, rotated.height - top)
        val cropped = Bitmap.createBitmap(rotated, left, top, width, height)
        write(scaleDown(cropped, MAX_EDGE))
    }

    /** A smaller decode for on-screen editing. */
    suspend fun loadPreview(name: String, maxEdge: Int = 1600): Bitmap = withContext(Dispatchers.IO) {
        val path = file(name).path
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(max(bounds.outWidth, bounds.outHeight), maxEdge)
        }
        BitmapFactory.decodeFile(path, options) ?: error("Missing photo $name")
    }

    suspend fun delete(names: Collection<String>) = withContext(Dispatchers.IO) {
        names.forEach { file(it).delete() }
    }

    /** Files in the photos folder that no outfit references and that are older than [minAgeMs]. */
    suspend fun deleteUnreferenced(referenced: Set<String>, minAgeMs: Long) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - minAgeMs
        dir.listFiles()?.forEach { f ->
            if (f.name !in referenced && f.lastModified() < cutoff) f.delete()
        }
    }

    private fun write(bitmap: Bitmap): String {
        val name = "${UUID.randomUUID()}.jpg"
        val tmp = File(dir, "$name.tmp")
        FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        check(tmp.renameTo(File(dir, name))) { "Couldn't save photo" }
        return name
    }

    private fun sampleSize(longEdge: Int, target: Int): Int {
        var sample = 1
        while (longEdge / (sample * 2) >= target) sample *= 2
        return sample
    }

    private fun scaleDown(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / longEdge
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true,
        )
    }

    private fun rotate(bitmap: Bitmap, quarterTurns: Int): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return bitmap
        val matrix = Matrix().apply { postRotate(90f * turns) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun applyExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val MAX_EDGE = 2048
        const val JPEG_QUALITY = 88
    }
}
