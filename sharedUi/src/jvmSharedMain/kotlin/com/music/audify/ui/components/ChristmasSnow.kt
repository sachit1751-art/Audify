package com.music.audify.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Snowflake(
    val x: Float,
    val startY: Float,
    val radius: Float,
    val alpha: Float,
    val drift: Float,
    val fallSpeed: Float,
    val phase: Float,
    /** 0 = soft snow dot, 1 = six-armed crystal, 2 = four-point sparkle. */
    val shape: Int,
)

private val HOME_SNOWFLAKES = listOf(
    // Small, slow flakes sit farther back; larger crystals drift in the foreground.
    Snowflake(0.03f, 0.02f, 1.5f, 0.15f, 5f, 0.72f, 0.2f, 0),
    Snowflake(0.08f, 0.58f, 2.7f, 0.25f, 12f, 1.08f, 1.8f, 1),
    Snowflake(0.13f, 0.27f, 1.8f, 0.18f, 7f, 0.82f, 2.4f, 0),
    Snowflake(0.18f, 0.84f, 2.4f, 0.23f, 14f, 1.16f, 4.1f, 2),
    Snowflake(0.23f, 0.13f, 3.1f, 0.29f, 10f, 0.94f, 2.9f, 1),
    Snowflake(0.28f, 0.69f, 1.3f, 0.14f, 6f, 0.70f, 0.7f, 0),
    Snowflake(0.33f, 0.38f, 2.3f, 0.22f, 15f, 1.12f, 3.4f, 2),
    Snowflake(0.38f, 0.91f, 1.7f, 0.17f, 8f, 0.78f, 1.1f, 0),
    Snowflake(0.43f, 0.19f, 2.8f, 0.25f, 11f, 1.02f, 5.2f, 1),
    Snowflake(0.48f, 0.51f, 1.4f, 0.15f, 5f, 0.74f, 2.1f, 0),
    Snowflake(0.53f, 0.75f, 2.5f, 0.23f, 13f, 1.14f, 4.7f, 2),
    Snowflake(0.58f, 0.33f, 3.0f, 0.28f, 16f, 1.06f, 3.8f, 1),
    Snowflake(0.63f, 0.06f, 1.6f, 0.16f, 7f, 0.76f, 0.8f, 0),
    Snowflake(0.68f, 0.62f, 2.6f, 0.24f, 12f, 1.10f, 2.7f, 2),
    Snowflake(0.73f, 0.42f, 1.5f, 0.16f, 6f, 0.72f, 5.5f, 0),
    Snowflake(0.78f, 0.16f, 2.9f, 0.27f, 14f, 1.18f, 1.4f, 1),
    Snowflake(0.83f, 0.82f, 1.8f, 0.18f, 8f, 0.84f, 4.3f, 0),
    Snowflake(0.88f, 0.47f, 2.4f, 0.22f, 13f, 1.04f, 0.4f, 2),
    Snowflake(0.93f, 0.28f, 1.4f, 0.15f, 6f, 0.74f, 3.2f, 0),
    Snowflake(0.98f, 0.71f, 3.0f, 0.28f, 15f, 1.16f, 5.1f, 1),
    Snowflake(0.05f, 0.91f, 2.0f, 0.19f, 9f, 0.88f, 2.2f, 2),
    Snowflake(0.21f, 0.48f, 1.2f, 0.13f, 5f, 0.68f, 5.7f, 0),
    Snowflake(0.36f, 0.03f, 2.1f, 0.20f, 10f, 0.96f, 1.6f, 1),
    Snowflake(0.51f, 0.60f, 1.3f, 0.14f, 6f, 0.72f, 4.8f, 0),
    Snowflake(0.67f, 0.88f, 2.2f, 0.21f, 11f, 1.00f, 0.9f, 2),
    Snowflake(0.82f, 0.05f, 1.3f, 0.14f, 5f, 0.70f, 3.7f, 0),
    Snowflake(0.96f, 0.95f, 2.0f, 0.19f, 10f, 0.92f, 2.6f, 1),
)

/** Slow, varied snowfall for the app's shared main-page layer. */
@Composable
fun ChristmasSnowfallLayer(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    if (animate) {
        val transition = rememberInfiniteTransition(label = "christmas-snowfall")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "christmas-snowfall-progress",
        )
        Canvas(modifier = modifier) { drawSnowflakes(progress) }
    } else {
        Canvas(modifier = modifier) { drawSnowflakes(0f) }
    }
}

/** A sculpted snowbank along the top edge of the floating navigation bar. */
@Composable
fun ChristmasSnowRidge(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    Canvas(modifier = modifier) {
        drawChristmasSnowRidge(alpha, size.height)
    }
}

