package me.mudkip.moememos.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.onEach
import me.mudkip.moememos.data.model.DisplaySettings
import me.mudkip.moememos.data.model.displaySettings

// Last settings seen by this process, so a newly opened page does not flash the default layout
// before the data store emits.
@Volatile
private var lastKnownSettings = DisplaySettings()

@Composable
fun rememberDisplaySettings(): State<DisplaySettings> {
    val context = LocalContext.current
    val flow = remember(context) {
        context.displaySettings.onEach { lastKnownSettings = it }
    }
    return flow.collectAsStateWithLifecycle(initialValue = lastKnownSettings)
}

/** Scales all text in [content] by [percent], on top of the system font size. */
@Composable
fun ScaledText(percent: Int, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val density = remember(base, percent) {
        if (percent == 100) base else ScaledFontDensity(base, percent / 100f)
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

/**
 * Goes through [base] for the conversions rather than using `Density(density, fontScale)`, which
 * would drop the non-linear font scaling Android applies at large system font sizes.
 */
internal data class ScaledFontDensity(private val base: Density, private val scale: Float) : Density {
    override val density: Float get() = base.density
    override val fontScale: Float get() = base.fontScale * scale

    override fun TextUnit.toDp(): Dp {
        val unscaled = this
        return with(base) { unscaled.toDp() } * scale
    }

    override fun Dp.toSp(): TextUnit {
        val unscaled = this / scale
        return with(base) { unscaled.toSp() }
    }
}
