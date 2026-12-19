package com.tasri.calculator.engine

/**
 * Turns arbitrary clipboard text into a clean list of calculator tokens. Pure Kotlin, never throws.
 *
 * What it does
 *  - Drops whitespace, currency symbols (`$ € £ ¥ ৳ ₹ …`), grouping/other commas, quotes, letters it does
 *    not understand (whole words are dropped, so "Price: 5" never turns the `e` of "Price" into Euler's number)
 *    and any other junk: `1,250.50` -> `1250.50`, `৳১,২৫০` -> `1250`, `$ 12 USD` -> `12`.
 *    Commas are always treated as grouping separators (never as a decimal comma).
 *  - Converts Unicode digits (Bengali, Arabic-Indic, full-width, …) to ASCII.
 *  - Normalises operators: `* · ⋅ ∗ -> ×`, `/ ∕ -> ÷`, `- – — ‑ ‒ -> −`, `** -> ^`, `[ { -> (`, `] } -> )`,
 *    `sqrt( -> √(`, `pi / PI -> π`; function names are case-insensitive (`SIN(`, `Log10(`, `arcsin(` …).
 *  - Understands functions without parentheses when the argument is a plain number (`sin30` -> `sin(30)`,
 *    `ln 2` -> `ln(2)`), and `√9` / `sqrt 9` (kept paren-less, which the engine supports).
 *  - Recognises scientific notation after a number (`1e-5`, `2.5E10`) and emits it as `E` (engine syntax).
 *    So a pasted `2e3` is 2000, whereas a typed `2e3` is 2·e·3 (lower-case `e` is Euler's number when typed).
 *  - Picks the first usable part of multi-line or `=` text, so `2+3=5` pastes `2+3`, `x = 5+3` pastes `5+3`,
 *    and a copied history block pastes its first expression instead of gluing lines together.
 *
 * Output tokens are single characters from `0-9 . + − × ÷ ^ ! % ° ( ) π e E √`, plus the atomic function
 * tokens of [ExpressionTokens.FUNCTION_TOKENS] (`sin(`, `√(`, …), ready for [ExpressionEditor.insertToken].
 */
object PasteSanitizer {

    /** Only this many characters of the clipboard are ever looked at. */
    const val MAX_RAW_LENGTH = 2_000

    private const val MINUS = "\u2212"
    private const val TIMES = "\u00D7"
    private const val DIVIDE = "\u00F7"
    private const val PI = "\u03C0"
    private const val DEGREE = "\u00B0"
    private const val SQRT_CALL = "\u221A("
    private const val SQRT_SYMBOL = "\u221A"

    private const val MINUS_LIKE = "-\u2010\u2011\u2012\u2013\u2014\u2015\u2212\uFE63\uFF0D"
    private const val TIMES_LIKE = "\u00D7\u00B7\u22C5\u2217\u2715\u2716"
    private const val DIVIDE_LIKE = "/\u00F7\u2215\u2044"
    private const val OPEN = "([{"
    private const val CLOSE = ")]}"

    /** lower-case word -> canonical function token. */
    private val FUNCTIONS: Map<String, String> = mapOf(
        "sin" to "sin(", "cos" to "cos(", "tan" to "tan(",
        "asin" to "asin(", "arcsin" to "asin(",
        "acos" to "acos(", "arccos" to "acos(",
        "atan" to "atan(", "arctan" to "atan(",
        "ln" to "ln(", "log" to "log(", "exp" to "exp(",
        "sqrt" to SQRT_CALL
    )

    /** The cleaned expression as one string (tokens concatenated); empty if nothing usable was found. */
    fun sanitize(raw: String): String = toTokens(raw).joinToString("")

    /** The cleaned expression as tokens; empty if nothing usable was found. */
    fun toTokens(raw: String): List<String> {
        for (line in raw.take(MAX_RAW_LENGTH).split('\n', '\r')) {
            for (segment in line.split('=')) {
                val tokens = Scanner(segment).scan()
                if (tokens.any(::isOperand)) return tokens
            }
        }
        return emptyList()
    }

    private fun isOperand(token: String): Boolean =
        token == "e" || token == PI || (token.length == 1 && token[0] in '0'..'9')

