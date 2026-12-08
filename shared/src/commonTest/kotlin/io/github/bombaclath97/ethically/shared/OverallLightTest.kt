// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared

import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.model.LocalizedText
import io.github.bombaclath97.ethically.shared.model.Scope
import io.github.bombaclath97.ethically.shared.profile.OverallState
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import io.github.bombaclath97.ethically.shared.profile.overallLight
import kotlin.test.Test
import kotlin.test.assertEquals

class OverallLightTest {
    private val sources = LocalizedText.of("some sources")

    private fun red(id: String) = CriterionResult(id, LocalizedText.of(id), Light.RED, checked = sources)

    private fun green(id: String) = CriterionResult(id, LocalizedText.of(id), Light.GREEN)

    /** Looked at the sources, found nothing. */
    private fun noneFound(id: String) = CriterionResult(id, LocalizedText.of(id), Light.NO_DATA, checked = sources)

    /** Nothing to look at. */
    private fun noData(id: String) = CriterionResult(id, LocalizedText.of(id), Light.NO_DATA)

    private val all = UserProfile()

    private fun without(vararg ids: String) = UserProfile(ids.toSet())

    @Test
    fun `by default every criterion is the user's, including ones added later`() {
        val o = overallLight(listOf(noneFound("weapons"), noneFound("brand-new")), all)
        assertEquals(listOf("weapons", "brand-new"), o.mine.map { it.id })
        assertEquals(emptyList(), o.others)
    }

    @Test
    fun `red when one of the user's criteria is red`() {
        val o = overallLight(listOf(noneFound("weapons"), red("occupation"), green("labels")), all)
        assertEquals(OverallState.RED, o.light)
    }

    @Test
    fun `red wins over a red outside the user's choices`() {
        val o = overallLight(listOf(red("weapons"), red("occupation")), without("occupation"))
        assertEquals(OverallState.RED, o.light)
    }

    @Test
    fun `yellow when the only red is outside the user's choices`() {
        val o = overallLight(listOf(noneFound("weapons"), red("occupation")), without("occupation"))
        assertEquals(OverallState.YELLOW, o.light)
        assertEquals(listOf("weapons"), o.mine.map { it.id })
        assertEquals(listOf("occupation"), o.others.map { it.id })
    }

    @Test
    fun `yellow even when the user's own criteria had no data`() {
        val o = overallLight(listOf(noData("palm-oil"), red("occupation")), without("occupation"))
        assertEquals(OverallState.YELLOW, o.light)
    }

    @Test
    fun `yellow when every criterion is turned off and one is red`() {
        val o = overallLight(listOf(red("occupation"), noneFound("weapons")), without("occupation", "weapons"))
        assertEquals(OverallState.YELLOW, o.light)
        assertEquals(emptyList(), o.mine)
    }

    @Test
    fun `green when nothing was found after looking`() {
        assertEquals(OverallState.GREEN, overallLight(listOf(noneFound("weapons"), noData("palm-oil")), all).light)
    }

    @Test
    fun `green with a positive light`() {
        assertEquals(OverallState.GREEN, overallLight(listOf(green("labels"), noData("palm-oil")), all).light)
    }

    @Test
    fun `not green when only a criterion outside the user's choices was checked`() {
        val o = overallLight(listOf(noneFound("weapons"), noData("palm-oil")), without("weapons"))
        assertEquals(OverallState.NO_DATA, o.light)
    }

    @Test
    fun `no data when none of the user's criteria had anything to look at`() {
        // An unknown brand, and a product without data: only product criteria, all without data.
        val product =
            listOf(noData("palm-oil"), noData("green-score")).map { it.copy(scope = Scope.PRODUCT) }
        assertEquals(OverallState.NO_DATA, overallLight(product, all).light)
    }

    @Test
    fun `no data without any criterion`() {
        val o = overallLight(emptyList(), all)
        assertEquals(OverallState.NO_DATA, o.light)
        assertEquals(emptyList(), o.mine)
        assertEquals(emptyList(), o.others)
    }

    @Test
    fun `no data when every criterion is turned off and none is red`() {
        assertEquals(OverallState.NO_DATA, overallLight(listOf(noneFound("weapons")), without("weapons")).light)
    }

    @Test
    fun `only product criteria are judged like any other`() {
        val product = listOf(red("palm-oil"), green("labels")).map { it.copy(scope = Scope.PRODUCT) }
        assertEquals(OverallState.RED, overallLight(product, all).light)
        assertEquals(OverallState.YELLOW, overallLight(product, without("palm-oil")).light)
    }

    @Test
    fun `turning a criterion on and off`() {
        val p = all.with("weapons", enabled = false)
        assertEquals(setOf("weapons"), p.disabled)
        assertEquals(false, p.isEnabled("weapons"))
        assertEquals(true, p.isEnabled("occupation"))
        assertEquals(all, p.with("weapons", enabled = true))
    }

    @Test
    fun `an opt-in criterion counts only once the user turns it on`() {
        val vegan =
            CriterionResult("vegan", LocalizedText.of("Vegan"), Light.RED, scope = Scope.PRODUCT, optIn = true)
        val fine = CriterionResult("weapons", LocalizedText.of("Weapons"), Light.GREEN)
        val default = overallLight(listOf(fine, vegan), UserProfile())
        assertEquals(OverallState.YELLOW, default.light) // off by default: a heads-up, not red
        assertEquals(listOf("vegan"), default.others.map { it.id })
        val vegans = UserProfile().with("vegan", enabled = true, optIn = true)
        assertEquals(OverallState.RED, overallLight(listOf(fine, vegan), vegans).light)
        assertEquals(UserProfile(), vegans.with("vegan", enabled = false, optIn = true))
    }
}
