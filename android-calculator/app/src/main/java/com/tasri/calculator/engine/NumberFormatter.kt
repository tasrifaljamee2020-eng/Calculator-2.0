package com.tasri.calculator.engine

import com.tasri.calculator.NumberGrouping

/**
 * Display-only digit grouping. The text the engine and the editor work with is never changed: these functions
 * turn it into what is *shown* and translate cursor positions between the two. Pure Kotlin, no allocation beyond
 * the output string and two small index arrays.
 *
 * Rules
 *  - Only the integer part of a number is grouped, and only if it has 4+ digits: `1234567.891` -> `1,234,567.891`.
 *  - Decimals are never touched (`0.123456`, `.5`), nor is a scientific exponent (`1.2E10`, `5E−3`, `12345E5` ->
 *    `12,345E5`): the exponent digits stay verbatim.
 *  - Everything that is not a number (operators, parentheses, function names, π, e, a minus sign) is copied as is.
 *  - Patterns: [NumberGrouping.INTERNATIONAL] `1,234,567`; [NumberGrouping.LAKH_CRORE] `12,34,567` (3 then 2s);
 *    [NumberGrouping.SPACE] `1 234 567` with a no-break space so a number never wraps in the middle.
 *  - [NumberGrouping.NONE] returns the text unchanged.
 *
 * Cursor mapping (raw = the real expression, formatted = what is displayed):
 *  - [rawIndexToFormatted] puts the caret *after* a separator, right in front of the digit it precedes.
 *  - [formattedIndexToRaw] maps both sides of a separator to the same raw gap.
 *  - So `formattedIndexToRaw(rawIndexToFormatted(r)) == r` for every `r`; the opposite direction can differ by one
 *    when the caret was *before* a separator.
 *  - Out-of-range indices are clamped.
 */
const val SPACE_GROUP_SEPARATOR = '\u00A0'

/** The separator character for [grouping], or null for [NumberGrouping.NONE]. */
fun groupingSeparator(grouping: NumberGrouping): Char? = when (grouping) {
    NumberGrouping.NONE -> null
    NumberGrouping.INTERNATIONAL, NumberGrouping.LAKH_CRORE -> ','
    NumberGrouping.SPACE -> SPACE_GROUP_SEPARATOR
}

/** [expr] (any expression, including a lone number or a result such as `−1250000.5` or `1.5E−7`) ready to display. */
fun formatExpressionForDisplay(expr: String, grouping: NumberGrouping): String =
    if (grouping == NumberGrouping.NONE) expr else layoutForDisplay(expr, grouping).text

/** A single number (a result, a history entry) ready to display; same rules as [formatExpressionForDisplay]. */
fun formatNumberForDisplay(num: String, grouping: NumberGrouping): String =
    formatExpressionForDisplay(num, grouping)

/** Where the caret at [rawCursor] in [rawExpr] sits in `formatExpressionForDisplay(rawExpr, grouping)`. */
fun rawIndexToFormatted(rawExpr: String, rawCursor: Int, grouping: NumberGrouping): Int {
    val clamped = rawCursor.coerceIn(0, rawExpr.length)
    if (grouping == NumberGrouping.NONE) return clamped
    return layoutForDisplay(rawExpr, grouping).rawToFormatted[clamped]
}

/** The caret index in [rawExpr] for a caret at [formattedCursor] in `formatExpressionForDisplay(rawExpr, grouping)`. */
fun formattedIndexToRaw(rawExpr: String, formattedCursor: Int, grouping: NumberGrouping): Int {
    if (grouping == NumberGrouping.NONE) return formattedCursor.coerceIn(0, rawExpr.length)
    val layout = layoutForDisplay(rawExpr, grouping)
    return layout.formattedToRaw[formattedCursor.coerceIn(0, layout.text.length)]
}

// ==============================================================================================

private class DisplayLayout(val text: String, val rawToFormatted: IntArray, val formattedToRaw: IntArray)

private fun isDigit(ch: Char) = ch in '0'..'9'

/** True if a separator belongs in front of a digit that has [remaining] digits (itself included) left in its run. */
private fun separatorBefore(remaining: Int, grouping: NumberGrouping): Boolean = when (grouping) {
    NumberGrouping.LAKH_CRORE -> remaining >= 3 && (remaining - 3) % 2 == 0
    else -> remaining % 3 == 0
}

private fun layoutForDisplay(raw: String, grouping: NumberGrouping): DisplayLayout {
    val separator = groupingSeparator(grouping)
    val n = raw.length
    val out = StringBuilder(n + n / 2 + 1)
    val rawToFormatted = IntArray(n + 1)
    val isSeparator = BooleanArray(2 * n + 2)

    fun copyVerbatim(from: Int, to: Int) {
        for (k in from until to) {
            rawToFormatted[k] = out.length
            out.append(raw[k])
        }
    }

    fun digitRunEnd(from: Int): Int {
        var k = from
        while (k < n && isDigit(raw[k])) k++
        return k
    }

    /** Copies `E`, an optional sign and the exponent digits, if (and only if) they really form an exponent. */
    fun copyExponent(from: Int): Int {
        if (from >= n || raw[from] != 'E') return from
        var k = from + 1
        if (k < n && (raw[k] == '+' || raw[k] == '-' || raw[k] == '\u2212')) k++
        if (k >= n || !isDigit(raw[k])) return from
        val end = digitRunEnd(k)
        copyVerbatim(from, end)
        return end
    }

    var i = 0
    while (i < n) {
        val ch = raw[i]
        if (isDigit(ch)) {
            val intEnd = digitRunEnd(i)
            val length = intEnd - i
            for (k in 0 until length) {
                if (separator != null && length >= 4 && k > 0 && separatorBefore(length - k, grouping)) {
                    isSeparator[out.length] = true
                    out.append(separator)
                }
                rawToFormatted[i + k] = out.length
                out.append(raw[i + k])
            }
            var next = intEnd
            if (next < n && raw[next] == '.') {
                val fractionEnd = digitRunEnd(next + 1)
                copyVerbatim(next, fractionEnd)
                next = fractionEnd
            }
            i = copyExponent(next)
        } else if (ch == '.' && i + 1 < n && isDigit(raw[i + 1])) {
            val fractionEnd = digitRunEnd(i + 1)           // ".5": no integer part, nothing to group
            copyVerbatim(i, fractionEnd)
            i = copyExponent(fractionEnd)
        } else {
            copyVerbatim(i, i + 1)
            i++
        }
    }
    rawToFormatted[n] = out.length

    val text = out.toString()
    val formattedToRaw = IntArray(text.length + 1)
    var separatorsSoFar = 0
    for (f in 0..text.length) {
        formattedToRaw[f] = f - separatorsSoFar
        if (f < text.length && isSeparator[f]) separatorsSoFar++
    }
    return DisplayLayout(text, rawToFormatted, formattedToRaw)
}
