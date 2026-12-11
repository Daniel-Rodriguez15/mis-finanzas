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
        val current = from + ((to - from) * progress.value).toLong()
        from = current
        to = cents
        progress.snapTo(0f)
        progress.animateTo(1f, Motion.counter())
    }
    val shown = from + ((to - from) * progress.value).toLong()
    Text(
        prefix + (if (showSign && shown < 0) "-" else "") + formatMoney(shown),
        modifier = modifier,
        style = style.money(),
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
    )
}
