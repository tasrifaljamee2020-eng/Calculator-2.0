package com.tasri.calculator.engine

import com.tasri.calculator.AngleMode
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Outcome of [CalculatorEngine.evaluate]. */
sealed interface EvalResult {
    /** [value] is the full 64-digit result; [text] is the display string. */
    data class Success(val value: BigDecimal, val text: String) : EvalResult

    data class Failure(val kind: ErrorKind) : EvalResult {
        val message: String get() = kind.message
    }
}

/**
 * Arbitrary-precision expression evaluator (recursive descent, BigDecimal, 64 significant digits).
 *
 * Grammar, loosest to tightest:
 * ```
 * additive       := multiplicative (('+' | '−') multiplicative)*
 * multiplicative := unary (('×' | '÷' | <implicit>) unary)*     implicit = next token starts a primary
 * unary          := ('−' | '+') unary | power
 * power          := postfix ('^' unary)?                         right-associative: 2^3^2 = 2^(3^2)
 * postfix        := primary ('!' | '%' | '°')*
 * primary        := number | π | e | '(' additive ')' | function '(' additive ')' | '√' postfix
 * ```
 * Consequences: −2^2 = −4, (−2)^2 = 4, 2^−2 = 0.25, −3! = −6, 5!2 = 240, 2π, 2(3+4), 2sin(30).
 *
 * Syntax accepted: `+ − - × * ÷ / ^ ! % ° ( ) π pi e`, functions `sin cos tan asin acos atan ln log
 * sqrt √ exp` (always followed by `(`, except `√`), numbers like `1.5`, `.5`, `2E3`, `2E−3`.
 * Lower-case `e` is Euler's number; upper-case `E` is only the exponent marker of a number.
 *
 * `%` is "÷100", except as the right operand of `+`/`−`, where it is relative to the left operand
 * (200+10% = 220, 200−10% = 180), like Google Calculator.
 * `°` marks degrees: a no-op in DEG mode, a conversion to radians in RAD mode.
 */
class CalculatorEngine(private val displayDigits: Int = DEFAULT_DISPLAY_DIGITS) {

    init {
        require(displayDigits in 1..BigMath.MC.precision) { "displayDigits out of range" }
    }

    /**
     * Evaluates [expression]. With [autoBalance] missing closing parentheses are appended first.
     * Never throws for bad input: failures are returned as [EvalResult.Failure].
     */
    fun evaluate(
        expression: String,
        angleMode: AngleMode = AngleMode.DEG,
        autoBalance: Boolean = true
    ): EvalResult = try {
        if (expression.length > MAX_INPUT_LENGTH) throw CalcException(ErrorKind.SYNTAX)
        val source = if (autoBalance) autoBalance(expression) else expression
        val tree = Parser(Lexer(source).tokenize()).parse()
        val value = Evaluator(angleMode).evaluate(tree).round(BigMath.MC).stripTrailingZeros()
        EvalResult.Success(value, format(value))
    } catch (e: CalcException) {
        EvalResult.Failure(e.kind)
    } catch (e: ArithmeticException) {
        EvalResult.Failure(ErrorKind.OVERFLOW)
    } catch (e: StackOverflowError) {
        EvalResult.Failure(ErrorKind.SYNTAX)
    } catch (e: RuntimeException) {
        EvalResult.Failure(ErrorKind.SYNTAX)
    }

    /** Appends the closing parentheses that [expression] is missing (never removes anything). */
    fun autoBalance(expression: String): String {
        var open = 0
        for (ch in expression) {
            if (ch == '(') open++ else if (ch == ')' && open > 0) open--
        }
        return if (open > 0) expression + ")".repeat(open) else expression
    }

    /** True if the expression is just a number, optionally signed (`12`, `-3.5`, `2E3`). */
    fun isNumberLiteral(expression: String): Boolean = try {
        val t = Lexer(expression).tokenize()
        (t.size == 2 && t[0].type == TokenType.NUMBER) ||
            (t.size == 3 && (t[0].type == TokenType.MINUS || t[0].type == TokenType.PLUS) &&
                t[1].type == TokenType.NUMBER)
    } catch (e: CalcException) {
        false
    }

