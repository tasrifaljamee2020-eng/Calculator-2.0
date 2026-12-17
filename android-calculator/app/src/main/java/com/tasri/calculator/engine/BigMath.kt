package com.tasri.calculator.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/**
 * Arbitrary-precision elementary functions built only on [BigDecimal] / [BigInteger].
 *
 * Every public function returns a value rounded to [MC] (64 significant digits). Internally the
 * transcendental functions work with ~90-100 digits so the final rounding hides all rounding noise
 * (this is why e.g. sin(30°) comes out as exactly 0.5 and ln(e) as exactly 1).
 *
 * `Double` is used in exactly two places, never for a result: as the *starting guess* of Newton /
 * Halley iterations, and to *estimate* the magnitude of a result for overflow guards.
 *
 * Only Java 8 APIs are used (no BigDecimal.sqrt / BigInteger.TWO) so it runs on Android API 26.
 */
internal object BigMath {

    val MC: MathContext = MathContext(64, RoundingMode.HALF_EVEN)

    /** Results whose decimal exponent exceeds this in magnitude are reported as out of range. */
    const val MAX_EXP10 = 100_000L

    private const val WORK_DIGITS = 90
    private const val LOCAL_DIGITS = 100
    private const val CONST_DIGITS = 140

    private val WORK = MathContext(WORK_DIGITS, RoundingMode.HALF_EVEN)
    private val LOCAL = MathContext(LOCAL_DIGITS, RoundingMode.HALF_EVEN)
    private val CONST = MathContext(CONST_DIGITS, RoundingMode.HALF_EVEN)

    private val ONE = BigDecimal.ONE
    private val ZERO = BigDecimal.ZERO
    private val TWO = BigDecimal.valueOf(2)
    private val HALF = BigDecimal("0.5")
    private val TENTH = BigDecimal("0.1")
    private val DEG_90 = BigDecimal.valueOf(90)
    private val DEG_180 = BigDecimal.valueOf(180)
    private val DEG_360 = BigDecimal.valueOf(360)

    private val EPS_LOCAL = ONE.movePointLeft(LOCAL_DIGITS + 2)
    private val SNAP = ONE.movePointLeft(50)
    private val TINY_ARG = ONE.movePointLeft(30)
    private val MAX_TRIG_ARG = ONE.movePointRight(30)
    private val EXP_LIMIT = BigDecimal.valueOf(250_000)
    private val MAX_FACTORIAL = BigDecimal.valueOf(1000)
    private val INT_POW_LIMIT = BigDecimal.valueOf(999_999_999)

    // ------------------------------------------------------------------------------------------
    // Constants
    // ------------------------------------------------------------------------------------------

    /** π to 140 digits (Machin: 16·atan(1/5) − 4·atan(1/239)). */
    val PI: BigDecimal by lazy {
        val mc = MathContext(CONST_DIGITS + 10)
        arctanInverse(5, mc).multiply(BigDecimal.valueOf(16))
            .subtract(arctanInverse(239, mc).multiply(BigDecimal.valueOf(4)))
            .round(CONST)
    }

    /** e to 140 digits (Taylor series of exp(1)). */
    val E: BigDecimal by lazy {
        val mc = MathContext(CONST_DIGITS + 10)
        val eps = ONE.movePointLeft(mc.precision + 2)
        var term = ONE
        var sum = ONE
        var n = 1L
        while (true) {
            term = term.divide(BigDecimal.valueOf(n), mc)
            if (term < eps) break
            sum = sum.add(term, mc)
            n++
        }
        sum.round(CONST)
    }

    val PI_MC: BigDecimal by lazy { PI.round(MC) }
    val E_MC: BigDecimal by lazy { E.round(MC) }

    private val HALF_PI: BigDecimal by lazy { PI.divide(TWO, CONST) }
    private val TWO_PI: BigDecimal by lazy { PI.multiply(TWO) }
    private val LN10: BigDecimal by lazy { lnW(BigDecimal.TEN) }

    private fun arctanInverse(n: Int, mc: MathContext): BigDecimal {
        val n2 = BigDecimal.valueOf(n.toLong() * n)
        val eps = ONE.movePointLeft(mc.precision + 2)
        var power = ONE.divide(BigDecimal.valueOf(n.toLong()), mc)
        var sum = power
        var k = 1L
        while (true) {
            power = power.divide(n2, mc)
            val term = power.divide(BigDecimal.valueOf(2 * k + 1), mc)
            if (term < eps) break
            sum = if (k % 2 == 1L) sum.subtract(term, mc) else sum.add(term, mc)
            k++
        }
        return sum
    }

    // ------------------------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------------------------

    private fun fail(kind: ErrorKind): Nothing = throw CalcException(kind)