    private class Scanner(private val s: String) {
        private val out = ArrayList<String>()
        private var i = 0

        fun scan(): List<String> {
            while (i < s.length) {
                val ch = s[i]
                when {
                    ch.isDigit() -> { out.add(ch.digitToInt().toString()); i++ }
                    ch == '.' -> { out.add("."); i++ }
                    ch == '+' -> { out.add("+"); i++ }
                    MINUS_LIKE.indexOf(ch) >= 0 -> { out.add(MINUS); i++ }
                    ch == '*' && s.getOrNull(i + 1) == '*' -> { out.add("^"); i += 2 }
                    ch == '*' || TIMES_LIKE.indexOf(ch) >= 0 -> { out.add(TIMES); i++ }
                    DIVIDE_LIKE.indexOf(ch) >= 0 -> { out.add(DIVIDE); i++ }
                    ch == '^' -> { out.add("^"); i++ }
                    ch == '!' -> { out.add("!"); i++ }
                    ch == '%' -> { out.add("%"); i++ }
                    ch == '\u00B0' -> { out.add(DEGREE); i++ }
                    OPEN.indexOf(ch) >= 0 -> { out.add("("); i++ }
                    CLOSE.indexOf(ch) >= 0 -> { out.add(")"); i++ }
                    ch == '\u03C0' -> { out.add(PI); i++ }
                    ch == '\u221A' -> squareRootSymbol()
                    ch.isLetter() -> word()
                    else -> i++                                  // whitespace, commas, currency, '=', unknown symbols
                }
            }
            return out
        }

        private fun skipSpaces(from: Int): Int {
            var k = from
            while (k < s.length && s[k].isWhitespace()) k++
            return k
        }

        private fun isOpen(at: Int): Boolean = at < s.length && OPEN.indexOf(s[at]) >= 0

        private fun squareRootSymbol() {
            i++
            val k = skipSpaces(i)
            if (isOpen(k)) {
                out.add(SQRT_CALL)
                i = k + 1
            } else {
                out.add(SQRT_SYMBOL)                              // "√9": the engine accepts it without parentheses
            }
        }

        private fun exponentFollows(from: Int): Boolean {
            var k = from
            if (k < s.length && (s[k] == '+' || MINUS_LIKE.indexOf(s[k]) >= 0)) k++
            return k < s.length && s[k].isDigit()
        }

        private fun word() {
            val start = i
            while (i < s.length && s[i].isLetter() && s[i] != '\u03C0') i++
            val word = s.substring(start, i)
            val lower = word.lowercase()
            val afterDigit = out.lastOrNull()?.let { it.length == 1 && it[0] in '0'..'9' } == true

            when {
                (word == "e" || word == "E") && afterDigit && exponentFollows(i) -> out.add("E")   // 1e-5, 2.5E10
                lower == "pi" -> out.add(PI)
                word == "e" -> out.add("e")
                else -> FUNCTIONS[lower]?.let { function(lower, it) }   // anything else is an unknown word: dropped whole
            }
        }

        private fun function(name: String, token: String) {
            // "log10(" means log base 10, which is what "log(" already is.
            var j = i
            if (name == "log" && s.startsWith("10", j) && isOpen(skipSpaces(j + 2))) j += 2

            val k = skipSpaces(j)
            if (isOpen(k)) {
                out.add(token)
                i = k + 1
                return
            }
            if (name == "sqrt") {
                out.add(SQRT_SYMBOL)                              // "sqrt 9" -> "√9"
                return
            }
            // No parenthesis: accept a plain number as the argument ("sin30", "ln 2"), otherwise drop the word.
            var p = k
            var signToken: String? = null
            if (p < s.length && s[p] == '+') { signToken = "+"; p++ }
            else if (p < s.length && MINUS_LIKE.indexOf(s[p]) >= 0) { signToken = MINUS; p++ }
            val numberStart = p
            while (p < s.length && (s[p].isDigit() || s[p] == '.')) p++
            if (p == numberStart) return
            out.add(token)
            signToken?.let(out::add)
            for (q in numberStart until p) out.add(if (s[q] == '.') "." else s[q].digitToInt().toString())
            out.add(")")
            i = p
        }
    }
}
