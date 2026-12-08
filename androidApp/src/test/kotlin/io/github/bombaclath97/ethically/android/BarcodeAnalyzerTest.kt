// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.android

import com.google.zxing.BarcodeFormat
import com.google.zxing.oned.EAN13Writer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val WHITE: Byte = -1 // 0xFF
private const val BLACK: Byte = 0

class BarcodeAnalyzerTest {
    private val analyzer = BarcodeAnalyzer {}

    /** A printed EAN-13 as a grayscale image: [width] x [height], bars vertical. */
    private fun ean13(
        code: String,
        width: Int = 400,
        height: Int = 200,
    ): ByteArray {
        val m = EAN13Writer().encode(code, BarcodeFormat.EAN_13, width, height)
        return ByteArray(width * height) { i -> if (m[i % width, i / width]) BLACK else WHITE }
    }

    /** What the sensor of a phone held upright delivers: the scene turned a quarter counter-clockwise. */
    private fun sensorView(
        upright: ByteArray,
        width: Int,
        height: Int,
    ): ByteArray {
        val out = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) out[(width - 1 - x) * height + y] = upright[y * width + x]
        }
        return out
    }

    @Test
    fun `reads a level barcode`() {
        assertEquals("2000000000015", analyzer.decode(ean13("2000000000015"), 400, 200, 0))
    }

    @Test
    fun `reads it from a portrait sensor frame, using the rotation`() {
        val frame = sensorView(ean13("2000000000022"), 400, 200) // now 200 wide, 400 high
        assertEquals("2000000000022", analyzer.decode(frame, 200, 400, 90))
    }

    @Test
    fun `nothing in an empty frame`() {
        assertNull(analyzer.decode(ByteArray(400 * 200) { WHITE }, 400, 200, 0))
    }
}