    /** Throws OVERFLOW if |v| is outside 10^±[MAX_EXP10]; returns [v] otherwise. */
    fun checkRange(v: BigDecimal): BigDecimal {
        if (v.signum() != 0) {
            val e = v.precision().toLong() - v.scale() - 1
            if (e > MAX_EXP10 || e < -MAX_EXP10) fail(ErrorKind.OVERFLOW)
        }
        return v
    }

    fun isInteger(v: BigDecimal): Boolean = v.signum() == 0 || v.stripTrailingZeros().scale() <= 0

    /** Rough log10(|x|) as a Double; only used to *guard* against absurd magnitudes. */
    private fun approxLog10(xAbs: BigDecimal): Double {
        val e10 = xAbs.precision().toLong() - xAbs.scale() - 1
        val mantissa = xAbs.scaleByPowerOfTen(-e10.toInt()).toDouble()
        return e10 + Math.log10(mantissa)
    }

    // ------------------------------------------------------------------------------------------
    // sqrt
    // ------------------------------------------------------------------------------------------

    private fun sqrtIn(x: BigDecimal, mc: MathContext): BigDecimal {
        if (x.signum() == 0) return ZERO
        val e10 = x.precision().toLong() - x.scale() - 1
        val half = Math.floorDiv(e10, 2L)
        val m = x.scaleByPowerOfTen((-2 * half).toInt())          // in [1, 100)
        var g = BigDecimal(Math.sqrt(m.toDouble()))               // ~15 correct digits
        val work = MathContext(mc.precision + 5, RoundingMode.HALF_EVEN)
        val eps = ONE.movePointLeft(mc.precision + 2)
        for (i in 0 until 10) {
            val next = g.add(m.divide(g, work), work).divide(TWO, work)
            val converged = next.subtract(g).abs() <= next.multiply(eps)
            g = next
            if (converged) break
        }
        return g.scaleByPowerOfTen(half.toInt()).round(mc)
    }