/** Paints a detailed snow lip over glass without changing the surface's measurement. */
fun Modifier.christmasSnowRidgeOverlay(
    alpha: Float = 0.98f,
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    behindContent: Boolean = false,
): Modifier = drawWithContent {
    val offset = topInset.toPx().coerceAtLeast(0f)
    val ridgeHeight = 20.dp.toPx().coerceAtMost((size.height - offset).coerceAtLeast(0f))
    if (behindContent) {
        withTransform({ translate(top = offset) }) {
            drawChristmasSnowRidge(alpha, ridgeHeight)
        }
        drawContent()
    } else {
        drawContent()
        // A fine icy edge carries the snow around the pill's shoulders instead
        // of leaving the top ridge looking like a detached strip. Keep it light
        // so the glass, labels and touch targets remain visually dominant.
        val edgeInset = 0.8.dp.toPx()
        val corner = (size.height / 2f).coerceAtMost(30.dp.toPx())
        drawRoundRect(
            color = Color.White.copy(alpha = 0.30f * alpha),
            topLeft = Offset(edgeInset, edgeInset),
            size = androidx.compose.ui.geometry.Size(
                (size.width - edgeInset * 2f).coerceAtLeast(0f),
                (size.height - edgeInset * 2f).coerceAtLeast(0f),
            ),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 1.dp.toPx()),
        )
        withTransform({ translate(top = offset) }) {
            drawChristmasSnowRidge(alpha, ridgeHeight)
        }
    }
}

/** Adds a restrained icy perimeter to the classic (non-glass) navigation pill. */
fun Modifier.christmasSnowPillEdgeOverlay(alpha: Float = 0.30f): Modifier = drawWithContent {
    drawContent()
    val inset = 0.8.dp.toPx()
    val corner = (size.height / 2f).coerceAtMost(30.dp.toPx())
    drawRoundRect(
        color = Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
        topLeft = Offset(inset, inset),
        size = androidx.compose.ui.geometry.Size(
            (size.width - inset * 2f).coerceAtLeast(0f),
            (size.height - inset * 2f).coerceAtLeast(0f),
        ),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 1.dp.toPx()),
    )
}

internal fun DrawScope.drawChristmasSnowRidge(alpha: Float, ridgeHeight: Float) {
    if (size.width <= 0f || ridgeHeight <= 0f) return

    val width = size.width
    val height = ridgeHeight

    // The upper contour has several soft mounds like packed snow, rather than
    // the repeated shallow wave of a generic divider.
    val crest = Path().apply {
        moveTo(0f, height * 0.59f)
        cubicTo(width * 0.025f, height * 0.50f, width * 0.045f, height * 0.10f, width * 0.11f, height * 0.16f)
        cubicTo(width * 0.16f, height * 0.02f, width * 0.20f, height * 0.18f, width * 0.24f, height * 0.27f)
        cubicTo(width * 0.29f, height * 0.36f, width * 0.32f, height * 0.12f, width * 0.39f, height * 0.24f)
        cubicTo(width * 0.44f, height * 0.33f, width * 0.47f, height * 0.40f, width * 0.52f, height * 0.32f)
        cubicTo(width * 0.57f, height * 0.23f, width * 0.59f, height * 0.12f, width * 0.64f, height * 0.21f)
        cubicTo(width * 0.70f, height * 0.33f, width * 0.72f, height * 0.04f, width * 0.78f, height * 0.12f)
        cubicTo(width * 0.84f, height * 0.19f, width * 0.86f, height * 0.35f, width * 0.91f, height * 0.28f)
        cubicTo(width * 0.96f, height * 0.21f, width * 0.98f, height * 0.38f, width, height * 0.43f)
    }

    val snowbank = Path().apply {
        addPath(crest)
        lineTo(width, height * 0.70f)
        cubicTo(width * 0.98f, height * 0.74f, width * 0.96f, height * 0.91f, width * 0.93f, height * 0.79f)
        cubicTo(width * 0.90f, height * 0.70f, width * 0.87f, height * 0.77f, width * 0.84f, height * 0.76f)
        cubicTo(width * 0.81f, height * 0.74f, width * 0.81f, height * 1.02f, width * 0.78f, height * 0.82f)
        cubicTo(width * 0.75f, height * 0.70f, width * 0.72f, height * 0.76f, width * 0.69f, height * 0.78f)
        cubicTo(width * 0.66f, height * 0.78f, width * 0.64f, height * 0.98f, width * 0.61f, height * 0.81f)
        cubicTo(width * 0.57f, height * 0.69f, width * 0.54f, height * 0.78f, width * 0.51f, height * 0.76f)
        cubicTo(width * 0.47f, height * 0.73f, width * 0.45f, height * 0.96f, width * 0.42f, height * 0.79f)
        cubicTo(width * 0.38f, height * 0.68f, width * 0.35f, height * 0.78f, width * 0.32f, height * 0.76f)
        cubicTo(width * 0.29f, height * 0.73f, width * 0.27f, height * 0.99f, width * 0.24f, height * 0.80f)
        cubicTo(width * 0.21f, height * 0.69f, width * 0.18f, height * 0.75f, width * 0.15f, height * 0.76f)
        cubicTo(width * 0.11f, height * 0.76f, width * 0.08f, height * 0.94f, width * 0.06f, height * 0.80f)
        cubicTo(width * 0.04f, height * 0.73f, width * 0.02f, height * 0.76f, 0f, height * 0.71f)
        close()
    }

    // A cool underside shadow gives the lip the raised, soft edge in the reference.
    val shadowOffset = 1.25.dp.toPx()
    withTransform({ translate(top = shadowOffset) }) {
        drawPath(snowbank, Color(0x665D8298).copy(alpha = alpha))
    }
    drawPath(
        path = snowbank,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = alpha),
                Color(0xFFF4FAFE).copy(alpha = alpha),
                Color(0xFFDCEEF8).copy(alpha = alpha),
                Color(0xFFB8D5E5).copy(alpha = alpha),
            ),
            startY = 0f,
            endY = height,
        ),
    )

    // Thin glossy highlight along the top of the bank.
    drawPath(
        path = crest,
        color = Color.White.copy(alpha = 0.94f * alpha),
        style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round),
    )

    // A few restrained glints catch the eye without turning the ridge into a trim line.
    drawCircle(Color.White.copy(alpha = 0.78f * alpha), 0.9.dp.toPx(), Offset(width * 0.18f, height * 0.30f))
    drawCircle(Color.White.copy(alpha = 0.68f * alpha), 0.7.dp.toPx(), Offset(width * 0.57f, height * 0.31f))
    drawCircle(Color.White.copy(alpha = 0.74f * alpha), 0.8.dp.toPx(), Offset(width * 0.88f, height * 0.30f))
}

