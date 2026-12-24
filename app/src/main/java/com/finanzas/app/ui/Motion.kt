package com.finanzas.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/** Resortes de la app: rápidos y suaves, sin rebote exagerado. */
object Motion {
    fun <T> bouncy() = spring<T>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    fun <T> smooth() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    fun <T> counter() = tween<T>(durationMillis = 750, easing = FastOutSlowInEasing)
}

/** Clic con un pequeño "hundimiento" elástico al presionar (y opcionalmente mantener presionado). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.pressable(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, Motion.bouncy(), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source,
            indication = androidx.compose.material3.ripple(),
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/** Monto que "cuenta" hasta el nuevo valor cuando cambia (y al aparecer). */
@Composable
fun AnimatedMoney(
    cents: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    showSign: Boolean = true,
    prefix: String = "",
) {
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(0L) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(cents) {
        val current = countUp(from, to, progress.value)
        from = current
        to = cents
        progress.snapTo(0f)
        progress.animateTo(1f, Motion.counter())
    }
    // En Double: con Float los montos grandes perdían precisión y salían con centavos equivocados.
    val shown = countUp(from, to, progress.value)
    // Si no cabe a lo ancho se achica la letra, para que nunca salga cortado.
    var scale by remember(cents, style) { mutableFloatStateOf(1f) }
    val base = style.money()
    Text(
        prefix + (if (showSign && shown < 0) "-" else "") + formatMoney(shown),
        modifier = modifier,
        style = if (scale < 1f && base.fontSize.isSp) base.copy(fontSize = base.fontSize * scale) else base,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { if (it.didOverflowWidth && scale > 0.5f) scale *= 0.94f },
    )
}

/** Valor intermedio de la animación; al terminar es exactamente [to]. */
internal fun countUp(from: Long, to: Long, progress: Float): Long =
    if (progress >= 1f) to else from + ((to - from) * progress.toDouble()).toLong()
