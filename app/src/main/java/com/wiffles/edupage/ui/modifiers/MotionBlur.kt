package com.wiffles.edupage.ui.modifiers

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import org.intellij.lang.annotations.Language
import kotlin.math.abs

@Language("AGSL")
private const val SWIPE_BLUR_AGSL = """
    uniform shader composable;
    uniform float2 resolution;
    uniform float swipeVelocity;
    uniform float horizontal;

    half4 main(float2 fragCoord) {
        const int SAMPLES = 6;
        float magnitude = clamp(swipeVelocity * 14.0, -28.0, 28.0);

        // Fade the effect out towards the layer edges. The old shader clamped its
        // samples to the border, which repeated the edge pixel and smeared the
        // first row into whatever sits above the list (most visibly the timetable
        // day selector). A soft edge keeps headers and the viewport crisp.
        if (horizontal > 0.5) {
            float fade = max(20.0, resolution.x * 0.05);
            magnitude *= smoothstep(0.0, fade, fragCoord.x) *
                smoothstep(0.0, fade, resolution.x - fragCoord.x);
        } else {
            float fade = max(20.0, resolution.y * 0.05);
            magnitude *= smoothstep(0.0, fade, fragCoord.y) *
                smoothstep(0.0, fade, resolution.y - fragCoord.y);
        }

        if (abs(magnitude) < 0.1) {
            return composable.eval(fragCoord);
        }

        float2 maxCoord = resolution - 1.0;
        half4 color = half4(0.0);
        float totalWeight = 0.0;

        for (int i = 0; i < SAMPLES; i++) {
            float offset = (float(i) / float(SAMPLES - 1) - 0.5) * magnitude;
            float2 sampleCoord;
            if (horizontal > 0.5) {
                sampleCoord = float2(clamp(fragCoord.x + offset, 0.0, maxCoord.x), fragCoord.y);
            } else {
                sampleCoord = float2(fragCoord.x, clamp(fragCoord.y + offset, 0.0, maxCoord.y));
            }

            float weight = 1.0 - abs(offset / (abs(magnitude) + 0.001)) * 0.5;

            color += composable.eval(sampleCoord) * weight;
            totalWeight += weight;
        }

        return color / totalWeight;
    }
"""

fun Modifier.swipeMotionBlur(
    velocity: Float,
    enabled: Boolean = true,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    SwipeBlurEffect(modifier = this, velocity = velocity)
}

fun Modifier.transitionMotionBlur(progress01: Float): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    TransitionBlurEffect(modifier = this, progress01 = progress01)
}

/**
 * Motion blur for a live predictive-back gesture. [progress] is read in the draw phase, so the
 * shader follows the finger without recomposing the screen. Peaks mid-gesture like
 * [transitionMotionBlur] and disappears at both ends, and honours the predictive-back blur toggle.
 */
fun Modifier.predictiveBackMotionBlur(progress: () -> Float): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    val shader = remember { RuntimeShader(SWIPE_BLUR_AGSL) }
    graphicsLayer {
        if (!MotionBlurGate.forTransitions()) {
            renderEffect = null
            return@graphicsLayer
        }
        val p = progress().coerceIn(0f, 1f)
        val peak = p * (1f - p) * 4f
        if (peak > 0.02f) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("swipeVelocity", peak * 1.6f)
            shader.setFloatUniform("horizontal", 1.0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

@Composable
private fun TransitionBlurEffect(
    modifier: Modifier,
    progress01: Float,
): Modifier {
    if (!MotionBlurGate.forTransitions()) {
        return modifier
    }
    val shader = remember { RuntimeShader(SWIPE_BLUR_AGSL) }
    val peak = progress01 * (1f - progress01) * 4f

    return modifier.graphicsLayer {
        if (peak > 0.02f) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("swipeVelocity", peak * 1.6f)
            shader.setFloatUniform("horizontal", 1.0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

@Composable
fun <T> BlurStepTransition(
    targetState: T,
    isForward: (from: T, to: T) -> Boolean,
    durationMs: Int = 400,
    content: @Composable (T) -> Unit,
) {
    var renderState by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(targetState) }
    var dir by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(1) }
    var transitioning by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(targetState) {
        if (targetState == renderState) return@LaunchedEffect
        dir = if (isForward(renderState, targetState)) 1 else -1
        transitioning = true
        progress.snapTo(0f)
        progress.animateTo(1f, androidx.compose.animation.core.tween(durationMs))
        renderState = targetState
        transitioning = false
    }

    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        if (transitioning) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -dir * progress.value * size.width
                    }
                    .transitionMotionBlur(progress.value),
            ) {
                content(renderState)
            }
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dir * (1f - progress.value) * size.width
                    }
                    .transitionMotionBlur(progress.value),
            ) {
                content(targetState)
            }
        } else {
            content(renderState)
        }
    }
}

