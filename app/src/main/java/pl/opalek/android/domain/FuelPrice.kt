package pl.opalek.android.domain

import java.math.BigDecimal
import java.math.RoundingMode

data class FuelPrice(
    val amountGrosze: Long,
    // When present, the amount is the price per tonne and this is the mass of one bag.
    val bagWeightGrams: Int? = null,
    // If set, the amount is the total price of this many bags.
    val lotBags: Int? = null,
) {
    init {
        require(amountGrosze >= 0)
        require(bagWeightGrams == null || bagWeightGrams > 0)
        require(lotBags == null || (lotBags > 0 && bagWeightGrams == null))
    }

    fun costFor(bags: Int): BigDecimal {
        require(bags > 0)
        val amount = BigDecimal.valueOf(amountGrosze, 2)
        val bagCount = BigDecimal.valueOf(bags.toLong())
        return when {
            lotBags != null -> (amount * bagCount).divide(BigDecimal.valueOf(lotBags.toLong()), 2, RoundingMode.HALF_UP)
            bagWeightGrams != null -> {
                val tonnes = (bagCount * BigDecimal.valueOf(bagWeightGrams.toLong())).movePointLeft(6)
                (amount * tonnes).setScale(2, RoundingMode.HALF_UP)
            }
            else -> amount * bagCount
        }
    }
}
