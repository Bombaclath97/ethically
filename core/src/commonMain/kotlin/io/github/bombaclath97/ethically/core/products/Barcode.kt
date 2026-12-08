// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core.products

private val DIGITS = Regex("^[0-9]{8,14}$")
private const val CHECK_WEIGHT = 3
private const val MODULUS = 10

/**
 * GTIN barcodes (EAN-8, UPC-A, EAN-13, GTIN-14): digits only, last digit is a mod-10 check digit
 * where, counting from the right after the check digit, odd positions weigh 3 and even ones 1.
 */
object Barcode {
    fun isValid(code: String): Boolean {
        if (!DIGITS.matches(code)) return false
        val digits = code.map { it - '0' }
        val body = digits.dropLast(1).reversed()
        val sum = body.withIndex().sumOf { (i, d) -> if (i % 2 == 0) d * CHECK_WEIGHT else d }
        return (MODULUS - sum % MODULUS) % MODULUS == digits.last()
    }
}
