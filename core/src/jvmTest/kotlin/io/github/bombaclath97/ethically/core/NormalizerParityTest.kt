// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core

import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals

/** The hand-made accent table must agree with real Unicode decomposition. */
class NormalizerParityTest {
    private val marks = Regex("""\p{M}+""")
    private val nonAlnum = Regex("""[^a-z0-9]+""")

    private fun reference(text: String) =
        Normalizer
            .normalize(text, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace(nonAlnum, " ")
            .trim()

    @Test
    fun agreesWithNfdOnLatinLetters() {
        val latin = (0xC0..0x24F) + (0x1E00..0x1EFF)
        for (cp in latin) {
            val s = "x${Char(cp)}x"
            val ref = reference(s)
            // Where NFD leaves a letter alone (ß, ø...), the table folds it on purpose: skip those.
            if (ref == "x x") continue
            assertEquals(ref, normalizeName(s), "U+%04X %s".format(cp, s))
        }
    }
}
