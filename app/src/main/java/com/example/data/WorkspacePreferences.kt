package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.math.DisplayLayoutMode
import com.example.domain.math.ExprToken
import com.example.domain.math.FileSizeUnit
import com.example.domain.math.ProportionMode
import com.example.domain.math.ProportionSolveTarget
import com.example.domain.math.SpeedUnit
import com.example.domain.math.UnitPriceCategory
import com.example.domain.math.UnitPriceUnit

data class WorkspaceSnapshot(
    val dlTotalSize: String = "10",
    val dlSizeUnit: FileSizeUnit = FileSizeUnit.GB,
    val dlDownloaded: String = "",
    val dlSpeed: String = "100",
    val dlSpeedUnit: SpeedUnit = SpeedUnit.MBPS_BIT,
    val proportionMode: ProportionMode = ProportionMode.DIRECT,
    val proportionSolveTarget: ProportionSolveTarget = ProportionSolveTarget.SOLVE_X,
    val propA: String = "100",
    val propB: String = "250",
    val propC: String = "40",
    val propX: String = "100",
    val upCategory: UnitPriceCategory = UnitPriceCategory.WEIGHT,
    val upQtyA: String = "350",
    val upUnitA: UnitPriceUnit = UnitPriceUnit.GRAM,
    val upPriceA: String = "89",
    val upQtyB: String = "850",
    val upUnitB: UnitPriceUnit = UnitPriceUnit.GRAM,
    val upPriceB: String = "205",
    val calcTokensJson: String = "",
    val calcJustEvaluated: Boolean = false,
    val clearedTokensJson: String = "",
    val clearedJustEvaluated: Boolean = false,
    val layoutMode: DisplayLayoutMode = DisplayLayoutMode.SMART_FLOW,
    val fingerAnimationEnabled: Boolean = true
)

/**
 * Lightweight, R8-safe persistence for the user's latest entered numbers and tool settings
 * (internet speed, file size, downloaded amount, units, proportion values, active calculator draft).
 * Uses explicit string keys instead of enum `valueOf` so R8 Full Mode obfuscation can never break it.
 */
class WorkspacePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): WorkspaceSnapshot {
        return WorkspaceSnapshot(
            dlTotalSize = prefs.getString(KEY_DL_TOTAL_SIZE, "10") ?: "10",
            dlSizeUnit = decodeFileSizeUnit(prefs.getString(KEY_DL_SIZE_UNIT, null)),
            dlDownloaded = prefs.getString(KEY_DL_DOWNLOADED, "") ?: "",
            dlSpeed = prefs.getString(KEY_DL_SPEED, "100") ?: "100",
            dlSpeedUnit = decodeSpeedUnit(prefs.getString(KEY_DL_SPEED_UNIT, null)),
            proportionMode = decodeProportionMode(prefs.getString(KEY_PROP_MODE, null)),
            proportionSolveTarget = decodeSolveTarget(prefs.getString(KEY_PROP_TARGET, null)),
            propA = prefs.getString(KEY_PROP_A, "100") ?: "100",
            propB = prefs.getString(KEY_PROP_B, "250") ?: "250",
            propC = prefs.getString(KEY_PROP_C, "40") ?: "40",
            propX = prefs.getString(KEY_PROP_X, "100") ?: "100",
            upCategory = decodeUnitPriceCategory(prefs.getString(KEY_UP_CATEGORY, null)),
            upQtyA = prefs.getString(KEY_UP_QTY_A, "350") ?: "350",
            upUnitA = decodeUnitPriceUnit(prefs.getString(KEY_UP_UNIT_A, null), UnitPriceUnit.GRAM),
            upPriceA = prefs.getString(KEY_UP_PRICE_A, "89") ?: "89",
            upQtyB = prefs.getString(KEY_UP_QTY_B, "850") ?: "850",
            upUnitB = decodeUnitPriceUnit(prefs.getString(KEY_UP_UNIT_B, null), UnitPriceUnit.GRAM),
            upPriceB = prefs.getString(KEY_UP_PRICE_B, "205") ?: "205",
            calcTokensJson = prefs.getString(KEY_CALC_TOKENS, "") ?: "",
            calcJustEvaluated = prefs.getBoolean(KEY_CALC_JUST_EVALUATED, false),
            clearedTokensJson = prefs.getString(KEY_CLEARED_TOKENS, "") ?: "",
            clearedJustEvaluated = prefs.getBoolean(KEY_CLEARED_JUST_EVALUATED, false),
            layoutMode = decodeLayoutMode(prefs.getString(KEY_LAYOUT_MODE, null)),
            fingerAnimationEnabled = prefs.getBoolean(KEY_FINGER_ANIM, true)
        )
    }

    fun saveDownload(
        totalSize: String,
        sizeUnit: FileSizeUnit,
        downloaded: String,
        speed: String,
        speedUnit: SpeedUnit
    ) {
        prefs.edit()
            .putString(KEY_DL_TOTAL_SIZE, totalSize)
            .putString(KEY_DL_SIZE_UNIT, encodeFileSizeUnit(sizeUnit))
            .putString(KEY_DL_DOWNLOADED, downloaded)
            .putString(KEY_DL_SPEED, speed)
            .putString(KEY_DL_SPEED_UNIT, encodeSpeedUnit(speedUnit))
            .apply()
    }

    fun saveProportion(
        mode: ProportionMode,
        solveTarget: ProportionSolveTarget,
        a: String,
        b: String,
        c: String,
        x: String
    ) {
        prefs.edit()
            .putString(KEY_PROP_MODE, encodeProportionMode(mode))
            .putString(KEY_PROP_TARGET, encodeSolveTarget(solveTarget))
            .putString(KEY_PROP_A, a)
            .putString(KEY_PROP_B, b)
            .putString(KEY_PROP_C, c)
            .putString(KEY_PROP_X, x)
            .apply()
    }

    fun saveUnitPrice(
        category: UnitPriceCategory,
        qtyA: String,
        unitA: UnitPriceUnit,
        priceA: String,
        qtyB: String,
        unitB: UnitPriceUnit,
        priceB: String
    ) {
        prefs.edit()
            .putString(KEY_UP_CATEGORY, encodeUnitPriceCategory(category))
            .putString(KEY_UP_QTY_A, qtyA)
            .putString(KEY_UP_UNIT_A, encodeUnitPriceUnit(unitA))
            .putString(KEY_UP_PRICE_A, priceA)
            .putString(KEY_UP_QTY_B, qtyB)
            .putString(KEY_UP_UNIT_B, encodeUnitPriceUnit(unitB))
            .putString(KEY_UP_PRICE_B, priceB)
            .apply()
    }

    fun saveCalculatorDraft(tokens: List<ExprToken>, justEvaluated: Boolean) {
        val encoded = if (tokens.isEmpty()) "" else BackupJsonCodec.encodeTokens(tokens)
        prefs.edit()
            .putString(KEY_CALC_TOKENS, encoded)
            .putBoolean(KEY_CALC_JUST_EVALUATED, justEvaluated)
            .apply()
    }

    fun saveClearedSnapshot(tokens: List<ExprToken>, justEvaluated: Boolean) {
        val encoded = if (tokens.isEmpty()) "" else BackupJsonCodec.encodeTokens(tokens)
        prefs.edit()
            .putString(KEY_CLEARED_TOKENS, encoded)
            .putBoolean(KEY_CLEARED_JUST_EVALUATED, justEvaluated)
            .apply()
    }

    fun saveUiPrefs(layoutMode: DisplayLayoutMode, fingerAnimationEnabled: Boolean) {
        prefs.edit()
            .putString(KEY_LAYOUT_MODE, encodeLayoutMode(layoutMode))
            .putBoolean(KEY_FINGER_ANIM, fingerAnimationEnabled)
            .apply()
    }

    private fun encodeFileSizeUnit(unit: FileSizeUnit): String = when (unit) {
        FileSizeUnit.KB -> "KB"
        FileSizeUnit.MB -> "MB"
        FileSizeUnit.GB -> "GB"
        FileSizeUnit.TB -> "TB"
    }

    private fun decodeFileSizeUnit(raw: String?): FileSizeUnit = when (raw) {
        "KB" -> FileSizeUnit.KB
        "MB" -> FileSizeUnit.MB
        "TB" -> FileSizeUnit.TB
        else -> FileSizeUnit.GB
    }

    private fun encodeSpeedUnit(unit: SpeedUnit): String = when (unit) {
        SpeedUnit.KBPS_BYTE -> "KBPS_BYTE"
        SpeedUnit.MBPS_BYTE -> "MBPS_BYTE"
        SpeedUnit.MBPS_BIT -> "MBPS_BIT"
        SpeedUnit.GBPS_BIT -> "GBPS_BIT"
    }

    private fun decodeSpeedUnit(raw: String?): SpeedUnit = when (raw) {
        "KBPS_BYTE" -> SpeedUnit.KBPS_BYTE
        "MBPS_BYTE" -> SpeedUnit.MBPS_BYTE
        "GBPS_BIT" -> SpeedUnit.GBPS_BIT
        else -> SpeedUnit.MBPS_BIT
    }

    private fun encodeProportionMode(mode: ProportionMode): String = when (mode) {
        ProportionMode.DIRECT -> "DIRECT"
        ProportionMode.INVERSE -> "INVERSE"
    }

    private fun decodeProportionMode(raw: String?): ProportionMode = when (raw) {
        "INVERSE" -> ProportionMode.INVERSE
        else -> ProportionMode.DIRECT
    }

    private fun encodeSolveTarget(target: ProportionSolveTarget): String = when (target) {
        ProportionSolveTarget.SOLVE_X -> "SOLVE_X"
        ProportionSolveTarget.SOLVE_C -> "SOLVE_C"
    }

    private fun decodeSolveTarget(raw: String?): ProportionSolveTarget = when (raw) {
        "SOLVE_C" -> ProportionSolveTarget.SOLVE_C
        else -> ProportionSolveTarget.SOLVE_X
    }

    private fun encodeLayoutMode(mode: DisplayLayoutMode): String = when (mode) {
        DisplayLayoutMode.SMART_FLOW -> "SMART_FLOW"
        DisplayLayoutMode.LEDGER_LIST -> "LEDGER_LIST"
    }

    private fun decodeLayoutMode(raw: String?): DisplayLayoutMode = when (raw) {
        "LEDGER_LIST" -> DisplayLayoutMode.LEDGER_LIST
        else -> DisplayLayoutMode.SMART_FLOW
    }

    private fun encodeUnitPriceCategory(category: UnitPriceCategory): String = when (category) {
        UnitPriceCategory.WEIGHT -> "WEIGHT"
        UnitPriceCategory.VOLUME -> "VOLUME"
        UnitPriceCategory.COUNT -> "COUNT"
    }

    private fun decodeUnitPriceCategory(raw: String?): UnitPriceCategory = when (raw) {
        "VOLUME" -> UnitPriceCategory.VOLUME
        "COUNT" -> UnitPriceCategory.COUNT
        else -> UnitPriceCategory.WEIGHT
    }

    private fun encodeUnitPriceUnit(unit: UnitPriceUnit): String = when (unit) {
        UnitPriceUnit.GRAM -> "GRAM"
        UnitPriceUnit.KILOGRAM -> "KILOGRAM"
        UnitPriceUnit.MILLILITER -> "MILLILITER"
        UnitPriceUnit.LITER -> "LITER"
        UnitPriceUnit.PIECE -> "PIECE"
    }

    private fun decodeUnitPriceUnit(raw: String?, fallback: UnitPriceUnit): UnitPriceUnit = when (raw) {
        "GRAM" -> UnitPriceUnit.GRAM
        "KILOGRAM" -> UnitPriceUnit.KILOGRAM
        "MILLILITER" -> UnitPriceUnit.MILLILITER
        "LITER" -> UnitPriceUnit.LITER
        "PIECE" -> UnitPriceUnit.PIECE
        else -> fallback
    }

    companion object {
        private const val PREFS_NAME = "notlu_hesap_workspace_prefs"
        private const val KEY_DL_TOTAL_SIZE = "dl_total_size"
        private const val KEY_DL_SIZE_UNIT = "dl_size_unit"
        private const val KEY_DL_DOWNLOADED = "dl_downloaded"
        private const val KEY_DL_SPEED = "dl_speed"
        private const val KEY_DL_SPEED_UNIT = "dl_speed_unit"
        private const val KEY_PROP_MODE = "prop_mode"
        private const val KEY_PROP_TARGET = "prop_target"
        private const val KEY_PROP_A = "prop_a"
        private const val KEY_PROP_B = "prop_b"
        private const val KEY_PROP_C = "prop_c"
        private const val KEY_PROP_X = "prop_x"
        private const val KEY_UP_CATEGORY = "up_category"
        private const val KEY_UP_QTY_A = "up_qty_a"
        private const val KEY_UP_UNIT_A = "up_unit_a"
        private const val KEY_UP_PRICE_A = "up_price_a"
        private const val KEY_UP_QTY_B = "up_qty_b"
        private const val KEY_UP_UNIT_B = "up_unit_b"
        private const val KEY_UP_PRICE_B = "up_price_b"
        private const val KEY_CALC_TOKENS = "calc_tokens"
        private const val KEY_CALC_JUST_EVALUATED = "calc_just_evaluated"
        private const val KEY_CLEARED_TOKENS = "cleared_tokens"
        private const val KEY_CLEARED_JUST_EVALUATED = "cleared_just_evaluated"
        private const val KEY_LAYOUT_MODE = "layout_mode"
        private const val KEY_FINGER_ANIM = "finger_anim"
    }
}