@Composable
fun OverlayTransition(
    visible: Boolean,
    motionBlur: Boolean = true,
    content: @Composable () -> Unit,
) {
    var rendered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(visible) }
    var closing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val progress = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible) {
        if (visible) {
            closing = false
            rendered = true
            // The overlays (Settings especially) compose a lot of content. Give that first
            // composition a frame while the panel is still parked off-screen, so the animation
            // starts from a steady frame instead of dropping the first few.
            withFrameNanos { }
            progress.animateTo(
                targetValue = 1f,
                // Essentials' push: the incoming panel springs in from a third of the width.
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
            )
        } else {
            closing = true
            // Essentials' pop: the panel springs fully out to the right while shrinking a touch.
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
            )
            rendered = false
            closing = false
        }
    }

    if (rendered) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    // Push enters from a third of the width; pop leaves across the whole width.
                    translationX = (1f - p) * size.width * (if (closing) 1f else 1f / 3f)
                    // Only the popped panel shrinks (to 0.95), matching Essentials' pop.
                    val scale = if (closing) 1f - (1f - p) * 0.05f else 1f
                    scaleX = scale
                    scaleY = scale
                    // The pop is a slide, not a fade: keep the panel fully opaque so the
                    // predictive-back preview hands off without the page washing out.
                    alpha = if (closing) 1f else p
                }
                .then(if (motionBlur) Modifier.transitionMotionBlur(progress.value) else Modifier),
        ) {
            content()
        }
    }
}