    /**
     * Display format: [displayDigits] significant digits, no trailing zeros, no float artifacts,
     * scientific notation (`1.5E−7`, `1E15`) below 1E−6 and from 1E15 upwards, U+2212 minus sign.
     */
    fun format(value: BigDecimal): String {
        if (value.signum() == 0) return "0"
        val rounded = value.round(MathContext(displayDigits, RoundingMode.HALF_UP)).stripTrailingZeros()
        val abs = rounded.abs()
        val exponent = abs.precision().toLong() - abs.scale() - 1
        val body = if (exponent >= SCI_UPPER || exponent < SCI_LOWER) {
            val digits = abs.unscaledValue().toString()
            val mantissa = if (digits.length > 1) "${digits[0]}.${digits.substring(1)}" else digits
            val exp = if (exponent < 0) "${Sym.MINUS}${-exponent}" else exponent.toString()
            "${mantissa}E$exp"
        } else {
            abs.toPlainString()
        }
        return if (rounded.signum() < 0) "${Sym.MINUS}$body" else body
    }

    companion object {
        const val DEFAULT_DISPLAY_DIGITS = 15
        private const val MAX_INPUT_LENGTH = 2000
        private const val SCI_UPPER = 15L
        private const val SCI_LOWER = -6L
    }
}

// ==============================================================================================
// Lexer
// ==============================================================================================

internal enum class TokenType {
    NUMBER, PLUS, MINUS, TIMES, DIVIDE, POWER, FACTORIAL, PERCENT, DEGREE,
    LPAREN, RPAREN, PI, EULER, FUNCTION, END
}

internal enum class Fn { SIN, COS, TAN, ASIN, ACOS, ATAN, LN, LOG, SQRT, EXP }

internal class Token(val type: TokenType, val number: BigDecimal? = null, val fn: Fn? = null)

internal class Lexer(private val source: String) {

    fun tokenize(): List<Token> {
        val tokens = ArrayList<Token>()
        var i = 0
        while (i < source.length) {
            val ch = source[i]
            if (ch.isWhitespace()) {
                i++
            } else if (ch in '0'..'9' || ch == '.') {
                i = number(i, tokens)
            } else if (ch == Sym.SQRT) {
                tokens.add(Token(TokenType.FUNCTION, fn = Fn.SQRT))
                i++
            } else if (SIMPLE.containsKey(ch)) {
                tokens.add(Token(SIMPLE.getValue(ch)))
                i++
            } else if (ch.isLetter()) {
                i = word(i, tokens)
            } else {
                throw CalcException(ErrorKind.SYNTAX)
            }
        }
        tokens.add(Token(TokenType.END))
        return tokens
    }

    private fun number(start: Int, out: MutableList<Token>): Int {
        var j = start
        var dots = 0
        var digits = 0
        while (j < source.length && (source[j] in '0'..'9' || source[j] == '.')) {
            if (source[j] == '.') dots++ else digits++
            j++
        }
        if (digits == 0 || dots > 1) throw CalcException(ErrorKind.SYNTAX)
        var value = BigDecimal(source.substring(start, j))

        // Optional exponent: E, E5, E+5, E-5, E−5 (only if digits follow, so a stray E stays an error).
        if (j < source.length && source[j] == 'E') {
            var k = j + 1
            var negative = false
            if (k < source.length && (source[k] == '+' || source[k] == '-' || source[k] == Sym.MINUS)) {
                negative = source[k] != '+'
                k++
            }
            val digitsStart = k
            while (k < source.length && source[k] in '0'..'9') k++
            if (k > digitsStart) {
                if (k - digitsStart > 7) throw CalcException(ErrorKind.OVERFLOW)
                val exp = source.substring(digitsStart, k).toInt()
                value = value.scaleByPowerOfTen(if (negative) -exp else exp)
                j = k
            }
        }
        out.add(Token(TokenType.NUMBER, number = value))
        return j
    }

    private fun word(start: Int, out: MutableList<Token>): Int {
        for ((name, fn) in FUNCTION_NAMES) {
            if (source.startsWith(name, start)) {
                out.add(Token(TokenType.FUNCTION, fn = fn))
                return start + name.length
            }
        }
        if (source.startsWith("pi", start)) {
            out.add(Token(TokenType.PI))
            return start + 2
        }
        if (source[start] == 'e') {
            out.add(Token(TokenType.EULER))
            return start + 1
        }
        throw CalcException(ErrorKind.SYNTAX)
    }

