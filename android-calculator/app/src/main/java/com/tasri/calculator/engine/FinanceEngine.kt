package com.tasri.calculator.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/*
 * Numeric fields hold the calculation values at up to 54 significant digits.
 * The *Display properties are derived on demand and never written back.
 */

data class LoanResult(
    val monthlyPayment: BigDecimal,
    val totalPayment: BigDecimal,
    val totalInterest: BigDecimal,
    val principalPercent: BigDecimal,
    val interestPercent: BigDecimal,
) {
    val monthlyPaymentDisplay: String get() = FinanceEngine.formatCurrency(monthlyPayment)
    val totalPaymentDisplay: String get() = FinanceEngine.formatCurrency(totalPayment)
    val totalInterestDisplay: String get() = FinanceEngine.formatCurrency(totalInterest)
    val principalPercentDisplay: String get() = FinanceEngine.formatNumber(principalPercent)
    val interestPercentDisplay: String get() = FinanceEngine.formatNumber(interestPercent)
}

data class DiscountTaxResult(
    val discountAmount: BigDecimal,
    val priceAfterDiscount: BigDecimal,
    val taxAmount: BigDecimal,
    val finalPrice: BigDecimal,
    /** Undiscounted price including tax, minus [finalPrice]. */
    val totalSaved: BigDecimal,
) {
    val discountAmountDisplay: String get() = FinanceEngine.formatCurrency(discountAmount)
    val priceAfterDiscountDisplay: String get() = FinanceEngine.formatCurrency(priceAfterDiscount)
    val taxAmountDisplay: String get() = FinanceEngine.formatCurrency(taxAmount)
    val finalPriceDisplay: String get() = FinanceEngine.formatCurrency(finalPrice)
    val totalSavedDisplay: String get() = FinanceEngine.formatCurrency(totalSaved)
}

enum class RoundUpUnit(val scale: Int) {
    WHOLE(0),
    TWO_DECIMALS(2),
}

data class BillSplitResult(
    val tipAmount: BigDecimal,
    val totalWithTip: BigDecimal,
    val perPersonExact: BigDecimal,
    val perPersonFinal: BigDecimal,
    /** Extra collected by rounding up: perPersonFinal × people − totalWithTip. */
    val roundingDifference: BigDecimal,
) {
    val tipAmountDisplay: String get() = FinanceEngine.formatCurrency(tipAmount)
    val totalWithTipDisplay: String get() = FinanceEngine.formatCurrency(totalWithTip)
    val perPersonExactDisplay: String get() = FinanceEngine.formatCurrency(perPersonExact)
    val perPersonFinalDisplay: String get() = FinanceEngine.formatCurrency(perPersonFinal)
    val roundingDifferenceDisplay: String get() = FinanceEngine.formatCurrency(roundingDifference)
}

/** Invalid input throws [IllegalArgumentException]. */
object FinanceEngine {

    val MC = MathContext(54, RoundingMode.HALF_UP)
    private val DISPLAY_MC = MathContext(15, RoundingMode.HALF_UP)
    private val HUNDRED = BigDecimal("100")
    private val TWELVE_HUNDRED = BigDecimal("1200")

    private const val MAX_TERM_MONTHS = 1200
    private const val MAX_PEOPLE = 1000

    /** Two decimals, plain notation, no grouping separators. */
    fun formatCurrency(value: BigDecimal): String =
        value.setScale(2, RoundingMode.HALF_UP).toPlainString()

    /** Up to 15 significant digits, no trailing zeros, plain notation. */
    fun formatNumber(value: BigDecimal): String =
        value.round(DISPLAY_MC).stripTrailingZeros().toPlainString()

