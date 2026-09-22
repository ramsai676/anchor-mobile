package com.ramsai.anchor.engine

// Rules locate, they never write. Each one can only point at text already in the
// document. Nothing here can invent a clause or a number.

enum class Severity(val rank: Int) { INFO(0), WATCH(1), RISK(2) }

data class Rule(
    val id: String,
    val label: String,
    val category: String,
    val severity: Severity,
    val patterns: List<Regex>,
    val explain: String
)

private const val MONEY =
    """(?:[${'$'}£€₹]\s?[\d,]+(?:\.\d{2})?|(?:USD|EUR|GBP|INR|NOK)\s?[\d,]+(?:\.\d{2})?|[\d,]+\s?(?:lakh|crore|million|billion))"""

private const val DAYS =
    """(\d{1,4}|thirty|sixty|ninety|fifteen|forty-five|one hundred and eighty)\s*[-\s]?\s*(day|business day|week|month|year)s?"""

private fun ci(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

val RULES: List<Rule> = listOf(
    Rule(
        "parties", "Parties", "Identity", Severity.INFO,
        listOf(
            ci("""\bbetween\s+(.{3,90}?)\s+(?:and|&)\s+(.{3,90}?)(?:[,.]|\s+\()"""),
            ci("""\bby and between\s+(.{3,90}?)\s+and\s+(.{3,90}?)[,.]""")
        ),
        "Names the entities bound by this agreement. Everything else in the document allocates rights between exactly these two."
    ),
    Rule(
        "effective_date", "Effective date", "Time", Severity.INFO,
        listOf(
            ci("""\beffective\s+(?:as\s+of\s+|date[:\s]+|on\s+)([A-Z][a-z]+\s+\d{1,2},?\s+\d{4}|\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4})"""),
            ci("""\bcommenc(?:es|ing|ement date)\s+(?:on\s+)?([A-Z][a-z]+\s+\d{1,2},?\s+\d{4})""")
        ),
        "The date obligations start running. Every notice period and deadline in the contract is counted from a date like this one."
    ),
    Rule(
        "term_length", "Term length", "Time", Severity.INFO,
        listOf(
            ci("""\bterm\s+of\s+(?:this\s+agreement\s+)?(?:shall\s+be\s+|is\s+)?$DAYS"""),
            ci("""\bfor\s+an?\s+initial\s+(?:term|period)\s+of\s+$DAYS""")
        ),
        "How long the agreement runs before it ends or renews."
    ),
    Rule(
        "auto_renewal", "Automatic renewal", "Time", Severity.RISK,
        listOf(
            ci("""\b(?:automatically\s+renew|auto-?renew|shall\s+renew\s+automatically|evergreen)\w*"""),
            ci("""\brenew(?:s|ed)?\s+for\s+successive\s+(?:periods|terms)""")
        ),
        "This contract renews itself unless someone actively stops it. Miss the notice window and you are bound for another full term. This is the single most common way organisations end up paying for things they meant to cancel."
    ),
    Rule(
        "notice_period", "Notice period", "Time", Severity.WATCH,
        listOf(
            ci("""\b(?:written\s+)?notice\s+(?:of\s+)?(?:at\s+least\s+|not\s+less\s+than\s+)?$DAYS"""),
            ci("""\b$DAYS\s*(?:prior\s+)?(?:written\s+)?notice""")
        ),
        "The window you must act inside. Read this together with any automatic renewal: the notice period is what makes the renewal escapable or not."
    ),
    Rule(
        "payment_terms", "Payment terms", "Money", Severity.INFO,
        listOf(
            ci("""\bnet\s+(\d{1,3})\b"""),
            ci("""\bpayable\s+within\s+$DAYS"""),
            ci("""\bwithin\s+$DAYS\s+of\s+(?:the\s+)?invoice""")
        ),
        "How long you have to pay after invoicing. Late-payment penalties key off this number."
    ),
    Rule(
        "fees", "Fees and amounts", "Money", Severity.INFO,
        listOf(
            ci("""\b(?:fee|price|amount|sum|consideration|charge)s?\s+of\s+$MONEY"""),
            ci("""$MONEY\s+per\s+(?:month|year|annum|user|seat)""")
        ),
        "A stated monetary amount. Check it against what was actually agreed commercially."
    ),
    Rule(
        "late_interest", "Late payment interest", "Money", Severity.WATCH,
        listOf(
            ci("""\b(?:interest|late\s+(?:fee|charge|payment))\w*\b[^.]{0,80}?(\d{1,2}(?:\.\d+)?)\s*%"""),
            ci("""\b(\d{1,2}(?:\.\d+)?)\s*%\s+per\s+(?:month|annum)\b[^.]{0,80}?(?:overdue|unpaid|past\s+due|late)"""),
            ci("""\b(?:overdue|unpaid|past\s+due)\b[^.]{0,100}?\binterest\b[^.]{0,60}?\d{1,2}(?:\.\d+)?\s*%""")
        ),
        "A penalty rate on overdue amounts. A monthly percentage compounds to a much larger annual rate than it appears."
    ),
    Rule(
        "price_increase", "Unilateral price increase", "Money", Severity.RISK,
        listOf(
            ci("""\b(?:may|reserves?\s+the\s+right\s+to)\s+(?:increase|adjust|modify)\s+(?:the\s+)?(?:fees|prices|charges|rates)"""),
            ci("""\bfees?\s+(?:may\s+be|are\s+subject\s+to)\s+(?:increased?|adjustment)""")
        ),
        "One side can raise the price without the other agreeing. Check whether a cap or a notice requirement limits it, because without one this term is open-ended."
    ),
    Rule(
        "termination_convenience", "Termination for convenience", "Exit", Severity.WATCH,
        // Real clauses put many words between the verb and the qualifier, and
        // often lead with the qualifier instead. A tighter pair found 0 of 3.
        listOf(
            ci("""\bterminate\b[^.]{0,100}?(?:for\s+convenience|without\s+cause|for\s+any\s+reason|with\s+or\s+without\s+cause)"""),
            ci("""\b(?:for\s+convenience|without\s+cause|with\s+or\s+without\s+cause)\b[^.]{0,100}?\bterminat""")
        ),
        "Someone can walk away without needing a reason. Who holds this right, and whether both sides hold it, matters more than the clause itself."
    ),
    Rule(
        "termination_cause", "Termination for cause", "Exit", Severity.INFO,
        listOf(
            ci("""\bterminate\b[^.]{0,120}?(?:material\s+breach|for\s+cause|event\s+of\s+default)"""),
            ci("""\b(?:material\s+breach|event\s+of\s+default)\b[^.]{0,120}?\bterminat"""),
            ci("""\bfails?\s+to\s+cure\b[^.]{0,100}?\bterminat""")
        ),
        "The exit route when the other side fails to perform. Look for whether a cure period applies before termination bites."
    ),
    Rule(
        "liability_cap", "Liability cap", "Risk", Severity.WATCH,
        listOf(
            ci("""\b(?:liability|damages)\s+.{0,80}?(?:shall\s+not\s+exceed|limited\s+to|capped\s+at)\s+.{0,40}?($MONEY|(?:twelve|12|six|6)\s+months?)"""),
            ci("""\b(?:aggregate|total|cumulative)\s+liability\b[^.]{0,140}?(?:shall\s+not\s+exceed|not\s+exceed|limited\s+to|capped)"""),
            // Caps are usually a multiple of fees paid, not a stated figure, which
            // is why requiring money nearby found 1 of 8.
            ci("""\bliabilit(?:y|ies)\b[^.]{0,160}?(?:shall\s+not\s+exceed|will\s+not\s+exceed)[^.]{0,90}?(?:fees|amounts?|charges)\s+(?:paid|payable|received)"""),
            ci("""\bin\s+no\s+event\s+shall\b[^.]{0,140}?\bliab\w+[^.]{0,140}?exceed""")
        ),
        "The ceiling on what one side can be made to pay. Compare it to the contract value: a cap far below the potential harm shifts that risk onto you."
    ),
    Rule(
        "unlimited_liability", "Uncapped liability", "Risk", Severity.RISK,
        listOf(
            ci("""\b(?:unlimited|without\s+limit|no\s+limitation\s+on)\s+liability"""),
            ci("""\bliability\s+(?:shall\s+be\s+)?unlimited"""),
            ci("""\bnothing\s+in\s+this\s+(?:agreement|clause)\s+(?:shall\s+)?limits?\s+(?:the\s+)?liability""")
        ),
        "Liability here has no ceiling. Exposure is whatever the loss turns out to be, which is the term most likely to matter and least likely to be read."
    ),
    Rule(
        "indemnity", "Indemnity", "Risk", Severity.WATCH,
        listOf(
            ci("""\b(?:shall\s+)?indemnif(?:y|ies|ication)\s+(?:and\s+hold\s+harmless\s+)?"""),
            ci("""\bhold\s+harmless\b""")
        ),
        "A promise to cover the other side's losses, including third-party claims. Indemnities often sit outside the liability cap, so check whether this one does."
    ),
    Rule(
        "governing_law", "Governing law", "Law", Severity.INFO,
        // "the laws of" verbatim missed 5 of 8: real clauses insert "and construed
        // in accordance with", "the State of", or a jurisdiction's own phrasing.
        listOf(
            ci("""\bgoverned\s+by\b[^.]{0,90}?\blaws?\s+of\s+(?:the\s+)?(?:State\s+of\s+|Commonwealth\s+of\s+)?([A-Z][\w\s,]{2,40})"""),
            ci("""\bconstrued\s+in\s+accordance\s+with\b[^.]{0,70}?\blaws?\s+of\s+(?:the\s+)?([A-Z][\w\s,]{2,40})"""),
            // Requires a stated jurisdiction, so the section heading
            // "GOVERNING LAW AND DISPUTES" cannot satisfy it. A heading names the
            // topic; it does not state which law applies.
            ci("""\bgoverning\s+law\s*(?:is|shall\s+be|:)\s*(?:the\s+laws?\s+of\s+)?([A-Z][\w\s,]{2,40})""")
        ),
        "Which jurisdiction's law decides the meaning of these words. It changes how many of the other clauses are actually interpreted."
    ),
    Rule(
        "jurisdiction", "Forum and dispute resolution", "Law", Severity.WATCH,
        listOf(
            ci("""\b(?:exclusive\s+)?jurisdiction\s+of\s+the\s+courts?\s+of\s+([A-Z][\w\s,]{2,40})"""),
            ci("""\b(?:settled|resolved)\s+by\s+(?:binding\s+)?arbitration\s+(?:in|administered|under)\s+([\w\s,]{2,50})""")
        ),
        "Where a dispute has to be brought. A distant forum or mandatory arbitration can cost more than the dispute is worth, which is often the point."
    ),
    Rule(
        "confidentiality", "Confidentiality duration", "Restrictions", Severity.INFO,
        // Requiring a duration found 0 of 11 real contracts that have a
        // confidentiality obligation. Most impose the duty in one sentence and
        // put any duration in another.
        listOf(
            ci("""\bconfidential\w*\s+.{0,80}?(?:for\s+a\s+period\s+of\s+|survive\w*\s+for\s+)$DAYS"""),
            ci("""\bconfidentiality\s+obligations?\s+.{0,50}(?:survive|continue)\s+(?:indefinitely|in\s+perpetuity)"""),
            ci("""\b(?:shall|will|agrees?\s+to)\s+(?:hold|keep|maintain|treat)\b[^.]{0,60}?\bconfidential\b"""),
            ci("""\bConfidential\s+Information\b[^.]{0,100}?(?:not\s+disclose|shall\s+not\s+be\s+disclosed|protect)"""),
            ci("""\bnon-?disclosure\s+(?:agreement|obligations?)\b""")
        ),
        "How long secrecy obligations last. Perpetual confidentiality is an obligation nobody ever stops carrying."
    ),
    Rule(
        "non_compete", "Non-compete", "Restrictions", Severity.RISK,
        listOf(
            ci("""\bnon-?compet\w+"""),
            ci("""\bshall\s+not\s+.{0,60}\b(?:compete|engage\s+in\s+any\s+business\s+that\s+competes)""")
        ),
        "Restricts what work can be taken on afterwards. Scope, geography and duration decide whether it is enforceable, and those three are worth reading closely."
    ),
    Rule(
        "non_solicit", "Non-solicitation", "Restrictions", Severity.WATCH,
        listOf(
            ci("""\bnon-?solicit\w*"""),
            ci("""\bshall\s+not\s+.{0,50}\bsolicit\s+(?:any\s+)?(?:employee|customer|client)""")
        ),
        "Restricts approaching the other side's people or customers. Check whether it covers those who approach you first."
    ),
    Rule(
        "ip_assignment", "IP ownership", "Restrictions", Severity.WATCH,
        listOf(
            ci("""\b(?:all\s+)?(?:intellectual\s+property|IP)\s+(?:rights\s+)?(?:shall\s+)?(?:vest\s+in|be\s+owned\s+by|assigned?\s+to)\s+([\w\s]{2,40})"""),
            ci("""\bhereby\s+assigns?\s+.{0,50}\b(?:intellectual\s+property|copyright|inventions)""")
        ),
        "Who owns what gets made. Assignment clauses can reach further than the work actually paid for, so check the scope."
    ),
    Rule(
        "unilateral_amendment", "Unilateral amendment", "Risk", Severity.RISK,
        listOf(
            ci("""\b(?:may|reserves?\s+the\s+right\s+to)\s+(?:modify|amend|change)\s+(?:these\s+)?(?:terms|this\s+agreement)\s+(?:at\s+any\s+time|from\s+time\s+to\s+time)"""),
            ci("""\bcontinued\s+use\s+.{0,40}\bconstitutes?\s+acceptance""")
        ),
        "One side can rewrite the deal after you have signed it. Whatever you agreed to is only what it says today."
    ),
    Rule(
        "assignment", "Assignment restriction", "Restrictions", Severity.INFO,
        listOf(
            ci("""\b(?:shall|may|will)\s+not\s+(?:assign|transfer)\b[^.]{0,120}?without\s+(?:the\s+)?(?:prior\s+)?written\s+consent"""),
            ci("""\bneither\s+party\s+(?:shall|may)\s+assign\b"""),
            ci("""\bmay\s+assign\b[^.]{0,100}?without\s+(?:the\s+)?(?:prior\s+)?consent""")
        ),
        "Whether the contract can be handed to someone else. A one-sided right here means you could end up contracting with a party you never chose."
    ),
    Rule(
        "force_majeure", "Force majeure", "Risk", Severity.INFO,
        listOf(ci("""\bforce\s+majeure\b"""), ci("""\bacts?\s+of\s+God\b""")),
        "Excuses performance during events outside anyone's control. Whether payment obligations are excused too is the part that usually matters."
    ),
    Rule(
        "warranty_disclaimer", "Warranty disclaimer", "Risk", Severity.WATCH,
        listOf(
            ci("""\bas\s+is\b.{0,40}\bwithout\s+warrant"""),
            ci("""\bdisclaims?\s+all\s+warrant(?:ies|y)"""),
            ci("""\bno\s+warrant(?:ies|y)\s+of\s+any\s+kind""")
        ),
        "The supplier promises nothing about whether it works. If something fails, this clause is what blocks the claim."
    ),
    Rule(
        "data_protection", "Data protection", "Law", Severity.INFO,
        listOf(
            ci("""\b(?:GDPR|General\s+Data\s+Protection\s+Regulation|Digital\s+Personal\s+Data\s+Protection|DPDP)\b"""),
            ci("""\bdata\s+process(?:or|ing)\s+agreement\b""")
        ),
        "Personal-data obligations. These carry regulatory penalties that sit entirely outside the contract's own liability cap."
    )
)

// A one-sided right looks fine until you count which party holds it.
private val ONE_SIDED = listOf(
    "termination_convenience", "price_increase", "unilateral_amendment", "assignment"
)

fun detectAsymmetry(findings: List<Finding>, partyNames: List<String>): List<Finding> {
    if (partyNames.size < 2) return emptyList()
    val out = mutableListOf<Finding>()

    for (ruleId in ONE_SIDED) {
        val hits = findings.filter { it.ruleId == ruleId }
        if (hits.isEmpty()) continue

        val mentions = partyNames.map { name ->
            val first = name.split(Regex("""\s+""")).firstOrNull().orEmpty()
            if (first.length < 3) 0
            else {
                val re = Regex(Regex.escape(first), RegexOption.IGNORE_CASE)
                hits.count { re.containsMatchIn(it.quote) }
            }
        }

        if (mentions.count { it > 0 } == 1) {
            val holder = partyNames[mentions.indexOfFirst { it > 0 }]
            val first = hits.first()
            out.add(
                first.copy(
                    ruleId = "asym_$ruleId",
                    label = "One-sided: ${first.label}",
                    category = "Risk",
                    severity = Severity.RISK,
                    explanation = "Only $holder appears to hold this right in the clauses where it is granted. A right one party has and the other does not is worth confirming was intended."
                )
            )
        }
    }
    return out
}
