package com.example

import com.example.domain.math.DeskMathCalculators
import com.example.domain.math.DownloadErrorCode
import com.example.domain.math.DownloadTransferUnit
import com.example.domain.math.FileSizeUnit
import com.example.domain.math.ProportionErrorCode
import com.example.domain.math.ProportionMode
import com.example.domain.math.SpeedUnit
import com.example.domain.math.UnitPriceCategory
import com.example.domain.math.UnitPriceErrorCode
import com.example.domain.math.UnitPriceUnit
import com.example.domain.math.UnitPriceWinner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class DeskMathCalculatorsTest {

    @Test
    fun directAndInverseProportionsSolveBothXAndCWithExactRationalAccuracy() {
        // Direct: 100 -> 250, 40 -> X => 100
        val directX = DeskMathCalculators.solveProportion(ProportionMode.DIRECT, "100", "250", "40")
        assertTrue(directX.isValid)
        assertEquals("100", directX.canonicalX)

        // Direct reverse: 100 -> 250, C -> 100 => C = 40
        val directC = DeskMathCalculators.solveProportionForC(ProportionMode.DIRECT, "100", "250", "100")
        assertTrue(directC.isValid)
        assertEquals("40", directC.canonicalX)

        // Exact repeating rational cancellation: (3 -> 10, 9 -> X) => 30 (exact!)
        val rationalDirect = DeskMathCalculators.solveProportion(ProportionMode.DIRECT, "3", "10", "9")
        assertTrue(rationalDirect.isValid)
        assertEquals("30", rationalDirect.canonicalX)

        // Inverse: 6 workers -> 10 days, 12 workers -> X => 5 days
        val invX = DeskMathCalculators.solveProportion(ProportionMode.INVERSE, "6", "10", "12")
        assertTrue(invX.isValid)
        assertEquals("5", invX.canonicalX)

        // Inverse reverse: 6 -> 10, C -> 5 => C = 12
        val invC = DeskMathCalculators.solveProportionForC(ProportionMode.INVERSE, "6", "10", "5")
        assertTrue(invC.isValid)
        assertEquals("12", invC.canonicalX)
    }

    @Test
    fun proportionRejectsZeroDivisorsCleanly() {
        val zeroA = DeskMathCalculators.solveProportion(ProportionMode.DIRECT, "0", "10", "5")
        assertFalse(zeroA.isValid)
        assertEquals(ProportionErrorCode.A_ZERO, zeroA.errorCode)

        val zeroC = DeskMathCalculators.solveProportion(ProportionMode.INVERSE, "10", "5", "0")
        assertFalse(zeroC.isValid)
        assertEquals(ProportionErrorCode.C_ZERO, zeroC.errorCode)

        val zeroB = DeskMathCalculators.solveProportionForC(ProportionMode.DIRECT, "10", "0", "5")
        assertFalse(zeroB.isValid)
        assertEquals(ProportionErrorCode.B_ZERO, zeroB.errorCode)

        val zeroX = DeskMathCalculators.solveProportionForC(ProportionMode.INVERSE, "10", "5", "0")
        assertFalse(zeroX.isValid)
        assertEquals(ProportionErrorCode.RESULT_ZERO, zeroX.errorCode)
    }

    @Test
    fun downloadCalculatorHandlesUnitsRemainingEtaAndEdgeDurations() {
        // 1 GB = 1024 MB at 10 MB/s = 102.4 seconds = 1 dk 42 sn (or 1m 42s)
        val res = DeskMathCalculators.calculateDownload(
            rawTotalSize = "1",
            sizeUnit = FileSizeUnit.GB,
            rawDownloaded = "0",
            rawSpeed = "10",
            speedUnit = SpeedUnit.MBPS_BYTE,
            nowMillis = 1795800000000L,
            isTurkish = false
        )
        assertTrue(res.isValid)
        assertEquals("10", res.canonicalSpeedMBps)
        assertEquals(DownloadTransferUnit.MINUTES, res.transferUnit)
        assertEquals("1m 42s", res.formattedDuration)

        // Downloaded >= total -> completed (0s)
        val done = DeskMathCalculators.calculateDownload(
            rawTotalSize = "10",
            sizeUnit = FileSizeUnit.GB,
            rawDownloaded = "12",
            rawSpeed = "100",
            speedUnit = SpeedUnit.MBPS_BIT,
            isTurkish = true
        )
        assertTrue(done.isValid)
        assertEquals("Tamamlandı", done.formattedDuration)

        // Negative size / zero speed guards
        val negSize = DeskMathCalculators.calculateDownload("-5", FileSizeUnit.GB, "", "100", SpeedUnit.MBPS_BIT)
        assertFalse(negSize.isValid)
        assertEquals(DownloadErrorCode.SIZE_NEGATIVE, negSize.errorCode)

        val zeroSpeed = DeskMathCalculators.calculateDownload("10", FileSizeUnit.GB, "", "0", SpeedUnit.MBPS_BIT)
        assertFalse(zeroSpeed.isValid)
        assertEquals(DownloadErrorCode.SPEED_NON_POSITIVE, zeroSpeed.errorCode)

        // Sub-minute cutoff (59.98s must not display "60 sn") and extreme durations must not OOM
        assertEquals("1 dk", DeskMathCalculators.formatDuration(BigDecimal("59.98"), isTurkish = true))
        assertEquals("< 0.01 sn", DeskMathCalculators.formatDuration(BigDecimal("1E-5000"), isTurkish = true))
        assertEquals("> 1\u202F000 yıl", DeskMathCalculators.formatDuration(BigDecimal("1E5000"), isTurkish = true))
    }

    @Test
    fun unitPriceComparatorHandlesCrossUnitsAndExactRepeatingRatios() {
        // Equal repeating ratios: 300g @ 10 TL == 600g @ 20 TL (exact rational equality!)
        val equal = DeskMathCalculators.compareUnitPrices(
            category = UnitPriceCategory.WEIGHT,
            rawQtyA = "300",
            unitA = UnitPriceUnit.GRAM,
            rawPriceA = "10",
            rawQtyB = "600",
            unitB = UnitPriceUnit.GRAM,
            rawPriceB = "20",
            isTurkish = true
        )
        assertTrue(equal.isValid)
        assertEquals(UnitPriceWinner.EQUAL, equal.winner)
        assertEquals("0", equal.savingsPercentFormatted)

        // Cross-unit comparison: 500 ml @ 40 vs 1 L @ 60 -> B is cheaper (60/L vs 80/L = 25% cheaper)
        val cross = DeskMathCalculators.compareUnitPrices(
            category = UnitPriceCategory.VOLUME,
            rawQtyA = "500",
            unitA = UnitPriceUnit.MILLILITER,
            rawPriceA = "40",
            rawQtyB = "1",
            unitB = UnitPriceUnit.LITER,
            rawPriceB = "60",
            isTurkish = false
        )
        assertTrue(cross.isValid)
        assertEquals(UnitPriceWinner.PRODUCT_B, cross.winner)
        assertEquals("60", cross.cheaperUnitPriceCanonical)
        assertEquals("20", cross.diffPerBaseUnitCanonical)
        assertEquals("25", cross.savingsPercentCanonical)

        // Validation guards
        val zeroQty = DeskMathCalculators.compareUnitPrices(
            UnitPriceCategory.COUNT, "0", UnitPriceUnit.PIECE, "10", "2", UnitPriceUnit.PIECE, "20"
        )
        assertFalse(zeroQty.isValid)
        assertEquals(UnitPriceErrorCode.QUANTITY_NON_POSITIVE, zeroQty.errorCode)

        val negPrice = DeskMathCalculators.compareUnitPrices(
            UnitPriceCategory.COUNT, "1", UnitPriceUnit.PIECE, "-5", "2", UnitPriceUnit.PIECE, "20"
        )
        assertFalse(negPrice.isValid)
        assertEquals(UnitPriceErrorCode.PRICE_NEGATIVE, negPrice.errorCode)
    }
}