@Composable
private fun SwipeBlurEffect(
    modifier: Modifier,
    velocity: Float,
): Modifier {
    val shader = remember { RuntimeShader(SWIPE_BLUR_AGSL) }

    return modifier.graphicsLayer {
        val scaled = velocity * MotionBlurGate.scale
        // Below this the smear is invisible but the offscreen RenderEffect still
        // costs a full-viewport GPU pass, which is what made gentle scrolling feel
        // heavier than it should. Only pay for the effect when it can be seen.
        if (abs(scaled) > 0.12f) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("swipeVelocity", scaled)
            shader.setFloatUniform("horizontal", 1.0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

object MotionBlurGate {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    var scope: com.wiffles.edupage.data.MotionBlurScope =
        com.wiffles.edupage.data.MotionBlurScope.FULL

    @Volatile
    var scale: Float = 1.0f

    /** Separate from [enabled]: predictive-back blur can be turned off on its own. */
    @Volatile
    var backBlurEnabled: Boolean = true

    fun forTabs(): Boolean =
        enabled && (scope == com.wiffles.edupage.data.MotionBlurScope.FULL ||
            scope == com.wiffles.edupage.data.MotionBlurScope.TABS)

    fun forChrome(): Boolean =
        enabled && scope == com.wiffles.edupage.data.MotionBlurScope.FULL

    /** Transition/back-gesture blur uses its own toggle, not the scroll-blur scope. */
    fun forTransitions(): Boolean = backBlurEnabled
}

fun Modifier.scrollMotionBlur(
    scrollState: ScrollState,
    enabled: Boolean = true,
    horizontal: Boolean = false,
    resetKey: Any? = null,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    val animatedVelocity = remember { Animatable(0f) }

    LaunchedEffect(scrollState, resetKey) {
        // A content swap (a new day, refreshed grades) can move the list index in
        // one frame. Restart the tracker from the new position instead of reading
        // that jump as a fling, which used to produce a violent one-frame blur.
        animatedVelocity.snapTo(0f)
        // The tracker used to spin a frame callback for the whole lifetime of the
        // screen, doing arithmetic every 16 ms while the user was not scrolling.
        // Now it simply sleeps until a scroll actually starts.
        snapshotFlow { scrollState.isScrollInProgress }.collectLatest { scrolling ->
            if (!scrolling) {
                animatedVelocity.animateTo(0f, tween(70))
                return@collectLatest
            }
            var prevValue = scrollState.value
            var prevTimeNanos = 0L
            while (isActive) {
                var next = 0f
                withFrameNanos { frameTimeNanos ->
                    val current = scrollState.value
                    if (prevTimeNanos != 0L) {
                        val dtMs = (frameTimeNanos - prevTimeNanos) / 1_000_000.0f
                        if (dtMs in 1f..100f) {
                            val delta = (current - prevValue).toFloat()
                            val target = (delta / dtMs).coerceIn(-3f, 3f)
                            next = if (abs(delta) > 0.1f && abs(delta) < 320f) {
                                animatedVelocity.value * 0.35f + target * 0.65f
                            } else {
                                val decayed = animatedVelocity.value * 0.45f
                                if (abs(decayed) < 0.01f) 0f else decayed
                            }
                        }
                    }
                    prevValue = current
                    prevTimeNanos = frameTimeNanos
                }
                animatedVelocity.snapTo(next)
            }
        }
    }

    ScrollBlurEffect(modifier = this, animatedVelocity = animatedVelocity, horizontal = horizontal)
}

fun Modifier.scrollMotionBlur(
    lazyListState: LazyListState,
    enabled: Boolean = true,
    horizontal: Boolean = false,
    resetKey: Any? = null,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    val animatedVelocity = remember { Animatable(0f) }

    LaunchedEffect(lazyListState, resetKey) {
        animatedVelocity.snapTo(0f)
        // Idle lists cost nothing: wait for a real scroll instead of polling the
        // list position on every frame while the user is just reading.
        snapshotFlow { lazyListState.isScrollInProgress }.collectLatest { scrolling ->
            if (!scrolling) {
                animatedVelocity.animateTo(0f, tween(70))
                return@collectLatest
            }
            var prevIndex = lazyListState.firstVisibleItemIndex
            var prevOffset = lazyListState.firstVisibleItemScrollOffset
            var prevTimeNanos = 0L
            while (isActive) {
                var next = 0f
                withFrameNanos { frameTimeNanos ->
                    val currentIndex = lazyListState.firstVisibleItemIndex
                    val currentOffset = lazyListState.firstVisibleItemScrollOffset
                    if (prevTimeNanos != 0L) {
                        val dtMs = (frameTimeNanos - prevTimeNanos) / 1_000_000.0f
                        if (dtMs in 1f..100f) {
                            val totalDelta = ((currentIndex - prevIndex) * 80f) +
                                (currentOffset - prevOffset)
                            val target = (totalDelta / dtMs).coerceIn(-3f, 3f)
                            next = if (abs(totalDelta) > 0.1f && abs(totalDelta) < 320f) {
                                animatedVelocity.value * 0.35f + target * 0.65f
                            } else {
                                val decayed = animatedVelocity.value * 0.45f
                                if (abs(decayed) < 0.01f) 0f else decayed
                            }
                        }
                    }
                    prevIndex = currentIndex
                    prevOffset = currentOffset
                    prevTimeNanos = frameTimeNanos
                }
                animatedVelocity.snapTo(next)
            }
        }
    }

    ScrollBlurEffect(modifier = this, animatedVelocity = animatedVelocity, horizontal = horizontal)
}

@Composable
private fun ScrollBlurEffect(
    modifier: Modifier,
    animatedVelocity: Animatable<Float, *>,
    horizontal: Boolean,
): Modifier {
    val shader = remember { RuntimeShader(SWIPE_BLUR_AGSL) }

    return modifier.graphicsLayer {
        val vel = animatedVelocity.value * MotionBlurGate.scale * if (horizontal) 1f else -1f
        if (abs(vel) > 0.05f) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("swipeVelocity", vel)
            shader.setFloatUniform("horizontal", if (horizontal) 1.0f else 0.0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

