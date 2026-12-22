package com.melisma.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.File

/**
 * A picture of the television's code, taken by the phone's own camera app.
 *
 * Rather than Google's scanner, which Play services downloads when first asked for and on some
 * phones never does, or a viewfinder here, which would need the camera permission for something done
 * once.
 */
internal class CodePhoto(cache: File) {

    private val file = File(cache, "$FOLDER/code.jpg")

    /** Somewhere for the camera app to write to. */
    fun uri(context: Context): Uri {
        file.parentFile?.mkdirs()
        file.delete()
        return FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    }

    /** What the code in the picture says, or null. The picture goes either way: it shows the key. */
    fun read(): String? = try {
        // Whole, a modern camera's picture is a couple of hundred megabytes of pixels.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        // More than one size: a screen's own pixels can hide the code at one and not at the next.
        listOf(1_600, 1_000, 2_400).firstNotNullOfOrNull { wanted ->
            val options = BitmapFactory.Options().apply { inSampleSize = (longest / wanted).coerceAtLeast(1) }
            BitmapFactory.decodeFile(file.path, options)?.let { bitmap -> readCode(bitmap).also { bitmap.recycle() } }
        }
    } finally {
        delete()
    }

    fun delete() {
        file.delete()
    }

    companion object {
        /** Named in `update_paths.xml`, which is what lets the camera app write there. */
        const val FOLDER = "code"

        fun readCode(bitmap: Bitmap): String? {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            return try {
                QRCodeReader().decode(
                    BinaryBitmap(HybridBinarizer(source)),
                    mapOf(DecodeHintType.TRY_HARDER to true),
                ).text
            } catch (_: ReaderException) {
                null
            }
        }
    }
}
