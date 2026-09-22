package com.ramsai.anchor.engine

// Cut into clauses, then let each rule point at the ones it recognises.

data class Finding(
    val ruleId: String,
    val label: String,
    val category: String,
    val severity: Severity,
    val clauseId: String,
    val clauseLabel: String,
    val clauseNumber: String?,
    val clauseIndex: Int,
    val matchText: String,
    val groups: List<String>,
    val quote: String,
    val explanation: String
)

data class Coverage(val clauses: Int, val clausesWithFindings: Int, val words: Int)

data class Analysis(
    val clauses: List<Clause>,
    val findings: List<Finding>,
    val counts: Map<Severity, Int>,
    val coverage: Coverage
)

// Operative clauses use the defined term, not the registered name, so prefer the
// defined terms and fall back to the names in the parties clause.
private val DEFINED_TERM = Regex("""\(\s*(?:the\s+)?["“']([A-Z][\w\s]{2,30})["”']\s*\)""")
private val NOT_A_PARTY = Regex("""agreement|services|effective date|term${'$'}""", RegexOption.IGNORE_CASE)
private val TRAILING_DEFINED = Regex("""\s*\((?:the\s+)?["“']?[\w\s]+["”']?\)\s*${'$'}""", RegexOption.IGNORE_CASE)

private fun partyNamesFrom(findings: List<Finding>, text: String): List<String> {
    val terms = mutableListOf<String>()
    for (m in DEFINED_TERM.findAll(text.take(4000))) {
        val term = m.groupValues[1].trim()
        if (NOT_A_PARTY.containsMatchIn(term)) continue
        if (term !in terms) terms.add(term)
    }
    if (terms.size >= 2) return terms.take(2)

    val hit = findings.firstOrNull { it.ruleId == "parties" } ?: return terms
    return hit.groups
        .filter { it.isNotBlank() }
        .map { it.replace(TRAILING_DEFINED, "").trim() }
        .filter { it.length in 3..89 }
}

fun analyse(text: String): Analysis {
    val clauses = segment(text)
    val findings = mutableListOf<Finding>()
    val seen = mutableSetOf<String>()

    for (clause in clauses) {
        for (rule in RULES) {
            for (pattern in rule.patterns) {
                // One hit per rule per clause, not a wall of near-duplicates.
                val m = pattern.find(clause.text) ?: continue

                val matchText = m.value.replace(Regex("""\s+"""), " ").trim()
                val key = "${rule.id}::${clause.id}::${matchText.take(60)}"
                if (!seen.add(key)) continue

                findings.add(
                    Finding(
                        ruleId = rule.id,
                        label = rule.label,
                        category = rule.category,
                        severity = rule.severity,
                        clauseId = clause.id,
                        clauseLabel = clause.label,
                        clauseNumber = clause.number,
                        clauseIndex = clause.index,
                        matchText = matchText,
                        groups = m.groupValues.drop(1),
                        quote = quoteAround(clause.text, m.range.first, m.value.length),
                        explanation = rule.explain
                    )
                )
                break
            }
        }
    }

    findings.addAll(detectAsymmetry(findings, partyNamesFrom(findings, text)))

    val sorted = findings.sortedWith(
        compareByDescending<Finding> { it.severity.rank }.thenBy { it.clauseIndex }
    )

    val counts = Severity.entries.associateWith { sev -> sorted.count { it.severity == sev } }

    return Analysis(
        clauses = clauses,
        findings = sorted,
        counts = counts,
        coverage = Coverage(
            clauses = clauses.size,
            clausesWithFindings = sorted.map { it.clauseId }.toSet().size,
            words = text.trim().split(Regex("""\s+""")).count { it.isNotEmpty() }
        )
    )
}
