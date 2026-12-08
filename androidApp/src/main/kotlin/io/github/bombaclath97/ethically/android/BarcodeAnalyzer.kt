// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.android

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import io.github.bombaclath97.ethically.core.products.Barcode

private const val QUARTER_TURN = 90
private const val THREE_QUARTER_TURN = 270

/** Product barcodes only: EAN-13, EAN-8, UPC-A, UPC-E. */
private val HINTS =
    mapOf(
        DecodeHintType.POSSIBLE_FORMATS to
            listOf(BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E),
        DecodeHintType.TRY_HARDER to true,
    )

/** A grayscale frame. */
private class Luma(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
)

/**
 * Decodes product barcodes from camera frames with ZXing (Apache 2.0, pure Java: no Google Play services).
 * Calls [onFound] with every valid barcode read (check digit verified); runs on the analysis thread.
 */
class BarcodeAnalyzer(
    private val onFound: (String) -> Unit,
) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply { setHints(HINTS) }

    override fun analyze(image: ImageProxy) {
        image.use {
            val frame = luma(it)
            decode(frame.bytes, frame.width, frame.height, it.imageInfo.rotationDegrees)?.let(onFound)
        }
    }

    /**
     * A valid product barcode in a grayscale frame, or null. 1D readers scan rows: first the frame as the user
     * sees it ([rotationDegrees] applied: barcode held level), then as the sensor gives it.
     */
    internal fun decode(
        bytes: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int,
    ): String? {
        val frame = Luma(bytes, width, height)
        val upright = rotate(frame, rotationDegrees)
        val code = decode(upright) ?: if (upright !== frame) decode(frame) else null
        return code?.takeIf(Barcode::isValid)
    }

    private fun decode(frame: Luma): String? =
        try {
            val source =
                PlanarYUVLuminanceSource(
                    frame.bytes,
                    frame.width,
                    frame.height,
                    0,
                    0,
                    frame.width,
                    frame.height,
                    false,
                )
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: ReaderException) {
            null
        } finally {
            reader.reset()
        }

    /** The Y (luminance) plane, without the row padding some devices add. */
    private fun luma(image: ImageProxy): Luma {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val width = image.width
        val height = image.height
        val bytes = ByteArray(width * height)
        for (row in 0 until height) {
            buffer.position(row * plane.rowStride)
            buffer.get(bytes, row * width, width)
        }
        return Luma(bytes, width, height)
    }

    /** Rotates clockwise by [degrees] (0, 90, 180, 270); 0 and 180 are left as they are (rows stay rows). */
    private fun rotate(
        frame: Luma,
        degrees: Int,
    ): Luma {
        if (degrees != QUARTER_TURN && degrees != THREE_QUARTER_TURN) return frame
        val w = frame.width
        val h = frame.height
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val target =
                    if (degrees == QUARTER_TURN) x * h + (h - 1 - y) else (w - 1 - x) * h + y
                out[target] = frame.bytes[y * w + x]
            }
        }
        return Luma(out, h, w)
    }
}
