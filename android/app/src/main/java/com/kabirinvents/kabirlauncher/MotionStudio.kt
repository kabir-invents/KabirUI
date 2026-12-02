package com.kabirinvents.kabirlauncher

import androidx.compose.ui.semantics.*

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class MotionPreset(
    val id: String,
    val name: String,
    val description: String,
    val example: String,
    val durationScale: Float,
    val intensityScale: Float,
    val reducedMotion: Boolean = false
)

/** Presets scale KabirUI's existing motion system; the performance control remains the upper bound. */
internal object MotionPresetCatalog {
    const val DEFAULT_ID = "balanced"
    val presets = listOf(
        MotionPreset("quiet", "Quiet", "No movement; changes appear instantly.", "A still home screen and instant app drawer.", 1f, 0f, reducedMotion = true),
        MotionPreset("gentle", "Gentle", "Slower timing with a small, soft shift.", "The drawer settles in without a sharp entrance.", 1.22f, .38f),
        MotionPreset("soft", "Soft", "A calm pace with restrained movement.", "Search and panels glide a short distance.", 1.08f, .58f),
        MotionPreset("balanced", "Balanced", "KabirUI's familiar everyday motion.", "Home pages and the drawer move at a steady pace.", 1f, 1f),
        MotionPreset("quick", "Quick", "Short, responsive transitions.", "Open the app drawer and get to your apps sooner.", .62f, .72f),
        MotionPreset("float", "Float", "Unhurried timing with light movement.", "Panels and widgets ease into place gently.", 1.28f, .5f),
        MotionPreset("focus", "Focus", "Quiet transitions keep attention on content.", "Search results change with little visual travel.", .84f, .32f),
        MotionPreset("bright", "Bright", "Clear transitions with a fuller motion range.", "The drawer and overlays open with a noticeable shift.", .94f, 1.12f),
        MotionPreset("bold", "Bold", "Longer, more expressive movement.", "Page changes and overlays feel more pronounced.", 1.2f, 1.35f),
        MotionPreset("classic", "Classic", "A measured, familiar launcher feel.", "Cards and menus move with a traditional pace.", 1.04f, .82f)
    )

    fun get(id: String): MotionPreset = presets.firstOrNull { it.id == id } ?: presets.first { it.id == DEFAULT_ID }
    fun normalize(id: String?): String = presets.firstOrNull { it.id == id }?.id ?: DEFAULT_ID

    fun isReduced(id: String, power: Int, systemMotionDisabled: Boolean): Boolean =
        power <= 1 || systemMotionDisabled || get(id).reducedMotion

    fun effectiveIntensity(id: String, power: Int, systemMotionDisabled: Boolean): Float {
        if (isReduced(id, power, systemMotionDisabled)) return 0f
        return PerformanceScore.intensity(power, get(id).intensityScale, 1f)
    }

    fun duration(base: Int, id: String, power: Int, systemMotionDisabled: Boolean): Int {
        if (isReduced(id, power, systemMotionDisabled)) return 0
        return PerformanceScore.durationMs(base, power, get(id).durationScale, 1f)
    }

    fun tunedIntensity(id: String, power: Int, systemMotionDisabled: Boolean, tuning: Float): Float {
        if (isReduced(id, power, systemMotionDisabled)) return 0f
        return PerformanceScore.intensity(power, get(id).intensityScale, tuning)
    }

    fun tunedDuration(base: Int, id: String, power: Int, systemMotionDisabled: Boolean, tuning: Float): Int {
        if (isReduced(id, power, systemMotionDisabled)) return 0
        return PerformanceScore.durationMs(base, power, get(id).durationScale, tuning)
    }
}

