package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Optimizer bands retained internally for existing preference compatibility. */
internal enum class KabirExperienceTier(val id: String, val displayName: String) {
    LOW("low", "Low"),
    MED("med", "Med"),
    HIGH("high", "High");

    companion object {
        fun fromId(raw: String?): KabirExperienceTier = when (raw) {
            "low", "kabirui" -> LOW
            "med", "kabirui_plus" -> MED
            "high", "kabirui_ultra" -> HIGH
            else -> entries.firstOrNull { it.id == raw } ?: MED
        }
    }
}

/**
 * Performance score is 1..1000. Each single step changes motion, glass, blur, and chrome
 * so 99 feels different from 102. Tiers set a recommended band; the slider is fine control.
 */
internal data class VisualQuality(
    val score: Int,
    /** Drawer/search backdrop blur radius in px (API 31+). */
    val blurPx: Float,
    /** Whether blur effects are allowed at all. */
    val allowBlur: Boolean,
    /** Default search frosted glass preference for this score band. */
    val preferFrostedSearch: Boolean,
    /** Multiplier for KabirGlassSurface fill opacity (solid → airy). */
    val glassFillFactor: Float,
    /** Multiplier for glass border / sheen strength. */
    val glassEdgeFactor: Float,
    /** Widget glass frame alpha when style uses glass. */
    val widgetGlassAlpha: Float,
    /** Overlay home shrink when sheets open. */
    val overlayScaleAmount: Float,
    /** Scrim darkness over wallpaper under frosted panels. */
    val frostScrimAlpha: Float,
    val allowAmbient: Boolean,
    val allowAmbientSecondary: Boolean,
    val allowAmbientSparkle: Boolean,
    val allowHaptics: Boolean,
)

internal object PerformanceScore {
    const val MIN = 1
    const val MAX = 1000
    const val PREF_SCALE_V2 = "power_scale_v2"

    fun coerce(value: Int): Int = value.coerceIn(MIN, MAX)

    /** 0f..1f continuous factor from the 1–1000 score. */
    fun factor(score: Int): Float = coerce(score) / MAX.toFloat()

    /**
     * Duration in ms. Every +1 score shortens/lengthens motion slightly.
     * Adjacent scores never collapse to the same ms for typical base durations (≥80).
     */
    fun durationMs(base: Int, score: Int, presetDurationScale: Float, tuning: Float): Int {
        val s = coerce(score)
        if (s <= 1) return 0
        val t = factor(s)
        val curved = base.coerceAtLeast(0) * (0.10f + 0.90f * t) * presetDurationScale.coerceAtLeast(0.1f)
        val stepped = curved + (s - 500) * 0.12f
        val tuned = (stepped * tuning.coerceIn(0.5f, 1.5f)).roundToInt()
        return tuned.coerceAtLeast(1)
    }

    fun intensity(score: Int, presetIntensityScale: Float, tuning: Float): Float {
        val s = coerce(score)
        if (s <= 1) return 0f
        val t = factor(s)
        val raw = (0.05f + 0.95f * t) * presetIntensityScale.coerceAtLeast(0f)
        return (raw * tuning.coerceIn(0.25f, 1.5f)).coerceIn(0f, t)
    }

    /** Full visual package — glass, blur, frost, ambient, haptics — keyed off the same 1–1000 score. */
    fun visual(score: Int): VisualQuality {
        val s = coerce(score)
        val t = factor(s)
        val visualRange = ((s - 120f) / (MAX - 120f)).coerceIn(0f, 1f)
        val blur = if (s < 120) 0f else 3f + visualRange * 27f
        return VisualQuality(
            score = s,
            blurPx = blur,
            allowBlur = s >= 120,
            preferFrostedSearch = s >= 380,
            // Low score = denser/solid panels (cheaper); high = airier glass.
            glassFillFactor = (1.55f - 0.90f * t).coerceIn(0.60f, 1.55f),
            glassEdgeFactor = (0.40f + 1.05f * t).coerceIn(0.40f, 1.45f),
            widgetGlassAlpha = (0.14f + 0.38f * t).coerceIn(0.14f, 0.55f),
            overlayScaleAmount = (0.015f + 0.08f * t).coerceIn(0.015f, 0.10f),
            frostScrimAlpha = (0.05f + 0.28f * t).coerceIn(0.05f, 0.36f),
            allowAmbient = s >= 600,
            allowAmbientSecondary = s >= 750,
            allowAmbientSparkle = s >= 900,
            allowHaptics = s >= 150,
        )
    }

    fun migrateLegacyPower(raw: Int): Int = when {
        raw <= 0 -> MIN
        raw <= 100 -> coerce(raw * 10)
        else -> coerce(raw)
    }

    fun bandForTier(tier: KabirExperienceTier): IntRange = when (tier) {
        KabirExperienceTier.LOW -> 1..320
        KabirExperienceTier.MED -> 321..700
        KabirExperienceTier.HIGH -> 701..1000
    }

