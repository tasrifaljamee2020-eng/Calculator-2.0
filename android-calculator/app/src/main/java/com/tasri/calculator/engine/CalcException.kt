package com.tasri.calculator.engine

/** Categories of failure the engine can report. [message] is user-presentable. */
enum class ErrorKind(val message: String) {
    SYNTAX("Format error"),
    DOMAIN("Domain error"),
    DIVISION_BY_ZERO("Can't divide by 0"),
    OVERFLOW("Value out of range")
}

/** Internal control-flow exception; never escapes [CalculatorEngine.evaluate]. */
class CalcException(val kind: ErrorKind) : RuntimeException(kind.message)

/** Single place for the non-ASCII symbols, written as escapes so file encoding can never matter. */
object Sym {
    const val MINUS = '\u2212'   // −
    const val TIMES = '\u00D7'   // ×
    const val DIVIDE = '\u00F7'  // ÷
    const val PI = '\u03C0'      // π
    const val DEGREE = '\u00B0'  // °
    const val SQRT = '\u221A'    // √
}
