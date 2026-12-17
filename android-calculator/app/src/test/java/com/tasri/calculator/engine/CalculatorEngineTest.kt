package com.tasri.calculator.engine

import com.tasri.calculator.AngleMode
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    private val engine = CalculatorEngine()

    /** Typographic minus used in every formatted result. */
    private val m = "\u2212"

    // ---------------------------------------------------------------- helpers

    private fun success(expr: String, mode: AngleMode = AngleMode.DEG): EvalResult.Success {
        val r = engine.evaluate(expr, mode)
        assertTrue("Expected success for '$expr' ($mode) but got $r", r is EvalResult.Success)
        return r as EvalResult.Success
    }

    private fun calc(expr: String, mode: AngleMode = AngleMode.DEG): String = success(expr, mode).text

    private fun value(expr: String, mode: AngleMode = AngleMode.DEG): BigDecimal = success(expr, mode).value

    private fun errorOf(expr: String, mode: AngleMode = AngleMode.DEG): ErrorKind {
        val r = engine.evaluate(expr, mode)
        assertTrue("Expected failure for '$expr' ($mode) but got $r", r is EvalResult.Failure)
        return (r as EvalResult.Failure).kind
    }

    /** |actual - expected| < 10^-digits  (expected is a decimal string with more than [digits] places). */
    private fun assertClose(expected: String, actual: BigDecimal, digits: Int) {
        val diff = actual.subtract(BigDecimal(expected)).abs()
        assertTrue(
            "expected $expected but was ${actual.toPlainString()} (diff $diff)",
            diff < BigDecimal.ONE.movePointLeft(digits)
        )
    }

    private fun assertExact(expected: String, actual: BigDecimal) {
        assertEquals("expected $expected but was ${actual.toPlainString()}", 0, actual.compareTo(BigDecimal(expected)))
    }

    // ---------------------------------------------------------------- arithmetic, formatting

    @Test fun basicArithmetic() {
        assertEquals("5", calc("2+3"))
        assertEquals("14", calc("2+3×4"))
        assertEquals("20", calc("(2+3)×4"))
        assertEquals("3", calc("10−4−3"))
        assertEquals("5", calc("100÷10÷2"))
        assertEquals("26", calc("2×3+4×5"))
        assertEquals("16", calc("8÷2×4"))
        assertEquals("1.5", calc("3÷2"))
    }

    @Test fun asciiOperatorAliases() {
        assertEquals("6", calc("2*3"))
        assertEquals("3", calc("6/2"))
        assertEquals("2", calc("5-3"))
        assertEquals("2", calc("5\u22123"))
    }

    @Test fun noFloatingPointArtifacts() {
        assertEquals("0.3", calc("0.1+0.2"))
        assertExact("0.3", value("0.1+0.2"))
        assertEquals("0.1", calc("0.3−0.2"))
        assertEquals("1.1", calc("1.1×1"))
        assertEquals("0.07", calc("0.7×0.1"))
        assertEquals("4.35", calc("4.35×1"))
        assertEquals("1", calc("0.1×10"))
    }

    @Test fun trailingZerosAreStripped() {
        assertEquals("5", calc("2.50+2.50"))
        assertEquals("1.1", calc("1.10×1.0"))
        assertEquals("100", calc("100.000"))
        assertEquals("0", calc("0.000"))
    }

    @Test fun repeatingDecimalsAreRoundedToFifteenDigits() {
        assertEquals("0.333333333333333", calc("1÷3"))
        assertEquals("0.666666666666667", calc("2÷3"))
        assertEquals("1", calc("1÷3×3"))
    }

    @Test fun valuesCarry64SignificantDigits() {
        assertEquals(64, value("1÷3").precision())
        assertClose("0.3333333333333333333333333333333333333333333333333333333333333333", value("1÷3"), 63)
        assertClose("1.414213562373095048801688724209698078569671875376948073176679737", value("sqrt(2)"), 62)
        assertClose("3.141592653589793238462643383279502884197169399375105820974944592", value("π"), 62)
        assertClose("2.718281828459045235360287471352662497757247093699959574966967627", value("e"), 62)
        assertClose("0.6931471805599453094172321214581765680755001343602552541206800094", value("ln(2)"), 62)
        assertClose("2.302585092994045684017991454684364207601101488628772976033327900", value("ln(10)"), 62)
        assertClose("1.732050807568877293527446341505872366942805253810380628055806979", value("sqrt(3)"), 62)
    }

    @Test fun squareOfSqrtIsExactAtDisplayPrecision() {
        assertEquals("2", calc("sqrt(2)^2"))
        assertEquals("3", calc("sqrt(3)×sqrt(3)"))
    }

    @Test fun largeAndSmallNumbersUseScientificNotation() {
        assertEquals("100000000000000", calc("10^14"))
        assertEquals("1E15", calc("10^15"))
        assertEquals("1.21932631112635E17", calc("123456789×987654321"))
        assertEquals("0.000001", calc("1÷10^6"))
        assertEquals("1E${m}7", calc("1÷10^7"))
        assertEquals("1.2E${m}7", calc("0.00000012"))
        assertEquals("2.43290200817664E18", calc("20!"))
        assertEquals("1E100", calc("10^100"))
        assertEquals("2000", calc("2E3"))
    }

    @Test fun scientificNotationLiterals() {
        assertEquals("2000", calc("2E3"))
        assertEquals("0.002", calc("2E−3"))
        assertEquals("0.002", calc("2E-3"))
        assertEquals("150", calc("1.5E+2"))
        assertEquals("1E15", calc("1E15"))
        // Display strings can be fed straight back in.
        assertEquals("1.5E${m}10", calc("1.5E${m}10"))
        assertEquals("3E${m}10", calc("1.5E${m}10×2"))
    }

    @Test fun negativeResultsUseTypographicMinus() {
        assertEquals("${m}5", calc("0−5"))
        assertEquals("${m}0.5", calc("1−1.5"))
        assertEquals("${m}1.5E${m}7", calc("0−1.5E${m}7"))
    }

    @Test fun numberLiteralsAndEdgeSyntax() {
        assertEquals("0.5", calc(".5"))
        assertEquals("5", calc("5."))
        assertEquals("1.5", calc("1.5"))
        assertEquals("7", calc("+7"))
        assertEquals("5", calc("2++3"))
        assertEquals("5", calc("2−−3"))
        assertEquals("${m}6", calc("2×−3"))
    }

    // ---------------------------------------------------------------- precedence

    @Test fun unaryMinusAndExponentPrecedence() {
        assertEquals("${m}4", calc("−2^2"))
        assertEquals("4", calc("(−2)^2"))
        assertEquals("512", calc("2^3^2"))
        assertEquals("64", calc("(2^3)^2"))
        assertEquals("256", calc("2^2^3"))
        assertEquals("0.5", calc("2^−1"))
        assertEquals("${m}0.25", calc("−2^−2"))
        assertEquals("19", calc("1+2×3^2"))
        assertEquals("16", calc("2^3×2"))
        assertEquals("${m}8", calc("(−2)^3"))
        assertEquals("1", calc("−−1"))
    }

    @Test fun postfixOperatorsBindTighterThanPower() {
        assertEquals("64", calc("2^3!"))
        assertEquals("36", calc("3!^2"))
        assertEquals("${m}6", calc("−3!"))
        assertEquals("2", calc("2!!"))
        assertEquals("720", calc("3!!"))
        assertEquals("24", calc("4!"))
    }

    @Test fun percent() {
        assertEquals("0.5", calc("50%"))
        assertEquals("20", calc("200×10%"))
        assertEquals("0.25", calc("50%×50%"))
        assertEquals("200", calc("100÷50%"))
        // Right operand of + / − is relative to the left operand.
        assertEquals("220", calc("200+10%"))
        assertEquals("180", calc("200−10%"))
        assertEquals("225", calc("200+10%+5"))
        // Not a bare percentage: ordinary arithmetic.
        assertEquals("200.1", calc("200+(10%)"))
        assertEquals("5.2", calc("5+10%×2"))
        assertEquals("220", calc("200×(1+10%)"))
    }

    // ---------------------------------------------------------------- implicit multiplication

    @Test fun implicitMultiplication() {
        assertEquals("6.28318530717959", calc("2π"))
        assertEquals("14", calc("2(3+4)"))
        assertEquals("21", calc("(1+2)(3+4)"))
        assertEquals("1", calc("2sin(30)"))
        assertEquals("240", calc("5!2"))
        assertEquals("120", calc("5!"))
        assertEquals("5.43656365691809", calc("2e"))
        assertEquals("6", calc("2√(9)"))
        assertEquals("12", calc("3(2)(2)"))
        assertEquals("18", calc("(2)(3)^2"))
        assertEquals("19.7392088021787", calc("2π^2"))
        assertEquals("0.5", calc("2sin(30)cos(60)"))
        assertEquals("24", calc("2×3(4)"))
        assertEquals("1.5", calc("1÷2(3)"))          // implicit multiplication = same level as ×, left to right
        assertEquals("${m}6", calc("−2(3)"))
        assertEquals("12", calc("2^2(3)"))
        assertEquals("6.28318530717959", calc("π2"))
        assertEquals("9.86960440108936", calc("ππ"))
        assertEquals("16.3096909707543", calc("2e3"))   // lower-case e is Euler's number: 2·e·3
    }

    // ---------------------------------------------------------------- parentheses / auto-balance

    @Test fun missingClosingParenthesesAreAutoBalanced() {
        assertEquals("0.5", calc("sin(30"))
        assertEquals("3", calc("(1+2"))
        assertEquals("20", calc("((2+3)×4"))
        assertEquals("14", calc("2×(3+4"))
        assertEquals("0.0174524064372835", calc("sin(cos(0"))   // sin(1°)
        assertEquals("(1+2)", engine.autoBalance("(1+2"))
        assertEquals("sin(30))", engine.autoBalance("sin(30))"))   // never removes anything
    }

    @Test fun autoBalanceCanBeDisabled() {
        val r = engine.evaluate("(1+2", AngleMode.DEG, autoBalance = false)
        assertEquals(EvalResult.Failure(ErrorKind.SYNTAX), r)
    }

    // ---------------------------------------------------------------- trigonometry: degrees

    @Test fun exactDegreeIdentities() {
        assertExact("0.5", value("sin(30)"))
        assertExact("0", value("sin(180)"))
        assertExact("0", value("cos(90)"))
        assertExact("1", value("sin(90)"))
        assertExact("-1", value("sin(270)"))
        assertExact("1", value("cos(0)"))
        assertExact("-1", value("cos(180)"))
        assertExact("0.5", value("cos(60)"))
        assertExact("-0.5", value("cos(120)"))
        assertExact("-0.5", value("sin(210)"))
        assertExact("0.5", value("sin(150)"))
        assertExact("0", value("sin(0)"))
        assertExact("0", value("cos(270)"))
        assertExact("0", value("sin(360)"))
        assertExact("1", value("tan(45)"))
        assertExact("-1", value("tan(135)"))
        assertExact("0", value("tan(0)"))
        assertExact("0", value("tan(180)"))
    }

    @Test fun degreeAnglesAreReducedExactly() {
        assertEquals("0.5", calc("sin(390)"))
        assertEquals("0.5", calc("sin(30+360×1000)"))
        assertEquals("${m}0.5", calc("sin(−30)"))
        assertEquals("0", calc("sin(720)"))
        assertEquals("0", calc("cos(450)"))
        assertEquals("${m}1", calc("cos(−180)"))
        assertEquals("0.0174524064372835", calc("sin(1)"))
        assertEquals("2", calc("sin(45)×sqrt(2)×cos(45)×sqrt(2)×2"))
        assertEquals("0.866025403784439", calc("sin(60)"))
        assertEquals("0.707106781186548", calc("cos(45)"))
        assertEquals("0.5", calc("sin(30.000)"))
    }

    @Test fun degreeSymbolPostfix() {
        assertEquals("0.5", calc("sin(30°)"))                       // no-op in DEG
        assertEquals("30", calc("30°"))
        assertEquals("0.5", calc("sin(30°)", AngleMode.RAD))        // converted to radians in RAD
        assertEquals("0", calc("cos(90°)", AngleMode.RAD))
        assertEquals("0.523598775598299", calc("30°", AngleMode.RAD))
    }

    @Test fun tangentPolesAreDomainErrorsInDegrees() {
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(90)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(270)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(−90)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(90+360×7)"))
    }

    // ---------------------------------------------------------------- trigonometry: radians

    @Test fun exactRadianIdentities() {
        assertExact("0", value("sin(π)", AngleMode.RAD))
        assertExact("-1", value("cos(π)", AngleMode.RAD))
        assertExact("0", value("cos(π÷2)", AngleMode.RAD))
        assertExact("1", value("sin(π÷2)", AngleMode.RAD))
        assertExact("0", value("sin(2π)", AngleMode.RAD))
        assertExact("1", value("cos(2π)", AngleMode.RAD))
        assertExact("0", value("sin(0)", AngleMode.RAD))
        assertExact("0", value("sin(10π)", AngleMode.RAD))
        assertEquals("0.5", calc("sin(π÷6)", AngleMode.RAD))
        assertEquals("0.5", calc("cos(π÷3)", AngleMode.RAD))
        assertEquals("1", calc("tan(π÷4)", AngleMode.RAD))
        assertEquals("${m}1", calc("tan(3π÷4)", AngleMode.RAD))
        assertEquals("0", calc("tan(π)", AngleMode.RAD))
    }

    @Test fun radianValues() {
        assertEquals("0.841470984807897", calc("sin(1)", AngleMode.RAD))
        assertEquals("0.54030230586814", calc("cos(1)", AngleMode.RAD))
        assertEquals("1.5574077246549", calc("tan(1)", AngleMode.RAD))
        assertEquals("${m}0.988031624092862", calc("sin(30)", AngleMode.RAD))
        assertEquals("0.826879540532003", calc("sin(1000)", AngleMode.RAD))
        assertClose("0.8414709848078965066525023216302989996225630607983710656727517099", value("sin(1)", AngleMode.RAD), 62)
        assertClose("0.5403023058681397174009366074429766037323104206179222276700972553", value("cos(1)", AngleMode.RAD), 62)
    }

    @Test fun tangentPolesAreDomainErrorsInRadians() {
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(π÷2)", AngleMode.RAD))
        assertEquals(ErrorKind.DOMAIN, errorOf("tan(3π÷2)", AngleMode.RAD))
    }

    @Test fun sameExpressionDiffersByAngleMode() {
        assertEquals("0.5", calc("sin(30)", AngleMode.DEG))
        assertEquals("${m}0.988031624092862", calc("sin(30)", AngleMode.RAD))
    }

    // ---------------------------------------------------------------- inverse trigonometry

    @Test fun inverseTrigInDegrees() {
        assertEquals("30", calc("asin(0.5)"))
        assertEquals("60", calc("acos(0.5)"))
        assertEquals("45", calc("atan(1)"))
        assertEquals("90", calc("asin(1)"))
        assertEquals("0", calc("acos(1)"))
        assertEquals("90", calc("acos(0)"))
        assertEquals("180", calc("acos(−1)"))
        assertEquals("0", calc("atan(0)"))
        assertEquals("${m}30", calc("asin(−0.5)"))
        assertEquals("${m}90", calc("asin(−1)"))
        assertEquals("${m}45", calc("atan(−1)"))
        assertEquals("60", calc("atan(sqrt(3))"))
        assertEquals("30", calc("atan(1÷sqrt(3))"))
        assertEquals("89.9000423562723", calc("atan(573.2)"))
        assertEquals("0.3", calc("sin(asin(0.3))"))
        assertEquals("0.3", calc("cos(acos(0.3))"))
        assertEquals("2.5", calc("tan(atan(2.5))"))
    }

    @Test fun inverseTrigInRadians() {
        assertEquals("3.14159265358979", calc("4atan(1)", AngleMode.RAD))
        assertEquals("3.14159265358979", calc("2asin(1)", AngleMode.RAD))
        assertEquals("3.14159265358979", calc("acos(−1)", AngleMode.RAD))
        assertEquals("1.0471975511966", calc("acos(0.5)", AngleMode.RAD))
        assertEquals("0.785398163397448", calc("atan(1)", AngleMode.RAD))
        assertEquals("1.5707963267949", calc("atan(10^50)", AngleMode.RAD))
        assertEquals("0.523598775598299", calc("asin(0.5)", AngleMode.RAD))
        assertClose("3.141592653589793238462643383279502884197169399375105820974944592", value("4atan(1)", AngleMode.RAD), 62)
        assertClose("0.7853981633974483096156608458198757210492923498437764552437361480", value("atan(1)", AngleMode.RAD), 62)
    }

    @Test fun inverseTrigDomainErrors() {
        assertEquals(ErrorKind.DOMAIN, errorOf("asin(2)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("asin(1.0000001)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("acos(−2)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("acos(1.5)", AngleMode.RAD))
    }

    // ---------------------------------------------------------------- logs, exp, roots, powers

    @Test fun logarithms() {
        assertEquals("0", calc("ln(1)"))
        assertEquals("1", calc("ln(e)"))
        assertEquals("2", calc("ln(e^2)"))
        assertEquals("2.30258509299405", calc("ln(10)"))
        assertEquals("0.693147180559945", calc("ln(2)"))
        assertEquals("${m}0.693147180559945", calc("ln(0.5)"))
        assertEquals("3", calc("log(1000)"))
        assertExact("3", value("log(1000)"))
        assertExact("-3", value("log(0.001)"))
        assertExact("0", value("log(1)"))
        assertEquals("0.301029995663981", calc("log(2)"))
        assertEquals("2", calc("log(100)"))
        assertEquals("1", calc("log(10)"))
        assertEquals("0.99999999995", calc("ln(1.0000000001)×10^10"))   // ln near 1 keeps full relative precision
        assertEquals("2", calc("log10(100)"))
        assertEquals("1", calc("ln(e)", AngleMode.RAD))
    }

    @Test fun exponentials() {
        assertEquals("1", calc("e^0"))
        assertEquals("2.71828182845905", calc("e^1"))
        assertEquals("2.71828182845905", calc("exp(1)"))
        assertEquals("7.38905609893065", calc("e^2"))
        assertEquals("0.367879441171442", calc("e^−1"))
        assertEquals("100", calc("10^2"))
        assertEquals("0.001", calc("10^−3"))
        assertEquals("22026.4657948067", calc("e^10"))
        assertEquals("3", calc("ln(e^3)"))
        assertClose("2.718281828459045235360287471352662497757247093699959574966967627", value("e^1"), 62)
    }

    @Test fun squareRoots() {
        assertEquals("4", calc("sqrt(16)"))
        assertEquals("1.4142135623731", calc("sqrt(2)"))
        assertEquals("0.5", calc("sqrt(0.25)"))
        assertEquals("3", calc("√(9)"))
        assertEquals("3", calc("√9"))
        assertEquals("4.44288293815837", calc("√2π"))             // (√2)·π
        assertEquals("0", calc("sqrt(0)"))
        assertEquals("1E50", calc("sqrt(10^100)"))
        assertEquals("1E${m}50", calc("sqrt(10^${m}100)"))
        assertExact("12345678901234567890", value("sqrt(12345678901234567890^2)"))
    }

    @Test fun powers() {
        assertEquals("1024", calc("2^10"))
        assertExact("1267650600228229401496703205376", value("2^100"))
        assertEquals("1.4142135623731", calc("2^0.5"))
        assertEquals("2", calc("4^0.5"))
        assertEquals("2", calc("8^(1÷3)"))
        assertEquals("0.25", calc("2^−2"))
        assertEquals("${m}8", calc("(−2)^3"))
        assertEquals("16", calc("(−2)^4"))
        assertEquals("1", calc("0^0"))
        assertEquals("0", calc("0^5"))
        assertEquals("1", calc("7^0"))
        assertEquals("1", calc("(−7)^0"))
        assertEquals("2.75567596063108", calc("1.5^2.5"))
        assertEquals("1", calc("1^1000000"))
        assertEquals("1", calc("(−1)^1000000"))
        assertEquals("${m}1", calc("(−1)^1000001"))
        assertEquals("1E100000", calc("10^100000"))
        assertEquals("100", calc("sqrt(10)^4"))
        assertEquals("0.001", calc("10^−3"))
    }

    @Test fun factorials() {
        assertEquals("1", calc("0!"))
        assertEquals("1", calc("1!"))
        assertEquals("120", calc("5!"))
        assertEquals("3628800", calc("10!"))
        assertExact("2432902008176640000", value("20!"))
        assertExact("15511210043330985984000000", value("25!"))
        assertEquals("9.33262154439442E157", calc("100!"))
        assertEquals("120", calc("(2+3)!"))
        assertEquals("120", calc("5.0!"))
        assertEquals("4.02387260077094E2567", calc("1000!"))
    }

    // ---------------------------------------------------------------- errors

    @Test fun divisionByZero() {
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("1÷0"))
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("0÷0"))
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("5÷(3−3)"))
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("1÷0.000"))
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("0^−1"))
        assertEquals(ErrorKind.DIVISION_BY_ZERO, errorOf("1/0"))
        assertEquals("Can't divide by 0", (engine.evaluate("1÷0") as EvalResult.Failure).message)
    }

    @Test fun domainErrors() {
        assertEquals(ErrorKind.DOMAIN, errorOf("ln(0)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("ln(−1)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("log(0)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("log(−5)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("sqrt(−1)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("√(0−4)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("(−1)!"))
        assertEquals(ErrorKind.DOMAIN, errorOf("2.5!"))
        assertEquals(ErrorKind.DOMAIN, errorOf("(−8)^(1÷3)"))
        assertEquals(ErrorKind.DOMAIN, errorOf("(−2)^0.5"))
        assertEquals(ErrorKind.DOMAIN, errorOf("sin(10^40)"))
        assertEquals("Domain error", (engine.evaluate("ln(0)") as EvalResult.Failure).message)
    }

    @Test fun overflowErrors() {
        assertEquals(ErrorKind.OVERFLOW, errorOf("1001!"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("10^100001"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("10^200000"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("e^1000000"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("e^(0−1000000)"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("0.1^200000"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("9^99999999999"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("1E999999"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("(10^50000)^3"))
        assertEquals(ErrorKind.OVERFLOW, errorOf("10^50000×10^50001"))
    }

    @Test fun syntaxErrors() {
        for (bad in listOf(
            "", "   ", "+", "−", "2+", "×3", "2×÷3", "()", "(", ")", "2)", "(2))", "1.2.3", ".", "..", "abc",
            "sin", "sin()", "sin30", "2+*3", "3E", "!", "5!!!!!(", "%", "π(", "^2", "2^", "ln", "e(", "2 $ 3",
            "sqrt", "cos(", "log(()"
        )) {
            assertEquals("'$bad' should be a syntax error", ErrorKind.SYNTAX, errorOf(bad))
        }
    }

    @Test fun veryLongOrDeeplyNestedInputNeverCrashes() {
        assertEquals(ErrorKind.SYNTAX, errorOf("1+".repeat(1500) + "1"))
        val nested = "(".repeat(400) + "1" + ")".repeat(400)
        assertEquals("1", calc(nested))
        val r = engine.evaluate("(".repeat(1900) + "1")
        assertTrue(r is EvalResult.Success || r is EvalResult.Failure)
    }

    // ---------------------------------------------------------------- misc API

    @Test fun numberLiteralDetection() {
        for (s in listOf("5", "12.5", "−3", "-3", "+3", ".5", "2E3", "1.5E${m}7", " 42 ")) {
            assertTrue("'$s' is a literal", engine.isNumberLiteral(s))
        }
        for (s in listOf("", "π", "1+1", "(5)", "−−5", "5!", "2π", "sin(1)", "5%", "--", "1.2.3")) {
            assertTrue("'$s' is not a literal", !engine.isNumberLiteral(s))
        }
    }

    @Test fun displayDigitsAreConfigurable() {
        val short = CalculatorEngine(displayDigits = 6)
        assertEquals("0.333333", (short.evaluate("1÷3") as EvalResult.Success).text)
        assertEquals("3.14159", (short.evaluate("π") as EvalResult.Success).text)
        val long = CalculatorEngine(displayDigits = 40)
        assertEquals("0.3333333333333333333333333333333333333333", (long.evaluate("1÷3") as EvalResult.Success).text)
    }

    @Test fun formatHandlesRoundingCarry() {
        assertEquals("10", engine.format(BigDecimal("9.9999999999999999999")))
        assertEquals("1E15", engine.format(BigDecimal("999999999999999.9")))
        assertEquals("${m}1E15", engine.format(BigDecimal("-999999999999999.9")))
        assertEquals("0", engine.format(BigDecimal("0.0000")))
        assertEquals("0.000001", engine.format(BigDecimal("0.000001")))
        assertEquals("9.99999E${m}7", engine.format(BigDecimal("0.000000999999")))
        assertEquals("123456789012345", engine.format(BigDecimal("123456789012345")))
    }

    @Test fun resultsAreDeterministic() {
        val expr = "sin(1)+ln(7)+atan(3)+2^0.5+e^3"
        val first = value(expr, AngleMode.RAD)
        repeat(5) { assertEquals(first, value(expr, AngleMode.RAD)) }
    }

    @Test fun complexExpression() {
        assertEquals("1", calc("sin(30)^2+cos(30)^2"))
        assertEquals("1", calc("sin(1)^2+cos(1)^2", AngleMode.RAD))
        assertEquals("1", calc("e^(ln(2)+ln(3))÷6"))
        assertEquals("2", calc("log(10^2)"))
        assertEquals("10", calc("10^log(10)"))
        assertEquals("55", calc("1+2+3+4+5+6+7+8+9+10"))
        assertEquals("0.1", calc("1÷10"))
        assertEquals("15", calc("(1+2+3)×(4−2)+3"))
    }
}