    fun closestTier(score: Int): KabirExperienceTier {
        val s = coerce(score)
        return when {
            s <= 320 -> KabirExperienceTier.LOW
            s <= 700 -> KabirExperienceTier.MED
            else -> KabirExperienceTier.HIGH
        }
    }
}

internal data class OptimizationPlan(
    val tier: KabirExperienceTier,
    val score: Int,
    val motionPresetId: String,
    val motionDurationScale: Float,
    val motionIntensityScale: Float,
    val wallpaperResolutionIndex: Int,
    val smartSuggestions: Boolean,
    val suggestionSlots: Int,
    val searchFrosted: Boolean,
    val reasons: List<String>,
    val bullets: List<String>,
)

private val lowEndModels = setOf(
    "sm-a015", "sm-a022", "sm-a032", "sm-a035", "sm-a037",
    "sm-a03", "sm-a04", "sm-a05", "moto e", "nokia c", "redmi a",
)

private fun KabirExperienceTier.coerceAtMost(max: KabirExperienceTier): KabirExperienceTier =
    if (ordinal > max.ordinal) max else this

internal fun DeviceProfile.capabilityScore(): Int {
    val memory = ((ramGiB - 2) / 10).coerceIn(0.0, 1.0) * 350
    val cpu = (cores / 8.0).coerceIn(0.0, 1.0) * 250
    val display = ((refresh - 60) / 84).coerceIn(0f, 1f) * 150
    val pixelCost = ((width.toDouble() * height / 1_000_000 - 2) / 3).coerceIn(0.0, 1.0) * 100
    var score = (250 + memory + cpu + display - pixelCost).roundToInt()
    score = PerformanceScore.coerce(score)
    if (lowRam) score = score.coerceAtMost(280)
    val modelKey = model.lowercase(Locale.US)
    if (lowEndModels.any { modelKey.contains(it) }) score = score.coerceAtMost(420)
    return score
}

internal fun DeviceProfile.recommendedTier(): KabirExperienceTier =
    PerformanceScore.closestTier(capabilityScore()).let { auto ->
        when {
            lowRam || ramGiB < 2.5 -> KabirExperienceTier.LOW
            ramGiB < 4.0 -> auto.coerceAtMost(KabirExperienceTier.MED)
            ramGiB >= 8.0 && capabilityScore() >= 680 -> KabirExperienceTier.HIGH
            else -> auto
        }
    }

internal fun DeviceProfile.recommendedScore(): Int {
    val tier = recommendedTier()
    val band = PerformanceScore.bandForTier(tier)
    val scored = capabilityScore().coerceIn(band.first, band.last)
    return when (tier) {
        KabirExperienceTier.LOW -> scored.coerceIn(120, 280)
        KabirExperienceTier.MED -> scored.coerceIn(420, 640)
        KabirExperienceTier.HIGH -> scored.coerceIn(760, 960)
    }
}

internal fun DeviceProfile.reasonLines(tier: KabirExperienceTier): List<String> {
    val lines = mutableListOf(
        String.format(Locale.getDefault(), "%.1f GiB RAM · %d cores", ramGiB, cores),
        "${width} × ${height} · ${refresh.toInt()} Hz",
        "Capability score ${capabilityScore()} / 1000",
    )
    if (chip.isNotBlank()) lines += chip
    if (lowRam) lines += "Android marked this as a low-RAM device"
    lines += "Recommended level: ${tier.displayName}"
    return lines
}

internal fun DeviceProfile.planFor(tier: KabirExperienceTier, scoreOverride: Int? = null): OptimizationPlan {
    val band = PerformanceScore.bandForTier(tier)
    val score = PerformanceScore.coerce(
        scoreOverride ?: recommendedScore().coerceIn(band.first, band.last),
    ).coerceIn(band.first, band.last)
    val maxRes = (wallpaperResolutions.size - 1).coerceAtLeast(0)
    val midRes = (maxRes / 2).coerceAtLeast(0)
    return when (tier) {
        KabirExperienceTier.LOW -> OptimizationPlan(
            tier = tier,
            score = score,
            motionPresetId = "quiet",
            motionDurationScale = 0.85f,
            motionIntensityScale = 0.35f,
            wallpaperResolutionIndex = 0,
            smartSuggestions = true,
            suggestionSlots = 2,
            searchFrosted = false,
            reasons = reasonLines(tier),
            bullets = listOf(
                "Score band 1–320 — solid panels, little or no blur",
                "Clear search (no frosted glass filter)",
                "Quiet motion",
                "720p wallpapers; fewer suggestion slots",
                "Fine-tune anytime with the 1–1000 score",
            ),
        )
        KabirExperienceTier.MED -> OptimizationPlan(
            tier = tier,
            score = score,
            motionPresetId = MotionPresetCatalog.DEFAULT_ID,
            motionDurationScale = 1f,
            motionIntensityScale = 1f,
            wallpaperResolutionIndex = midRes,
            smartSuggestions = true,
            suggestionSlots = 3,
            searchFrosted = true,
            reasons = reasonLines(tier),
            bullets = listOf(
                "Score band 321–700 — glass chrome + moderate blur",
                "Frosted search on by default",
                "Balanced motion",
                "1080p-class wallpapers; normal suggestions",
                "Fine-tune anytime with the 1–1000 score",
            ),
        )
        KabirExperienceTier.HIGH -> OptimizationPlan(
            tier = tier,
            score = score,
            motionPresetId = "bold",
            motionDurationScale = 1.05f,
            motionIntensityScale = 1.25f,
            wallpaperResolutionIndex = maxRes,
            smartSuggestions = true,
            suggestionSlots = 3,
            searchFrosted = true,
            reasons = reasonLines(tier),
            bullets = listOf(
                "Score band 701–1000 — full glass, strong drawer blur",
                "Frosted search + airy chrome + ambient glow",
                "Expressive motion",
                "Highest wallpaper resolution",
                "Fine-tune anytime with the 1–1000 score",
            ),
        )
    }
}

