package com.pricepulse.shared.net

/** "1.299,90 TL", "$1,299.90", "₺ 12.500" gibi metinlerden sayı çıkarır. */
object PriceParser {
    private val numberRegex =
        Regex("""\d{1,3}(?:[.,\s ]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?""")
    private val spaces = Regex("[\\s ]")
    private val tlRegex = Regex("\\b(TL|TRY)\\b", RegexOption.IGNORE_CASE)
    private val usdRegex = Regex("\\bUSD\\b", RegexOption.IGNORE_CASE)
    private val eurRegex = Regex("\\bEUR\\b", RegexOption.IGNORE_CASE)
    private val gbpRegex = Regex("\\bGBP\\b", RegexOption.IGNORE_CASE)

    fun parse(text: String): Double? {
        val m = numberRegex.find(text) ?: return null
        return normalize(m.value)
    }

    /** JSON-LD / meta gibi makine okunur değerler: "1299.90" doğrudan sayıdır. */
    fun parseMachine(text: String): Double? {
        val t = text.trim()
        t.toDoubleOrNull()?.let { if (it > 0) return it }
        return parse(t)
    }

    private fun normalize(raw: String): Double? {
        val s = raw.replace(spaces, "")
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val result = when {
            lastDot >= 0 && lastComma >= 0 ->
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.')
                else s.replace(",", "")
            lastComma >= 0 -> decide(s, ',')
            lastDot >= 0 -> decide(s, '.')
            else -> s
        }
        return result.toDoubleOrNull()?.takeIf { it > 0 }
    }

    /** Tek ayraç: sonrasında 3 hane yoksa ondalık, varsa binlik say. */
    private fun decide(s: String, sep: Char): String {
        val count = s.count { it == sep }
        val digitsAfter = s.length - s.lastIndexOf(sep) - 1
        return if (count == 1 && digitsAfter != 3) s.replace(sep, '.')
        else s.replace(sep.toString(), "")
    }

    fun detectCurrency(text: String?): String? {
        val t = text ?: return null
        return when {
            "₺" in t || tlRegex.containsMatchIn(t) -> "₺"
            "$" in t || usdRegex.containsMatchIn(t) -> "$"
            "€" in t || eurRegex.containsMatchIn(t) -> "€"
            "£" in t || gbpRegex.containsMatchIn(t) -> "£"
            else -> null
        }
    }

    fun symbolFor(code: String?): String? = when (code?.trim()?.uppercase()) {
        null, "" -> null
        "TRY", "TL" -> "₺"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> code
    }
}
