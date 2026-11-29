package org.chifinanzi.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.test.runTest
import org.chifinanzi.core.AppDatabase
import org.chifinanzi.shared.data.DatabaseVerdictRepository
import org.chifinanzi.shared.data.IncompatibleDatabaseException
import org.chifinanzi.shared.model.Light
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DatabaseVerdictRepositoryTest {
    private val file = File.createTempFile("chifinanzi-test", ".db").also { it.delete() }

    @AfterTest
    fun cleanup() {
        file.delete()
    }

    /** Brand 1 "Booking.com" -> 2 "Booking Holdings" (listed by OHCHR); 3 "Booking" is a less connected namesake. */
    private fun build(schema: Int = AppDatabase.SCHEMA_VERSION): DatabaseVerdictRepository {
        val db = BundledSQLiteDriver().open(file.path)
        AppDatabase.CREATE.forEach(db::execSQL)
        listOf(
            "INSERT INTO meta VALUES ('schema_version', '$schema'), ('built_at', '2026-11-30T00:00:00Z')",
            "INSERT INTO entity VALUES (1, 'Booking.com'), (2, 'Booking Holdings'), (3, 'Booking (film)')",
            "INSERT INTO name VALUES ('booking com', 1, 0), ('booking', 1, 0), ('booking', 3, 1)",
            "INSERT INTO controller VALUES (1, 2), (2, 1)", // a cycle in the data must not loop
            "INSERT INTO criterion VALUES ('weapons', 0), ('occupation', 1)",
            "INSERT INTO criterion_text VALUES ('weapons', 'en', 'Weapons', NULL), ('weapons', 'it', 'Armi', NULL), " +
                "('occupation', 'en', 'Occupation', 'UN caveat'), ('occupation', 'it', 'Occupazione', 'Avvertenza ONU')",
            "INSERT INTO finding VALUES (0, 2, 'occupation', 'negative', 'https://example.org/report')",
            "INSERT INTO finding_text VALUES (0, 'en', 'in the UN database', '(e) services'), " +
                "(0, 'it', 'nel database ONU', '(e) servizi')",
        ).forEach(db::execSQL)
        return DatabaseVerdictRepository(db)
    }

    @Test
    fun `finds a brand by normalized name and walks up the chain`() =
        runTest {
            val v = build().use { it.find("  BOOKING.COM ") }!!
            assertEquals(listOf("Booking.com", "Booking Holdings"), v.chain.map { it.name })
            assertEquals(listOf("Q1", "Q2"), v.chain.map { it.qid })
            assertEquals(false, v.isSample)
        }

    @Test
    fun `the best ranked namesake wins`() =
        runTest {
            assertEquals("Booking.com", build().use { it.find("Booking") }?.brand?.name)
        }

    @Test
    fun `a finding on a controller colors the brand, with texts in every language`() =
        runTest {
            val v = build().use { it.find("booking.com") }!!
            assertEquals(listOf("weapons", "occupation"), v.criteria.map { it.id })
            assertEquals(Light.NO_DATA, v.criteria[0].light)
            val occupation = v.criteria[1]
            assertEquals(Light.RED, occupation.light)
            val f = occupation.findings.single()
            assertEquals("Booking Holdings", f.company.name)
            assertEquals("nel database ONU", f.reason.get("it"))
            assertEquals("(e) services", f.detail.get("de"))
            assertEquals("Avvertenza ONU", occupation.note?.get("it"))
        }

    @Test
    fun `unknown names are not found`() =
        runTest {
            build().use {
                assertNull(it.find("nothing like this"))
                assertNull(it.find("!!!"))
            }
        }

    @Test
    fun `refuses a database built for another schema`() {
        assertFailsWith<IncompatibleDatabaseException> { build(schema = 999) }
    }
}
