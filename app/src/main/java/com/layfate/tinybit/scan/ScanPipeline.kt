package com.layfate.tinybit.scan

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.layfate.tinybit.data.GameRepository
import com.layfate.tinybit.data.PendingItem
import com.layfate.tinybit.engine.Catalog
import com.layfate.tinybit.engine.Category
import com.layfate.tinybit.engine.EngineOptions
import com.layfate.tinybit.engine.FallbackSegmenter
import com.layfate.tinybit.engine.Label
import com.layfate.tinybit.engine.PHash
import com.layfate.tinybit.engine.PixelEngine
import com.layfate.tinybit.engine.RarityEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Photo → ML Kit cut-out + label → 32/64 choice → pixel engine → rarity roll → pending item.
 * ML Kit runs on the phone (Google Play services). If its models are not installed yet, the
 * border-colour [FallbackSegmenter] stands in, so a scan never fails for lack of a download.
 */
class ScanPipeline(private val repo: GameRepository) {
    private val segmenter by lazy {
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build())
    }
    private val labeler by lazy { ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS) }

    suspend fun process(photo: Bitmap): PendingItem = coroutineScope {
        val input = InputImage.fromBitmap(photo, 0)
        val labelsJob = async { labels(input) }
        val maskJob = async { mlKitMask(input, photo.width, photo.height) }
        val labels = labelsJob.await()
        val sceneByLabel = Catalog.bestLabel(labels)?.let { Catalog.isScene(it.text) } == true

        withContext(Dispatchers.Default) {
            val image = Images.toPixelImage(photo)
            val mask = if (sceneByLabel) null else maskJob.await() ?: FallbackSegmenter.segment(image)
            if (sceneByLabel) maskJob.cancel()

            // Name the thing from a second look at the cut-out alone; for an object, scene labels
            // ("Room", "Field") describe the background, so they cannot name it.
            val focused = if (mask != null) focusedLabels(photo, mask) else emptyList()
            val best = if (mask != null) {
                Catalog.bestLabel(labels.filterNot { Catalog.isScene(it.text) }, focused.filterNot { Catalog.isScene(it.text) })
            } else {
                Catalog.bestLabel(labels)
            }
            val labelCategory = best?.let { Catalog.categorize(it.text) }

            val wantedCategory = labelCategory ?: Category.OBJECT
            val result = PixelEngine.convert(
                image, mask,
                EngineOptions(scene = mask == null, preferLarge = wantedCategory.large, glint = wantedCategory.shiny),
            )
            val category = if (result.scene) Category.SCENE else if (wantedCategory == Category.SCENE) Category.OBJECT else wantedCategory

            val hash = PHash.of(image)
            val day = RarityEngine.today()
            val labelText = best?.text?.takeIf { !result.scene || labelCategory == Category.SCENE }
                ?: Catalog.fallbackLabel(category, hash)
            val first = labelText.lowercase() !in repo.player.current().seenLabels
            val roll = RarityEngine.roll(hash, day, result.complexity, result.colorVariety, first)
            val duplicate = repo.isDuplicateToday(hash, day)

            val (id, spriteFile, photoFile) = repo.newItemFiles()
            withContext(Dispatchers.IO) {
                Images.savePng(Images.toBitmap(result.sprite), spriteFile)
                Images.saveJpeg(photo, photoFile)
            }
            PendingItem(
                id = id,
                name = Catalog.itemName(labelText, roll.rarity, hash),
                label = labelText,
                category = category,
                rarity = roll.rarity,
                size = result.size,
                value = roll.value,
                pHash = hash,
                dayIndex = day,
                spriteFile = spriteFile,
                photoFile = photoFile,
                duplicate = duplicate,
                upgraded = roll.upgraded,
                firstOfLabel = first,
            )
        }
    }

    private suspend fun labels(input: InputImage, timeoutMs: Long = 4_000): List<Label> = try {
        withTimeoutOrNull(timeoutMs) { labeler.process(input).await() }
            ?.map { Label(it.text, it.confidence) } ?: emptyList()
    } catch (e: Exception) {
        Log.w(TAG, "Image labeling unavailable: ${e.message}")
        emptyList()
    }

    /**
     * Labels for the subject alone: the photo cropped to the mask's bounds (plus a margin) with the
     * background faded to neutral grey, so the labeler sees the object rather than the room.
     */
    private suspend fun focusedLabels(photo: Bitmap, mask: FloatArray): List<Label> {
        val w = photo.width
        val h = photo.height
        var x0 = w
        var y0 = h
        var x1 = -1
        var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if (mask[y * w + x] >= 0.5f) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        if (x1 < x0 || y1 < y0) return emptyList()
        val margin = (maxOf(x1 - x0, y1 - y0) * 0.1f).toInt()
        x0 = (x0 - margin).coerceAtLeast(0)
        y0 = (y0 - margin).coerceAtLeast(0)
        x1 = (x1 + margin).coerceAtMost(w - 1)
        y1 = (y1 + margin).coerceAtMost(h - 1)
        val cw = x1 - x0 + 1
        val ch = y1 - y0 + 1
        if (cw < 16 || ch < 16) return emptyList()
        val px = IntArray(cw * ch)
        photo.getPixels(px, 0, cw, x0, y0, cw, ch)
        for (y in 0 until ch) for (x in 0 until cw) {
            val a = mask[(y0 + y) * w + x0 + x].coerceIn(0f, 1f)
            if (a >= 0.99f) continue
            val c = px[y * cw + x]
            fun mix(shift: Int) = (((c shr shift) and 0xFF) * a + 128 * (1 - a)).toInt()
            px[y * cw + x] = (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }
        val crop = Bitmap.createBitmap(px, cw, ch, Bitmap.Config.ARGB_8888)
        return labels(InputImage.fromBitmap(crop, 0), timeoutMs = 3_000)
    }

    private suspend fun mlKitMask(input: InputImage, w: Int, h: Int): FloatArray? = try {
        withTimeoutOrNull(6_000) {
            val result = segmenter.process(input).await()
            val buffer = result.foregroundConfidenceMask ?: return@withTimeoutOrNull null
            buffer.rewind()
            FloatArray(w * h).also { if (buffer.remaining() >= it.size) buffer.get(it) else return@withTimeoutOrNull null }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Subject segmentation unavailable, using fallback: ${e.message}")
        null
    }

    private companion object {
        const val TAG = "TinybitScan"
    }
}