    private companion object {
        val SIMPLE: Map<Char, TokenType> = mapOf(
            '+' to TokenType.PLUS,
            '-' to TokenType.MINUS, Sym.MINUS to TokenType.MINUS, '\u2013' to TokenType.MINUS,
            Sym.TIMES to TokenType.TIMES, '*' to TokenType.TIMES, '\u00B7' to TokenType.TIMES,
            Sym.DIVIDE to TokenType.DIVIDE, '/' to TokenType.DIVIDE,
            '^' to TokenType.POWER,
            '!' to TokenType.FACTORIAL,
            '%' to TokenType.PERCENT,
            Sym.DEGREE to TokenType.DEGREE,
            '(' to TokenType.LPAREN,
            ')' to TokenType.RPAREN,
            Sym.PI to TokenType.PI
        )

        /** Longest names first so "asin" is never read as "a" + "sin". */
        val FUNCTION_NAMES: List<Pair<String, Fn>> = listOf(
            "arcsin" to Fn.ASIN, "arccos" to Fn.ACOS, "arctan" to Fn.ATAN,
            "log10" to Fn.LOG, "asin" to Fn.ASIN, "acos" to Fn.ACOS, "atan" to Fn.ATAN,
            "sqrt" to Fn.SQRT, "sin" to Fn.SIN, "cos" to Fn.COS, "tan" to Fn.TAN,
            "exp" to Fn.EXP, "log" to Fn.LOG, "ln" to Fn.LN
        ).sortedByDescending { it.first.length }
    }
}

// ==============================================================================================
// AST + Parser
// ==============================================================================================

internal sealed interface Node
internal class Num(val value: BigDecimal) : Node
internal class Const(val isPi: Boolean) : Node
internal class Group(val child: Node) : Node
internal class Neg(val child: Node) : Node
internal class Binary(val op: Op, val left: Node, val right: Node) : Node
internal class Postfix(val op: PostfixOp, val child: Node) : Node
internal class Call(val fn: Fn, val arg: Node) : Node

internal enum class Op { ADD, SUB, MUL, DIV, POW }
internal enum class PostfixOp { FACTORIAL, PERCENT, DEGREE }

internal class Parser(private val tokens: List<Token>) {
    private var pos = 0

    private fun peek(): Token = tokens[pos]
    private fun advance(): Token = tokens[pos++]
    private fun syntaxError(): Nothing = throw CalcException(ErrorKind.SYNTAX)
    private fun expect(type: TokenType) {
        if (peek().type != type) syntaxError()
        pos++
    }

    fun parse(): Node {
        val node = additive()
        if (peek().type != TokenType.END) syntaxError()
        return node
    }

    private fun additive(): Node {
        var left = multiplicative()
        while (true) {
            val op = when (peek().type) {
                TokenType.PLUS -> Op.ADD
                TokenType.MINUS -> Op.SUB
                else -> return left
            }
            advance()
            left = Binary(op, left, multiplicative())
        }
    }

    private fun multiplicative(): Node {
        var left = unary()
        while (true) {
            when (peek().type) {
                TokenType.TIMES -> { advance(); left = Binary(Op.MUL, left, unary()) }
                TokenType.DIVIDE -> { advance(); left = Binary(Op.DIV, left, unary()) }
                // Implicit multiplication: the next token begins a new primary.
                TokenType.NUMBER, TokenType.LPAREN, TokenType.PI, TokenType.EULER, TokenType.FUNCTION ->
                    left = Binary(Op.MUL, left, unary())
                else -> return left
            }
        }
    }

    private fun unary(): Node = when (peek().type) {
        TokenType.MINUS -> { advance(); Neg(unary()) }
        TokenType.PLUS -> { advance(); unary() }
        else -> power()
    }

    private fun power(): Node {
        val base = postfix()
        if (peek().type == TokenType.POWER) {
            advance()
            return Binary(Op.POW, base, unary())      // exponent may carry a sign; recursion = right-assoc
        }
        return base
    }

