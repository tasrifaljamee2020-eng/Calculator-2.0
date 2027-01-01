package com.tasri.calculator.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceEngineTest {

    private val engine = FinanceEngine

    private fun bd(text: String) = BigDecimal(text)

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertTrue("expected $expected but was $actual", bd(expected).compareTo(actual) == 0)
    }

    private fun assertInvalid(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    /** Replays the schedule: the balance must reach zero after the last payment. */
    private fun assertAmortizes(principal: String, annualRate: String, months: Int) {
        val payment = engine.calculateLoan(bd(principal), bd(annualRate), months).monthlyPayment
        val factor = BigDecimal.ONE + bd(annualRate).divide(bd("1200"), FinanceEngine.MC)
        var balance = bd(principal)
        repeat(months) {
            balance = balance.multiply(factor, FinanceEngine.MC).subtract(payment, FinanceEngine.MC)
        }
        assertTrue("residual $balance", balance.abs() < bd("1E-40"))
    }

    @Test
    fun zeroInterestLoan() {
        val result = engine.calculateLoan(bd("1200"), bd("0"), 12)
        assertDecimal("100", result.monthlyPayment)
        assertDecimal("1200", result.totalPayment)
        assertDecimal("0", result.totalInterest)
        assertDecimal("100", result.principalPercent)
        assertDecimal("0", result.interestPercent)

        val repeating = engine.calculateLoan(bd("1000"), bd("0"), 3)
        assertDecimal("1000", repeating.totalPayment)
        assertDecimal("0", repeating.totalInterest)
    }

    @Test
    fun twelveMonthEmi() {
        val result = engine.calculateLoan(bd("10000"), bd("12"), 12)
        assertEquals("888.49", result.monthlyPaymentDisplay)
        assertEquals("10661.85", result.totalPaymentDisplay)
        assertEquals("661.85", result.totalInterestDisplay)
        assertDecimal("100", result.principalPercent + result.interestPercent)
        assertAmortizes("10000", "12", 12)
    }

    @Test
    fun thirtyYearEmi() {
        val result = engine.calculateLoan(bd("100000"), bd("6"), 360)
        assertEquals("599.55", result.monthlyPaymentDisplay)
        assertEquals("215838.19", result.totalPaymentDisplay)
        assertEquals("115838.19", result.totalInterestDisplay)
        assertAmortizes("100000", "6", 360)
    }

    @Test
    fun negligibleRateDoesNotDivideByZero() {
        val result = engine.calculateLoan(bd("1000"), bd("1E-60"), 10)
        assertDecimal("100", result.monthlyPayment)
        assertDecimal("0", result.totalInterest)
    }

    @Test
    fun invalidBounds() {
        assertInvalid { engine.calculateLoan(bd("0"), bd("5"), 12) }
        assertInvalid { engine.calculateLoan(bd("100"), bd("-1"), 12) }
        assertInvalid { engine.calculateLoan(bd("100"), bd("5"), 0) }
        assertInvalid { engine.calculateLoan(bd("100"), bd("5"), 1201) }
        assertInvalid { engine.calculateDiscountAndTax(bd("-1"), bd("0"), bd("0")) }
        assertInvalid { engine.calculateDiscountAndTax(bd("1"), bd("-1"), bd("0")) }
        assertInvalid { engine.calculateDiscountAndTax(bd("1"), bd("101"), bd("0")) }
        assertInvalid { engine.calculateDiscountAndTax(bd("1"), bd("0"), bd("-1")) }
        assertInvalid { engine.calculateBillSplit(bd("-1"), bd("0"), 1) }
        assertInvalid { engine.calculateBillSplit(bd("1"), bd("-1"), 1) }
        assertInvalid { engine.calculateBillSplit(bd("1"), bd("0"), 0) }
        assertInvalid { engine.calculateBillSplit(bd("1"), bd("0"), 1001) }
    }

    @Test
    fun taxAfterDiscount() {
        val result = engine.calculateDiscountAndTax(bd("200"), bd("10"), bd("15"))
        assertDecimal("20", result.discountAmount)
        assertDecimal("180", result.priceAfterDiscount)
        assertDecimal("27", result.taxAmount)
        assertDecimal("207", result.finalPrice)
        assertDecimal("23", result.totalSaved)
        assertEquals("207.00", result.finalPriceDisplay)
    }

    @Test
    fun taxOnOriginalPrice() {
        val result = engine.calculateDiscountAndTax(
            bd("200"), bd("10"), bd("15"), applyTaxAfterDiscount = false,
        )
        assertDecimal("30", result.taxAmount)
        assertDecimal("210", result.finalPrice)
        assertDecimal("20", result.totalSaved)
    }

    @Test
    fun billSplitExact() {
        val result = engine.calculateBillSplit(bd("87.50"), bd("18"), 4)
        assertDecimal("15.75", result.tipAmount)
        assertDecimal("103.25", result.totalWithTip)
        assertDecimal("25.8125", result.perPersonExact)
        assertDecimal("25.8125", result.perPersonFinal)
        assertDecimal("0", result.roundingDifference)
    }

    @Test
    fun billSplitRoundUpReconciles() {
        val whole = engine.calculateBillSplit(bd("87.50"), bd("18"), 4, true)
        assertDecimal("26", whole.perPersonFinal)
        assertDecimal("0.75", whole.roundingDifference)

        val cents = engine.calculateBillSplit(
            bd("100"), bd("0"), 3, true, RoundUpUnit.TWO_DECIMALS,
        )
        assertDecimal("33.34", cents.perPersonFinal)
        assertDecimal("0.02", cents.roundingDifference)
        assertDecimal(
            "100",
            cents.perPersonFinal * bd("3") - cents.roundingDifference,
        )
    }

    @Test
    fun displayFormattingNeverTruncatesRawValues() {
        val loan = engine.calculateLoan(bd("1000"), bd("0"), 3)
        assertEquals(54, loan.monthlyPayment.precision())
        assertEquals("333.33", loan.monthlyPaymentDisplay)
        // Reading the display string leaves the stored value untouched.
        assertEquals(54, loan.monthlyPayment.precision())
        assertNotEquals(0, loan.monthlyPayment.compareTo(bd(loan.monthlyPaymentDisplay)))

        val split = engine.calculateBillSplit(bd("2"), bd("0"), 3)
        assertEquals("0." + "6".repeat(53) + "7", split.perPersonExact.toPlainString())
        assertEquals("0.67", split.perPersonExactDisplay)
        assertEquals("0.666666666666667", FinanceEngine.formatNumber(split.perPersonExact))
    }
}
