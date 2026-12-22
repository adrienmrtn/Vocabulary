package com.vikstudios.bovary.ui.duels.social

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** The QR code of a friend's link: drawn for the member's own, read from the camera for a friend's. */
object FriendCode {
    /** Ink on white, set here so that any camera can read the code. */
    private const val INK = 0xFF22262E.toInt()
    private const val PAPER = 0xFFFFFFFF.toInt()

    /** The modules of the code, one dot each and no margin. */
    fun matrix(text: String): BitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0))

    /** One pixel per module: to be drawn without smoothing. */
    fun image(text: String): ImageBitmap {
        val modules = matrix(text)
        val pixels = IntArray(modules.width * modules.height) { index ->
            if (modules[index % modules.width, index / modules.width]) INK else PAPER
        }
        return Bitmap.createBitmap(pixels, modules.width, modules.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The text of the code in a picture, or null when there is none. */
    fun read(source: LuminanceSource): String? = try {
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: ReaderException) {
        null
    }
}
