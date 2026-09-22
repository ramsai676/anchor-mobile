package com.ramsai.anchor

import com.ramsai.anchor.engine.Finding
import com.ramsai.anchor.engine.analyse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Each of these caught a real bug. They check clause numbers rather than
// counting findings, because the counts stayed right while the citations broke.
class EngineTest {

    private val sample: String =
        javaClass.classLoader!!.getResourceAsStream("saas-agreement.txt")!!
            .bufferedReader().use { it.readText() }

    private val result = analyse(sample)

    private fun find(id: String): Finding? = result.findings.firstOrNull { it.ruleId == id }

    @Test
    fun `splits long numbered clauses`() {
        assertTrue("only ${result.clauses.size} clauses", result.clauses.size >= 35)
    }

    // Rejecting long lines as headings merged 7.2 into 7.1.
    @Test
    fun `7_1 and 7_2 are separate clauses`() {
        assertEquals("7.1", find("liability_cap")?.clauseNumber)
        assertEquals("7.2", find("unlimited_liability")?.clauseNumber)
    }

    @Test
    fun `auto-renewal cites 2_2 not 2_1`() {
        assertEquals("2.2", find("auto_renewal")?.clauseNumber)
    }

    // The heading names the topic, it does not say which law applies.
    @Test
    fun `governing law cites the operative clause not the heading`() {
        assertEquals("14.1", find("governing_law")?.clauseNumber)
    }

    @Test
    fun `every finding carries a source quote`() {
        assertTrue(result.findings.all { it.quote.length > 5 })
    }

    @Test
    fun `every finding carries an explanation`() {
        assertTrue(result.findings.all { it.explanation.length > 20 })
    }

    @Test
    fun `detects the terms that matter`() {
        val required = listOf(
            "auto_renewal", "unlimited_liability", "unilateral_amendment", "non_compete",
            "price_increase", "late_interest", "indemnity", "warranty_disclaimer"
        )
        val missing = required.filter { find(it) == null }
        assertTrue("missing: $missing", missing.isEmpty())
    }

    @Test
    fun `finds the one-sided price increase`() {
        assertTrue(result.findings.any { it.ruleId == "asym_price_increase" })
    }

    @Test
    fun `asymmetry findings cite a clause number`() {
        assertTrue(
            result.findings.filter { it.ruleId.startsWith("asym_") }
                .all { it.clauseNumber != null }
        )
    }

    // If this fails the app invented something.
    @Test
    fun `every matched span exists verbatim in the source document`() {
        val flat = sample.replace(Regex("""\s+"""), " ")
        val fabricated = result.findings.filter {
            !flat.contains(it.matchText.replace(Regex("""\s+"""), " "))
        }
        assertTrue("fabricated: ${fabricated.map { it.ruleId }}", fabricated.isEmpty())
    }

    @Test
    fun `findings are ordered by severity then position`() {
        val ranks = result.findings.map { it.severity.rank }
        assertEquals(ranks.sortedDescending(), ranks)
    }
}
