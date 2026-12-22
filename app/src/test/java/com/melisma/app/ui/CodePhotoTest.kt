package com.melisma.app.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CodePhotoTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun picture(text: String?): Bitmap {
        val bitmap = Bitmap.createBitmap(3_000, 2_000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.DKGRAY) }
        if (text != null) {
            val code = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1_000, 1_000)
            for (y in 0 until 1_000) for (x in 0 until 1_000) {
                bitmap.setPixel(900 + x, 500 + y, if (code[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }

    private fun taken(text: String?): Pair<CodePhoto, File> {
        val photo = CodePhoto(context.cacheDir)
        val file = File(context.cacheDir, "${CodePhoto.FOLDER}/code.jpg")
        file.parentFile?.mkdirs()
        file.outputStream().use { picture(text).compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return photo to file
    }

    @Test
    fun `the code in a picture is read and the picture does not stay`() {
        val (photo, file) = taken("melisma-tv1:192.168.1.9:5000:key")

        assertEquals("melisma-tv1:192.168.1.9:5000:key", photo.read())
        assertFalse(file.exists())
    }

    @Test
    fun `a picture of something else reads as nothing and does not stay either`() {
        val (photo, file) = taken(null)

        assertNull(photo.read())
        assertFalse(file.exists())
    }
}