    private fun postfix(): Node {
        var node = primary()
        while (true) {
            node = when (peek().type) {
                TokenType.FACTORIAL -> Postfix(PostfixOp.FACTORIAL, node)
                TokenType.PERCENT -> Postfix(PostfixOp.PERCENT, node)
                TokenType.DEGREE -> Postfix(PostfixOp.DEGREE, node)
                else -> return node
            }
            advance()
        }
    }

    private fun primary(): Node {
        val token = advance()
        return when (token.type) {
            TokenType.NUMBER -> Num(token.number!!)
            TokenType.PI -> Const(true)
            TokenType.EULER -> Const(false)
            TokenType.LPAREN -> {
                val inner = additive()
                expect(TokenType.RPAREN)
                Group(inner)
            }
            TokenType.FUNCTION -> {
                val fn = token.fn!!
                if (peek().type == TokenType.LPAREN) {
                    advance()
                    val arg = additive()
                    expect(TokenType.RPAREN)
                    Call(fn, arg)
                } else if (fn == Fn.SQRT) {
                    Call(fn, postfix())               // "√9", "√2π" = (√2)·π
                } else {
                    syntaxError()
                }
            }
            else -> syntaxError()
        }
    }
}

// ==============================================================================================
// Evaluator
// ==============================================================================================

internal class Evaluator(private val angleMode: AngleMode) {
    private val mc = BigMath.MC
    private val degrees = angleMode == AngleMode.DEG

    fun evaluate(node: Node): BigDecimal = BigMath.checkRange(
        when (node) {
            is Num -> node.value.round(mc)
            is Const -> if (node.isPi) BigMath.PI_MC else BigMath.E_MC
            is Group -> evaluate(node.child)
            is Neg -> evaluate(node.child).negate()
            is Binary -> binary(node)
            is Postfix -> postfix(node)
            is Call -> call(node.fn, evaluate(node.arg))
        }
    )

    private fun binary(node: Binary): BigDecimal {
        val left = evaluate(node.left)
        val right = node.right
        // "a + b%" / "a − b%": the percentage is taken of the left operand.
        if ((node.op == Op.ADD || node.op == Op.SUB) && right is Postfix && right.op == PostfixOp.PERCENT) {
            val delta = left.multiply(evaluate(right.child), mc).movePointLeft(2)
            return if (node.op == Op.ADD) left.add(delta, mc) else left.subtract(delta, mc)
        }
        val r = evaluate(right)
        return when (node.op) {
            Op.ADD -> left.add(r, mc)
            Op.SUB -> left.subtract(r, mc)
            Op.MUL -> left.multiply(r, mc)
            Op.DIV -> {
                if (r.signum() == 0) throw CalcException(ErrorKind.DIVISION_BY_ZERO)
                left.divide(r, mc)
            }
            Op.POW -> BigMath.pow(left, r)
        }
    }

    private fun postfix(node: Postfix): BigDecimal {
        val v = evaluate(node.child)
        return when (node.op) {
            PostfixOp.FACTORIAL -> BigMath.factorial(v)
            PostfixOp.PERCENT -> v.movePointLeft(2)
            PostfixOp.DEGREE ->
                if (degrees) v else v.multiply(BigMath.PI_MC, mc).divide(BigDecimal.valueOf(180), mc)
        }
    }

    private fun call(fn: Fn, a: BigDecimal): BigDecimal = when (fn) {
        Fn.SIN -> if (degrees) BigMath.sinDeg(a) else BigMath.sinRad(a)
        Fn.COS -> if (degrees) BigMath.cosDeg(a) else BigMath.cosRad(a)
        Fn.TAN -> if (degrees) BigMath.tanDeg(a) else BigMath.tanRad(a)
        Fn.ASIN -> BigMath.asin(a, degrees)
        Fn.ACOS -> BigMath.acos(a, degrees)
        Fn.ATAN -> BigMath.atan(a, degrees)
        Fn.LN -> BigMath.ln(a)
        Fn.LOG -> BigMath.log10(a)
        Fn.SQRT -> BigMath.sqrt(a)
        Fn.EXP -> BigMath.exp(a)
    }
}
