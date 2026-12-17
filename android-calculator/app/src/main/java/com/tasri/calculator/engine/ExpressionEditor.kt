package com.tasri.calculator.engine

/**
 * Vocabulary of tokens the UI may send via `CalculatorAction.InputToken`, plus aliases.
 *
 * Canonical forms: digits, `.`, `+ − × ÷ ^ ! % ° ( ) π e`, and the function tokens in [FUNCTION_TOKENS]
 * (each includes its opening parenthesis). `-`/`*`/`/` are normalised to `− × ÷`; `sin`, `sin(`, `sin⁻¹`,
 * `arcsin` all become `sin(`/`asin(` etc. Multi-character symbol strings such as `e^(`, `10^(` or `^2`
 * are accepted and inserted character by character.
 */
object ExpressionTokens {

    /** Function tokens, longest first (matters for backspace: `asin(` must win over `sin(`). */
    val FUNCTION_TOKENS: List<String> = listOf(
        "asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "exp(", "log(", "ln(", "${Sym.SQRT}("
    )

    private const val ALLOWED = "0123456789.+\u2212\u00D7\u00F7^!%\u00B0()\u03C0e"

    private val ALIASES: Map<String, String> = buildMap {
        fun alias(canonical: String, vararg names: String) {
            for (n in names) {
                put(n, canonical)
                put("$n(", canonical)
            }
        }
        alias("sin(", "sin")
        alias("cos(", "cos")
        alias("tan(", "tan")
        alias("asin(", "asin", "arcsin", "sin\u207B\u00B9")
        alias("acos(", "acos", "arccos", "cos\u207B\u00B9")
        alias("atan(", "atan", "arctan", "tan\u207B\u00B9")
        alias("ln(", "ln")
        alias("log(", "log", "log10")
        alias("${Sym.SQRT}(", "sqrt", "${Sym.SQRT}")
        alias("exp(", "exp")
        put("pi", "${Sym.PI}")
    }

    /** Returns the canonical token, or null if [raw] is not something the calculator understands. */
    fun canonicalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        ALIASES[trimmed.lowercase()]?.let { return it }
        val sb = StringBuilder()
        for (ch in trimmed) {
            val mapped = when (ch) {
                '-', '\u2013', '\u2014' -> Sym.MINUS
                '*', '\u00B7', '\u22C5' -> Sym.TIMES
                '/' -> Sym.DIVIDE
                else -> ch
            }
            if (ALLOWED.indexOf(mapped) < 0) return null
            sb.append(mapped)
        }
        return sb.toString()
    }

    /** What the INV toggle does to a token: sin→asin, cos→acos, tan→atan, ln→e^(, log→10^(. */
    fun applyInverse(token: String): String = when (token) {
        "sin(" -> "asin("
        "cos(" -> "acos("
        "tan(" -> "atan("
        "ln(" -> "e^("
        "log(" -> "10^("
        else -> token
    }

    /** After `=`, these continue from the result; everything else starts a fresh expression. */
    fun continuesFromResult(token: String): Boolean = token.isNotEmpty() && "+\u2212\u00D7\u00F7^!%\u00B0".indexOf(token[0]) >= 0

    /** The result text as the start of a new expression (negative results are parenthesised before ^ and !). */
    fun continuation(result: String, token: String): String {
        val needsParens = result.startsWith(Sym.MINUS) && (token[0] == '^' || token[0] == '!')
        return if (needsParens) "($result)" else result
    }
}

/**
 * Pure cursor-aware text editing with Google-Calculator-style smartness. Every function returns the new
 * text and cursor, or null when the input would be rejected (e.g. an operator at the start).
 */
object ExpressionEditor {

    data class Edit(val text: String, val cursor: Int)

    const val MAX_LENGTH = 500

    private const val OPERATORS = "+\u2212\u00D7\u00F7^"

    private fun isOperator(ch: Char) = OPERATORS.indexOf(ch) >= 0
    private fun isDigit(ch: Char) = ch in '0'..'9'

    fun insertToken(text: String, cursor: Int, token: String): Edit? {
        if (token.isEmpty() || text.length + token.length > MAX_LENGTH) return null
        val start = cursor.coerceIn(0, text.length)
        if (token in ExpressionTokens.FUNCTION_TOKENS) {
            return Edit(text.substring(0, start) + token + text.substring(start), start + token.length)
        }
        var current = Edit(text, start)
        for (ch in token) current = insertChar(current.text, current.cursor, ch) ?: return null
        return current
    }

    private fun insertChar(text: String, cursor: Int, ch: Char): Edit? {
        val before = text.substring(0, cursor)
        val after = text.substring(cursor)
        val prev = before.lastOrNull()
        fun plain() = Edit(before + ch + after, cursor + 1)

        return when {
            isDigit(ch) -> {
                // "0" followed by a digit replaces the lone zero ("05" -> "5").
                if (before.substring(numberRunStart(before)) == "0") {
                    Edit(before.dropLast(1) + ch + after, cursor)
                } else plain()
            }

            ch == '.' -> {
                val number = before.substring(numberRunStart(before)) + after.substring(0, numberRunEnd(after))
                if (number.contains('.')) return null
                val insert = if (prev != null && isDigit(prev)) "." else "0."
                Edit(before + insert + after, cursor + insert.length)
            }

            ch == Sym.MINUS -> when {
                prev == '+' -> Edit(before.dropLast(1) + ch + after, cursor)
                prev == Sym.MINUS -> null
                else -> plain()                       // unary minus after "(", "×", "^" ... or binary minus
            }

            ch == '+' || ch == Sym.TIMES || ch == Sym.DIVIDE || ch == '^' -> {
                if (prev == null || prev == '(') return null
                if (isOperator(prev)) {
                    var stripped = before
                    while (stripped.isNotEmpty() && isOperator(stripped.last())) stripped = stripped.dropLast(1)
                    if (stripped.isEmpty() || stripped.last() == '(') return null
                    Edit(stripped + ch + after, stripped.length + 1)
                } else plain()
            }

            ch == '!' || ch == '%' || ch == Sym.DEGREE -> {
                val ok = prev != null && (isDigit(prev) || prev == ')' || prev == Sym.PI || prev == 'e' ||
                    prev == '!' || prev == '%' || prev == Sym.DEGREE)
                if (ok) plain() else null
            }

            ch == ')' -> {
                val open = before.count { it == '(' } - before.count { it == ')' }
                if (open <= 0 || prev == null || prev == '(' || isOperator(prev)) null else plain()
            }

            else -> plain()                           // "(", π, e
        }
    }

    /** Deletes the character before [cursor]; a whole function token such as `sin(` goes at once. */
    fun backspace(text: String, cursor: Int): Edit {
        val c = cursor.coerceIn(0, text.length)
        if (c == 0) return Edit(text, 0)
        val before = text.substring(0, c)
        val length = ExpressionTokens.FUNCTION_TOKENS.firstOrNull { before.endsWith(it) }?.length ?: 1
        return Edit(before.dropLast(length) + text.substring(c), c - length)
    }

    private fun numberRunStart(before: String): Int {
        var i = before.length
        while (i > 0 && (isDigit(before[i - 1]) || before[i - 1] == '.')) i--
        return i
    }

    private fun numberRunEnd(after: String): Int {
        var i = 0
        while (i < after.length && (isDigit(after[i]) || after[i] == '.')) i++
        return i
    }
}