@Composable
internal fun MotionStudioScreen(a: MainActivity, back: () -> Unit) {
    val selectedPreset = MotionPresetCatalog.get(a.motionPresetId)
    var previewRun by rememberSaveable { mutableStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(previewRun, selectedPreset.id, a.power, a.systemMotionDisabled) {
        if (previewRun > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                animationSpec = if (a.reducedMotion) snap() else tween(a.motionDuration(420), easing = FastOutSlowInEasing)
            )
        }
    }
    val colors = MaterialTheme.colorScheme

    FocusedTheme(a) {
    FocusedPage("Animations", "Choose how pages and controls move.", onBack=back) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            Modifier.fillMaxWidth().testTag("motion_studio_live_preview"),
            shape = RoundedCornerShape(26.dp),
            color = colors.surfaceVariant.copy(alpha = .62f),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .58f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(uiString(R.string.preview), fontSize = 13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        Text(uiString(R.string.opening_the_app_drawer), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    }
                        Text(uiText(selectedPreset.name), Modifier.clip(CircleShape).background(colors.primary.copy(alpha = .15f)).padding(horizontal = 11.dp, vertical = 7.dp), fontSize = 13.sp, color = colors.primary)
                }
                MotionDrawerExample(progress.value, a.motionIntensity, Modifier.fillMaxWidth().height(150.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(uiText(selectedPreset.example), Modifier.weight(1f).padding(end = 10.dp), fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)
                    Button(onClick = { previewRun++ }, modifier = Modifier.testTag("motion_studio_preview_button")) {
                        Text(uiString(R.string.replay))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(uiString(R.string.customize), fontSize = 13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, color = colors.primary)
            Text(uiString(R.string.adjust_this_motion_style), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(uiString(R.string.your_performance_limit_and_android_s_reduced_motion_setting), fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)
        }
        Surface(
            shape = RoundedCornerShape(21.dp), color = colors.surfaceVariant.copy(alpha = .52f),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(uiString(R.string.transition_length), fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("${(a.motionDurationScale * 100).toInt()}%", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
                LiquidGlassSlider(
                    value = a.motionDurationScale,
                    onValueChange = { a.setMotionTuning(duration = it, intensity = a.motionIntensityScale) },
                    valueRange = .5f..1.5f, steps = 9,
                    modifier = Modifier.semantics{contentDescription=uiString(R.string.transition_length)}.testTag("motion_studio_duration_slider")
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(uiString(R.string.movement_distance), fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("${(a.motionIntensityScale * 100).toInt()}%", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
                LiquidGlassSlider(
                    value = a.motionIntensityScale,
                    onValueChange = { a.setMotionTuning(duration = a.motionDurationScale, intensity = it) },
                    valueRange = .25f..1.5f, steps = 4,
                    modifier = Modifier.semantics{contentDescription=uiString(R.string.movement_distance)}.testTag("motion_studio_intensity_slider")
                )
                TextButton(onClick = { a.setMotionTuning(1f, 1f) }, modifier = Modifier.align(Alignment.End).testTag("motion_studio_reset_tuning")) {
                    Text(uiString(R.string.reset_tuning))
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(uiString(R.string.n_10_presets), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(uiString(R.string.tap_any_look_to_apply_it_right_away), fontSize = 13.sp, color = colors.onSurfaceVariant)
            Text(uiString(R.string.card_spacing_shows_movement_the_lower_bar_shows_speed), fontSize=13.sp, color = colors.onSurfaceVariant.copy(alpha = .82f))
        }

        MotionPresetCatalog.presets.forEach { preset ->
            val active = preset.id == selectedPreset.id
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .selectable(selected = active, role = Role.RadioButton, onClick = { a.setMotionPreset(preset.id) })
                    .semantics { contentDescription = "${uiText(preset.name)}. ${uiText(preset.description)} ${uiString(R.string.motion_example_label)}: ${uiText(preset.example)}" }
                    .testTag("motion_preset_${preset.id}"),
                shape = RoundedCornerShape(22.dp),
                color = if (active) colors.primary.copy(alpha = .15f) else colors.surfaceVariant.copy(alpha = .55f),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (active) colors.primary.copy(alpha = .72f) else colors.outlineVariant.copy(alpha = .45f))
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MotionPresetSample(preset, a.power, a.systemMotionDisabled, Modifier.size(width = 62.dp, height = 54.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(uiText(preset.name), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            if (active) Text(uiString(R.string.selected), fontSize=13.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                        Text(uiText(preset.description), fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)
                        Text("${uiString(R.string.motion_example_label)} · ${uiText(preset.example)}", fontSize=13.sp, lineHeight = 15.sp, color = colors.onSurfaceVariant.copy(alpha = .88f))
                    }
                }
            }
        }

        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surfaceVariant.copy(alpha = .45f)
        ) {
            Text(
                when {
                    a.systemMotionDisabled -> uiString(R.string.android_animations_are_off_so_kabirui_keeps_moti_af168fd8)
                    a.power <= 1 -> uiString(R.string.performance_score_is_1_static_your_preset_is_sav_3f7920e6)
                    else -> uiFormat(R.string.motion_score_description, "score" to a.power)
                },
                Modifier.padding(14.dp), fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}
    }
    }

@Composable
private fun MotionDrawerExample(progress: Float, intensity: Float, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val previewInk=Color.White
    val canvas = KabirDesign.chromeBackground
    Canvas(modifier.clip(RoundedCornerShape(20.dp)).background(canvas).semantics {
        contentDescription = uiString(R.string.app_drawer_preview_the_selected_preset_controls_the_drawer_m)
    }) {
        val w = size.width
        val h = size.height
        drawRoundRect(KabirDesign.chromeRaised, Offset(w * .06f, h * .12f), Size(w * .88f, h * .76f), CornerRadius(h * .09f))
        drawRoundRect(Color(0xFF303030), Offset(w * .12f, h * .20f), Size(w * .76f, h * .11f), CornerRadius(h * .04f))
        val iconColors = KabirDesign.monochromeAccents
        iconColors.forEachIndexed { index, color ->
            val x = w * (.20f + index * .20f)
            drawCircle(color.copy(alpha = 1f - progress * .72f), h * .045f, Offset(x, h * .64f))
            drawRoundRect(previewInk.copy(alpha = (1f - progress * .65f) * .55f), Offset(x - w * .045f, h * .72f), Size(w * .09f, h * .025f), CornerRadius(h * .02f))
        }
        val reveal = (.62f + .38f * intensity.coerceIn(0f, 1f)) * progress
        val panelLeft = w * (.96f - .48f * reveal)
        drawRoundRect(KabirDesign.chromeSurface.copy(alpha = .98f * progress), Offset(panelLeft, h * .08f), Size(w * .48f, h * .84f), CornerRadius(h * .08f))
        drawRoundRect(primary.copy(alpha = .36f * progress), Offset(panelLeft + w * .05f, h * .16f), Size(w * .37f, h * .12f), CornerRadius(h * .04f))
        for (index in 0..5) {
            val col = index % 3
            val row = index / 3
            val cx = panelLeft + w * (.10f + col * .13f)
            val cy = h * (.42f + row * .25f)
            drawCircle(iconColors[index % iconColors.size].copy(alpha = progress), h * .045f, Offset(cx, cy))
            drawRoundRect(previewInk.copy(alpha = .42f * progress), Offset(cx - w * .045f, cy + h * .065f), Size(w * .09f, h * .022f), CornerRadius(h * .02f))
        }
    }
}

@Composable
internal fun MotionPresetSample(preset: MotionPreset, power: Int, systemMotionDisabled: Boolean, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val previewInk=Color.White
    val intensity = MotionPresetCatalog.effectiveIntensity(preset.id, power, systemMotionDisabled)
    val speed = (1.35f / preset.durationScale.coerceAtLeast(.1f)).coerceIn(.42f, 1f)
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(KabirDesign.chromeBackground).semantics {
        contentDescription = "${uiText(preset.name)} ${uiFormat(R.string.motion_score_description, "score" to power)}"
    }) {
        val centerY = size.height * .39f
        val travel = size.width * .12f * intensity
        for (index in 0..2) {
            val x = size.width * (.22f + index * .23f) + travel * (index - 1)
            val alpha = .24f + intensity * .34f
            drawRoundRect(primary.copy(alpha = alpha), Offset(x - size.width * .10f, centerY - size.height * .20f), Size(size.width * .20f, size.height * .42f), CornerRadius(size.width * .06f))
        }
        drawRoundRect(previewInk.copy(alpha = .13f), Offset(size.width * .12f, size.height * .78f), Size(size.width * .76f, size.height * .07f), CornerRadius(size.height))
        drawRoundRect(primary.copy(alpha = .9f), Offset(size.width * .12f, size.height * .78f), Size(size.width * .76f * speed, size.height * .07f), CornerRadius(size.height))
    }
}

@Composable
internal fun MotionStudioMarketPreview() {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(uiString(R.string.kabirui_apps), fontSize=13.sp, letterSpacing = 2.sp, color = colors.primary)
        Text(uiString(R.string.motion_studio_2), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        Text(uiString(R.string.ten_ways_to_make_the_launcher_feel_like_yours), fontSize = 14.sp, color = colors.onSurfaceVariant)
        Surface(shape = RoundedCornerShape(26.dp), color = colors.surfaceVariant.copy(alpha = .64f)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(uiString(R.string.live_preview_app_drawer), fontSize=13.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                MotionDrawerExample(1f, MotionPresetCatalog.effectiveIntensity("balanced", 80, false), Modifier.fillMaxWidth().height(190.dp))
                Text(uiString(R.string.balanced), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text(uiString(R.string.a_steady_pace_with_comfortable_movement), fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
        }
        MotionPresetCatalog.presets.take(5).forEach { preset ->
            Surface(shape = RoundedCornerShape(17.dp), color = colors.surfaceVariant.copy(alpha = .5f)) {
                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MotionPresetSample(preset, 80, false, Modifier.size(48.dp, 40.dp))
                    Column {
                        Text(uiText(preset.name), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text(uiText(preset.example), fontSize=13.sp, lineHeight = 15.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        Text(uiString(R.string.quiet_gentle_soft_balanced_quick_float_focus_bright_bold_cla), fontSize=13.sp, lineHeight = 15.sp, color = colors.onSurfaceVariant)
    }
}