    fun calculateLoan(
        principal: BigDecimal,
        annualRatePercent: BigDecimal,
        termMonths: Int,
    ): LoanResult {
        require(principal.signum() > 0) { "Principal must be greater than 0" }
        require(annualRatePercent.signum() >= 0)`n        require(annualRatePercent <= java.math.BigDecimal("100000")) { "Interest rate is too large" } { "Interest rate cannot be negative" }
        require(termMonths in 1..MAX_TERM_MONTHS) { "Term must be 1 to $MAX_TERM_MONTHS months" }

        val months = BigDecimal(termMonths)
        val rate = annualRatePercent.divide(TWELVE_HUNDRED, MC)
        val growth = BigDecimal.ONE.add(rate, MC).pow(termMonths, MC)
        val denominator = growth.subtract(BigDecimal.ONE, MC)
        // True at 0%, and for rates too small to register at 54 digits.
        val interestFree = denominator.signum() == 0

        val monthly = if (interestFree) {
            principal.divide(months, MC)
        } else {
            principal.multiply(rate, MC).multiply(growth, MC).divide(denominator, MC)
        }
        // monthly × months can land a hair under principal (1000 / 3 × 3).
        val totalPayment = if (interestFree) principal else monthly.multiply(months, MC).max(principal)
        val totalInterest = totalPayment.subtract(principal, MC)
        val principalPercent = principal.multiply(HUNDRED, MC).divide(totalPayment, MC)

        return LoanResult(
            monthlyPayment = monthly,
            totalPayment = totalPayment,
            totalInterest = totalInterest,
            principalPercent = principalPercent,
            interestPercent = HUNDRED.subtract(principalPercent, MC),
        )
    }

    /**
     * With [applyTaxAfterDiscount] true, tax is charged on the discounted price.
     * With false, tax is charged on the original price.
     */
    fun calculateDiscountAndTax(
        originalPrice: BigDecimal,
        discountPercent: BigDecimal,
        taxPercent: BigDecimal,
        applyTaxAfterDiscount: Boolean = true,
    ): DiscountTaxResult {
        require(originalPrice.signum() >= 0) { "Price cannot be negative" }
        require(discountPercent.signum() >= 0 && discountPercent <= HUNDRED) {
            "Discount must be 0 to 100"
        }
        require(taxPercent.signum() >= 0) { "Tax cannot be negative" }

        val discount = percentOf(originalPrice, discountPercent)
        val discounted = originalPrice.subtract(discount, MC)
        val fullPriceTax = percentOf(originalPrice, taxPercent)
        val tax = if (applyTaxAfterDiscount) percentOf(discounted, taxPercent) else fullPriceTax
        val finalPrice = discounted.add(tax, MC)

        return DiscountTaxResult(
            discountAmount = discount,
            priceAfterDiscount = discounted,
            taxAmount = tax,
            finalPrice = finalPrice,
            totalSaved = originalPrice.add(fullPriceTax, MC).subtract(finalPrice, MC),
        )
    }

    fun calculateBillSplit(
        billAmount: BigDecimal,
        tipPercent: BigDecimal,
        peopleCount: Int,
        roundUpPerPerson: Boolean = false,
        roundUpUnit: RoundUpUnit = RoundUpUnit.WHOLE,
    ): BillSplitResult {
        require(billAmount.signum() >= 0) { "Bill cannot be negative" }
        require(tipPercent.signum() >= 0) { "Tip cannot be negative" }
        require(peopleCount in 1..MAX_PEOPLE) { "People must be 1 to $MAX_PEOPLE" }

        val people = BigDecimal(peopleCount)
        val tip = percentOf(billAmount, tipPercent)
        val total = billAmount.add(tip, MC)
        val exact = total.divide(people, MC)
        // Ceiling comes straight from the quotient, not from the already rounded `exact`.
        val final = if (roundUpPerPerson) {
            total.divide(people, roundUpUnit.scale, RoundingMode.CEILING)
        } else {
            exact
        }
        val difference = if (roundUpPerPerson) {
            final.multiply(people, MC).subtract(total, MC)
        } else {
            BigDecimal.ZERO
        }

        return BillSplitResult(
            tipAmount = tip,
            totalWithTip = total,
            perPersonExact = exact,
            perPersonFinal = final,
            roundingDifference = difference,
        )
    }

    private fun percentOf(amount: BigDecimal, percent: BigDecimal): BigDecimal =
        amount.multiply(percent, MC).divide(HUNDRED, MC)
}