private fun DrawScope.drawSnowflakes(progress: Float) {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    HOME_SNOWFLAKES.forEach { flake ->
        val travel = (flake.startY + progress * flake.fallSpeed) % 1.12f
        val y = travel * height - height * 0.04f
        val drift = sin((progress * 2f * PI.toFloat() * 0.85f) + flake.phase) * flake.drift.dp.toPx()
        val x = (flake.x * width + drift).coerceIn(3.dp.toPx(), (width - 3.dp.toPx()).coerceAtLeast(3.dp.toPx()))
        val fadeIn = (travel / 0.10f).coerceIn(0f, 1f)
        val fadeOut = ((1.12f - travel) / 0.12f).coerceIn(0f, 1f)
        val shimmer = 0.84f + sin(progress * 2f * PI.toFloat() + flake.phase) * 0.16f
        drawSnowflake(flake, Offset(x, y), progress, fadeIn * fadeOut * shimmer)
    }
}

private fun DrawScope.drawSnowflake(flake: Snowflake, center: Offset, progress: Float, opacity: Float) {
    val radius = flake.radius.dp.toPx()
    val snow = Color.White.copy(alpha = flake.alpha * opacity)
    val stroke = (0.78f).dp.toPx()
    val rotation = flake.phase + progress * 0.72f

    when (flake.shape) {
        0 -> {
            drawCircle(snow, radius, center)
            drawCircle(
                Color.White.copy(alpha = flake.alpha * 0.82f),
                radius * 0.34f,
                Offset(center.x - radius * 0.24f, center.y - radius * 0.28f),
            )
        }

        1 -> {
            // Three crossed axes make six arms; short forks make the silhouette read as snow.
            repeat(3) { axis ->
                val angle = rotation + axis * (PI.toFloat() / 3f)
                val dx = cos(angle) * radius
                val dy = sin(angle) * radius
                drawLine(
                    snow,
                    Offset(center.x - dx, center.y - dy),
                    Offset(center.x + dx, center.y + dy),
                    stroke,
                    StrokeCap.Round,
                )
                repeat(2) { side ->
                    val direction = if (side == 0) -1f else 1f
                    val branchCenter = Offset(
                        center.x + dx * direction * 0.56f,
                        center.y + dy * direction * 0.56f,
                    )
                    val outward = angle + if (direction > 0f) 0f else PI.toFloat()
                    listOf(-0.78f, 0.78f).forEach { branchAngle ->
                        val endAngle = outward + branchAngle
                        val branchLength = radius * 0.34f
                        drawLine(
                            snow,
                            branchCenter,
                            Offset(
                                branchCenter.x + cos(endAngle) * branchLength,
                                branchCenter.y + sin(endAngle) * branchLength,
                            ),
                            stroke,
                            StrokeCap.Round,
                        )
                    }
                }
            }
            drawCircle(snow, radius * 0.2f, center)
        }

        else -> {
            // A compact four-point sparkle, with a lighter diagonal cross.
            val axes = listOf(0f, PI.toFloat() / 4f, PI.toFloat() / 2f, PI.toFloat() * 0.75f)
            axes.forEachIndexed { index, angle ->
                val arm = if (index % 2 == 0) radius else radius * 0.66f
                drawLine(
                    snow,
                    Offset(center.x - cos(angle) * arm, center.y - sin(angle) * arm),
                    Offset(center.x + cos(angle) * arm, center.y + sin(angle) * arm),
                    stroke,
                    StrokeCap.Round,
                )
            }
            drawCircle(snow, radius * 0.24f, center)
        }
    }
}