    fun sqrt(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) fail(ErrorKind.DOMAIN)
        return sqrtIn(x, WORK).round(MC)
    }

    // ------------------------------------------------------------------------------------------
    // exp / ln / log10
    // ------------------------------------------------------------------------------------------

    /** exp(r) for 0 <= r < 1: argument halving (÷64) + Taylor + 6 squarings. */
    private fun expSeries(r: BigDecimal): BigDecimal {
        if (r.signum() == 0) return ONE
        val reduced = r.divide(BigDecimal.valueOf(64), LOCAL)
        var term = ONE
        var sum = ONE
        var n = 1L
        while (n < 400) {
            term = term.multiply(reduced, LOCAL).divide(BigDecimal.valueOf(n), LOCAL)
            if (term < EPS_LOCAL) break
            sum = sum.add(term, LOCAL)
            n++
        }
        repeat(6) { sum = sum.multiply(sum, LOCAL) }
        return sum
    }

    private fun expW(x: BigDecimal): BigDecimal {
        val s = x.signum()
        if (s == 0) return ONE
        if (s < 0) return ONE.divide(expW(x.negate()), WORK)
        if (x > EXP_LIMIT) fail(ErrorKind.OVERFLOW)
        val whole = x.setScale(0, RoundingMode.FLOOR)
        var result = expSeries(x.subtract(whole))
        val n = whole.intValueExact()
        if (n > 0) result = result.multiply(E.pow(n, LOCAL), LOCAL)
        return result.round(WORK)
    }

    fun exp(x: BigDecimal): BigDecimal = expW(x).round(MC)

    private fun lnNearOne(x: BigDecimal): BigDecimal {
        // ln(x) = 2·atanh(z), z = (x-1)/(x+1); no cancellation for x close to 1.
        val z = x.subtract(ONE).divide(x.add(ONE), LOCAL)
        val z2 = z.multiply(z, LOCAL)
        var power = z
        var sum = z
        var k = 1L
        while (k < 400) {
            power = power.multiply(z2, LOCAL)
            val term = power.divide(BigDecimal.valueOf(2 * k + 1), LOCAL)
            if (term.abs() < EPS_LOCAL) break
            sum = sum.add(term, LOCAL)
            k++
        }
        return sum.multiply(TWO, LOCAL)
    }

    /** ln(x) for x > 0 at working precision. Halley iteration on exp(y) = x. */
    private fun lnW(x: BigDecimal): BigDecimal {
        if (x.compareTo(ONE) == 0) return ZERO
        if (x.subtract(ONE).abs() < TENTH) return lnNearOne(x).round(WORK)
        val e10 = x.precision().toLong() - x.scale() - 1
        val mantissa = x.scaleByPowerOfTen(-e10.toInt()).toDouble()
        var y = BigDecimal(Math.log(mantissa) + e10 * Math.log(10.0))
        val tol = ONE.movePointLeft(WORK_DIGITS - 4)
        for (i in 0 until 12) {
            val ey = expW(y)
            val delta = TWO.multiply(x.subtract(ey)).divide(x.add(ey), LOCAL)
            y = y.add(delta, LOCAL)
            if (delta.abs() <= tol.multiply(y.abs().max(ONE))) break
        }
        return y.round(WORK)
    }

    fun ln(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) fail(ErrorKind.DOMAIN)
        return lnW(x).round(MC)
    }

    fun log10(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) fail(ErrorKind.DOMAIN)
        val stripped = x.stripTrailingZeros()
        if (stripped.unscaledValue() == BigInteger.ONE) {
            return BigDecimal.valueOf(-stripped.scale().toLong())   // exact powers of ten
        }
        return lnW(x).divide(LN10, WORK).round(MC)
    }

    // ------------------------------------------------------------------------------------------
    // pow and factorial
    // ------------------------------------------------------------------------------------------

    fun pow(x: BigDecimal, y: BigDecimal): BigDecimal {
        if (y.signum() == 0) return ONE
        if (x.signum() == 0) {
            if (y.signum() > 0) return ZERO
            fail(ErrorKind.DIVISION_BY_ZERO)
        }
        val yIsInt = isInteger(y)
        if (x.signum() < 0 && !yIsInt) fail(ErrorKind.DOMAIN)
        val negativeResult = x.signum() < 0 && yIsInt && y.toBigIntegerExact().testBit(0)
        val xAbs = x.abs()

        val magnitude: BigDecimal = if (xAbs.compareTo(ONE) == 0) {
            ONE
        } else {
            val predicted = y.toDouble() * approxLog10(xAbs)
            if (predicted.isNaN() || Math.abs(predicted) > MAX_EXP10) fail(ErrorKind.OVERFLOW)
            if (yIsInt && y.abs() <= INT_POW_LIMIT) {
                xAbs.pow(y.toInt(), MC)                       // exact integer powers, negative n allowed
            } else {
                expW(y.multiply(lnW(xAbs), LOCAL)).round(MC)
            }
        }
        return if (negativeResult) magnitude.negate() else magnitude
    }

    fun factorial(n: BigDecimal): BigDecimal {
        if (n.signum() < 0 || !isInteger(n)) fail(ErrorKind.DOMAIN)
        if (n > MAX_FACTORIAL) fail(ErrorKind.OVERFLOW)
        var acc = BigInteger.ONE
        for (i in 2..n.toInt()) acc = acc.multiply(BigInteger.valueOf(i.toLong()))
        return BigDecimal(acc).round(MC)
    }

    // ------------------------------------------------------------------------------------------
    // Trigonometry (radians core)
    // ------------------------------------------------------------------------------------------

    private fun reduceToPiRange(x: BigDecimal): BigDecimal {
        if (x.abs() <= PI) return x
        val k = x.divide(TWO_PI, CONST).setScale(0, RoundingMode.HALF_EVEN)
        return x.subtract(k.multiply(TWO_PI))
    }

    private fun sinSeries(r: BigDecimal): BigDecimal {
        if (r.signum() == 0) return ZERO
        val r2 = r.multiply(r, LOCAL)
        var term = r
        var sum = r
        var k = 1L
        while (k < 300) {
            term = term.multiply(r2, LOCAL)
                .divide(BigDecimal.valueOf((2 * k) * (2 * k + 1)), LOCAL)
                .negate()
            if (term.abs() < EPS_LOCAL) break
            sum = sum.add(term, LOCAL)
            k++
        }
        return sum
    }

    private fun sinRaw(x: BigDecimal): BigDecimal {
        if (x.abs() > MAX_TRIG_ARG) fail(ErrorKind.DOMAIN)
        return sinSeries(reduceToPiRange(x)).round(WORK)
    }

    /** Values that are zero only because π is finite are snapped to an exact zero. */
    private fun snap(result: BigDecimal, x: BigDecimal): BigDecimal =
        if (result.abs() < SNAP && x.abs() >= TINY_ARG) ZERO else result

    private fun sinRadW(x: BigDecimal) = snap(sinRaw(x), x)
    private fun cosRadW(x: BigDecimal) = snap(sinRaw(x.add(HALF_PI)), x)

    private fun tanRadW(x: BigDecimal): BigDecimal {
        val c = cosRadW(x)
        if (c.signum() == 0) fail(ErrorKind.DOMAIN)
        return sinRadW(x).divide(c, WORK)
    }

    fun sinRad(x: BigDecimal): BigDecimal = sinRadW(x).round(MC)
    fun cosRad(x: BigDecimal): BigDecimal = cosRadW(x).round(MC)
    fun tanRad(x: BigDecimal): BigDecimal = tanRadW(x).round(MC)

    // ------------------------------------------------------------------------------------------
    // Trigonometry (degrees): exact reduction mod 360 plus an exact table for the classic angles
    // ------------------------------------------------------------------------------------------

    private fun sinDegW(d: BigDecimal): BigDecimal {
        if (d.abs() > MAX_TRIG_ARG) fail(ErrorKind.DOMAIN)
        var m = d.remainder(DEG_360)
        if (m.signum() < 0) m = m.add(DEG_360)
        fun at(deg: Long) = m.compareTo(BigDecimal.valueOf(deg)) == 0
        return when {
            m.signum() == 0 || at(180) -> ZERO
            at(90) -> ONE
            at(270) -> ONE.negate()
            at(30) || at(150) -> HALF
            at(210) || at(330) -> HALF.negate()
            else -> sinRaw(m.multiply(PI).divide(DEG_180, CONST))
        }
    }

    private fun cosDegW(d: BigDecimal) = sinDegW(d.add(DEG_90))

    private fun tanDegW(d: BigDecimal): BigDecimal {
        val c = cosDegW(d)
        if (c.signum() == 0) fail(ErrorKind.DOMAIN)
        return sinDegW(d).divide(c, WORK)
    }

    fun sinDeg(d: BigDecimal): BigDecimal = sinDegW(d).round(MC)
    fun cosDeg(d: BigDecimal): BigDecimal = cosDegW(d).round(MC)
    fun tanDeg(d: BigDecimal): BigDecimal = tanDegW(d).round(MC)

    // ------------------------------------------------------------------------------------------
    // Inverse trigonometry
    // ------------------------------------------------------------------------------------------

    private fun atanSeries(a: BigDecimal): BigDecimal {   // 0 < a < 0.1
        val a2 = a.multiply(a, LOCAL)
        var power = a
        var sum = a
        var k = 1L
        while (k < 400) {
            power = power.multiply(a2, LOCAL)
            val term = power.divide(BigDecimal.valueOf(2 * k + 1), LOCAL)
            if (term < EPS_LOCAL) break
            sum = if (k % 2 == 1L) sum.subtract(term, LOCAL) else sum.add(term, LOCAL)
            k++
        }
        return sum
    }

    private fun atanRadW(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return ZERO
        val negative = x.signum() < 0
        var a = x.abs()
        val result: BigDecimal
        if (a.compareTo(ONE) == 0) {
            result = PI.divide(BigDecimal.valueOf(4), CONST)
        } else {
            val invert = a > ONE
            if (invert) a = ONE.divide(a, LOCAL)
            var doublings = 0
            while (a > TENTH) {                                // atan(a) = 2·atan(a / (1 + sqrt(1 + a²)))
                a = a.divide(ONE.add(sqrtIn(ONE.add(a.multiply(a, LOCAL)), LOCAL)), LOCAL)
                doublings++
            }
            var r = atanSeries(a).multiply(BigDecimal.valueOf(1L shl doublings), LOCAL)
            if (invert) r = HALF_PI.subtract(r)
            result = r
        }
        return (if (negative) result.negate() else result).round(WORK)
    }

    private fun asinRadW(x: BigDecimal): BigDecimal {
        if (x.abs() > ONE) fail(ErrorKind.DOMAIN)
        if (x.signum() == 0) return ZERO
        val root = sqrtIn(ONE.subtract(x.multiply(x)), LOCAL)  // exact x² then exact subtraction
        return TWO.multiply(atanRadW(x.divide(ONE.add(root), LOCAL))).round(WORK)
    }

    private fun acosRadW(x: BigDecimal): BigDecimal {
        if (x.abs() > ONE) fail(ErrorKind.DOMAIN)
        if (x.compareTo(ONE) == 0) return ZERO
        if (x.compareTo(ONE.negate()) == 0) return PI.round(WORK)
        val ratio = ONE.subtract(x).divide(ONE.add(x), LOCAL)
        return TWO.multiply(atanRadW(sqrtIn(ratio, LOCAL))).round(WORK)
    }

    private fun toDegrees(rad: BigDecimal): BigDecimal = rad.multiply(DEG_180).divide(PI, WORK)

    fun asin(x: BigDecimal, degrees: Boolean): BigDecimal =
        (if (degrees) toDegrees(asinRadW(x)) else asinRadW(x)).round(MC)

    fun acos(x: BigDecimal, degrees: Boolean): BigDecimal =
        (if (degrees) toDegrees(acosRadW(x)) else acosRadW(x)).round(MC)

    fun atan(x: BigDecimal, degrees: Boolean): BigDecimal =
        (if (degrees) toDegrees(atanRadW(x)) else atanRadW(x)).round(MC)
}
