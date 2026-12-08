// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core

/**
 * Lowercase accented Latin letters by their base letter (Latin-1, Latin Extended-A/B, Latin Extended
 * Additional). Common Kotlin has no Unicode decomposition (java.text.Normalizer is JVM only), so this
 * table stands in for "NFD, then drop the marks"; a JVM test checks it against Normalizer.
 */
private val ACCENTED =
    mapOf(
        "a" to "àáâãäåāăąǎǟǡǻȁȃȧḁạảấầẩẫậắằẳẵặ",
        "b" to "ḃḅḇ",
        "c" to "çćĉċčḉ",
        "d" to "ďḋḍḏḑḓ",
        "e" to "èéêëēĕėęěȅȇȩḕḗḙḛḝẹẻẽếềểễệ",
        "f" to "ḟ",
        "g" to "ĝğġģǧǵḡ",
        "h" to "ĥȟḣḥḧḩḫẖ",
        "i" to "ìíîïĩīĭįǐȉȋḭḯỉị",
        "j" to "ĵǰ",
        "k" to "ķǩḱḳḵ",
        "l" to "ĺļľḷḹḻḽ",
        "m" to "ḿṁṃ",
        "n" to "ñńņňǹṅṇṉṋ",
        "o" to "òóôõöōŏőơǒǫǭȍȏȫȭȯȱṍṏṑṓọỏốồổỗộớờởỡợ",
        "p" to "ṕṗ",
        "r" to "ŕŗřȑȓṙṛṝṟ",
        "s" to "śŝşšșṡṣṥṧṩ",
        "t" to "ţťțṫṭṯṱẗ",
        "u" to "ùúûüũūŭůűųưǔǖǘǚǜȕȗṳṵṷṹṻụủứừửữự",
        "v" to "ṽṿ",
        "w" to "ŵẁẃẅẇẉẘ",
        "x" to "ẋẍ",
        "y" to "ýÿŷȳẏẙỳỵỷỹ",
        "z" to "źżžẑẓẕ",
    )

/** Letters NFD does not decompose, folded the way people type them. */
private val LIGATURES = mapOf('ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ı' to "i")

private val FOLD: Map<Char, Char> =
    ACCENTED.flatMap { (base, accented) -> accented.map { it to base.single() } }.toMap()

/** Combining marks (U+0300..U+036F), in case the text comes already decomposed. */
private val COMBINING = '\u0300'..'\u036f'

/**
 * The form names are matched in: lowercase, no accents, anything but a-z and 0-9 collapsed to one space.
 * "L'Étoile Paris" -> "l etoile paris". Used to build the search index and to look it up, on every platform.
 */
fun normalizeName(text: String): String {
    val folded = StringBuilder(text.length)
    for (c in text.lowercase()) {
        when {
            c in COMBINING -> Unit
            c in FOLD -> folded.append(FOLD.getValue(c))
            c in LIGATURES -> folded.append(LIGATURES.getValue(c))
            else -> folded.append(c)
        }
    }
    val out = StringBuilder(folded.length)
    var pendingSpace = false
    for (c in folded) {
        if (c in 'a'..'z' || c in '0'..'9') {
            if (pendingSpace && out.isNotEmpty()) out.append(' ')
            pendingSpace = false
            out.append(c)
        } else {
            pendingSpace = true
        }
    }
    return out.toString()
}