/** Builds the optimizer settings from one score, keeping tier bands internal to the plan model. */
internal fun DeviceProfile.planForScore(score: Int): OptimizationPlan {
    val normalized = PerformanceScore.coerce(score)
    return planFor(PerformanceScore.closestTier(normalized), normalized)
}

internal object DeviceOptimization {
    const val PREF_TIER = "optimization_tier"
    const val PREF_SCORE = "optimization_score"
    const val PREF_RECOMMENDED = "optimization_recommended_tier"
    const val PREF_SLOTS = "optimization_suggestion_slots"

    fun applyPlan(a: MainActivity, plan: OptimizationPlan) {
        a.applyExperiencePlan(plan)
    }

    fun isCustomized(a: MainActivity): Boolean {
        val plan = a.deviceProfile.planFor(a.experienceTier)
        return abs(a.power - plan.score) > 18 || a.motionPresetId != plan.motionPresetId
    }

    /**
     * Existing installs: if no optimization_tier yet, apply the phone’s recommended tier once.
     * Also migrates legacy 0–100 power into 1–1000. Does not replay setup.
     */
    fun migrateExistingUserIfNeeded(a: MainActivity) {
        if (a.hasExperienceTierPref()) {
            a.loadExperienceTierFromPrefs()
            return
        }
        val recommended = a.deviceProfile.recommendedTier()
        applyPlan(a, a.deviceProfile.planFor(recommended))
    }
}

@Composable
internal fun ExperienceTierSetup(
    a: MainActivity,
    onContinue: () -> Unit,
) {
    val profile = a.deviceProfile
    var score by remember { mutableStateOf(PerformanceScore.coerce(a.power)) }
    val plan = remember(profile, score) { profile.planForScore(score) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            uiString(R.string.settings_performance),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
        PhoneSpecPreview(profile, score)
        PowerScoreSlider(
            score = score,
            onScoreChange = { value ->
                score = PerformanceScore.coerce(value)
                a.setPower(score, persist = false)
            },
            onScoreChangeFinished = { value -> score=value; a.setPower(value) },
        )
        PremiumButton(
            text = uiString(R.string.s_continue),
            onClick = {
                DeviceOptimization.applyPlan(a, plan)
                onContinue()
            },
        )
    }
}

@Composable
internal fun PhoneSpecPreview(
    profile: DeviceProfile,
    score: Int,
) {
    val colors = MaterialTheme.colorScheme
    val normalizedScore = PerformanceScore.coerce(score)
    val scoreFactor = PerformanceScore.factor(normalizedScore)
    val accentAlpha = 0.28f + 0.5f * scoreFactor
    val screenAlpha = 0.1f + 0.32f * scoreFactor
    val phoneShape = RoundedCornerShape(12.dp)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(52.dp)
                    .height(96.dp)
                    .clip(phoneShape)
                    .border(2.dp, colors.primary.copy(alpha = accentAlpha), phoneShape)
                    .background(colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth(0.72f)
                        .height(58.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.46f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.primary.copy(alpha = screenAlpha)),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        colors.primary.copy(alpha = screenAlpha),
                                        colors.primary.copy(alpha = screenAlpha * 0.5f),
                                    ),
                                ),
                            ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) { index ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        colors.primary.copy(alpha = screenAlpha * (1f - index * 0.12f)),
                                    ),
                            )
                        }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${profile.brand} ${profile.model}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                profile.reasonLines(PerformanceScore.closestTier(normalizedScore)).take(2).forEach {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                        lineHeight = 16.sp,
                    )
                }
                if (profile.chip.isNotBlank()) {
                    Text(
                        profile.chip,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}
