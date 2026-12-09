package app.liftbook.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import app.liftbook.ui.theme.LiftbookColors

/**
 * Content that glass surfaces blur. The source records its content into a layer; glass surfaces
 * draw that layer by reference, so scrolling updates the blur on the render thread without
 * re-recording the glass.
 */
@Stable
class Backdrop internal constructor() {
    // Each screen records into its own layer and glass blurs the newest one. A single shared layer
    // let a screen that was leaving overwrite the recording of the screen that replaced it.
    private val sources = mutableStateListOf<BackdropSource>()

    /** Read during draw, so glass redraws when the screen underneath changes. */
    internal val top: BackdropSource? get() = sources.lastOrNull()

    internal fun attach(source: BackdropSource) { sources += source }
    internal fun detach(source: BackdropSource) { sources -= source }
}

internal class BackdropSource(val layer: GraphicsLayer) {
    var origin = Offset.Zero
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop> { error("No Backdrop provided") }

@Composable
fun rememberBackdrop(): Backdrop = remember { Backdrop() }

/**
 * Records this content for [glass] surfaces. The [background] is painted into the recording: glass
 * draws the blurred copy on top of the real content, so the copy must be opaque to hide it.
 */
fun Modifier.backdropSource(backdrop: Backdrop, background: Color = LiftbookColors.Background): Modifier =
    this then BackdropSourceElement(backdrop, background)

/** Translucent, blurred surface over [backdrop]. */
fun Modifier.glass(
    backdrop: Backdrop,
    shape: Shape,
    tint: Color,
    blur: Dp,
): Modifier = this then GlassElement(backdrop, shape, tint, blur)

private data class BackdropSourceElement(
    val backdrop: Backdrop,
    val background: Color,
) : ModifierNodeElement<BackdropSourceNode>() {
    override fun create() = BackdropSourceNode(backdrop, background)
    override fun update(node: BackdropSourceNode) {
        node.backdrop = backdrop
        node.background = background
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "backdropSource"
    }
}

private class BackdropSourceNode(backdrop: Backdrop, var background: Color) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var source: BackdropSource? = null

    var backdrop: Backdrop = backdrop
        set(value) {
            if (value === field) return
            source?.let { field.detach(it); value.attach(it) }
            field = value
        }

    override fun onAttach() {
        source = BackdropSource(requireGraphicsContext().createGraphicsLayer()).also { backdrop.attach(it) }
    }

    override fun onDetach() {
        source?.let {
            backdrop.detach(it)
            requireGraphicsContext().releaseGraphicsLayer(it.layer)
        }
        source = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        source?.origin = coordinates.positionInRoot()
    }

    override fun ContentDrawScope.draw() {
        val layer = source?.layer ?: return drawContent()
        layer.record {
            drawRect(background)
            this@draw.drawContent()
        }
        drawLayer(layer)
    }
}

private data class GlassElement(
    val backdrop: Backdrop,
    val shape: Shape,
    val tint: Color,
    val blur: Dp,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(backdrop, shape, tint, blur)
    override fun update(node: GlassNode) {
        node.backdrop = backdrop
        node.shape = shape
        node.tint = tint
        node.blur = blur
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
    }
}

private class GlassNode(
    var backdrop: Backdrop,
    var shape: Shape,
    var tint: Color,
    var blur: Dp,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var blurLayer: GraphicsLayer? = null
    private var position = Offset.Zero
    private val clip = Path()

    override fun onAttach() {
        blurLayer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        blurLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        blurLayer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val p = coordinates.positionInRoot()
        if (p != position) {
            position = p
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        val layer = blurLayer
        val source = backdrop.top
        if (layer != null && source != null && size.minDimension > 0f) {
            // Blur a quarter-resolution copy: the result is smooth anyway and costs 1/16 of the fill.
            val small = IntSize(ceil(size.width * Downsample).toInt(), ceil(size.height * Downsample).toInt())
            val radius = blur.toPx() * Downsample
            layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            val offset = source.origin - position
            layer.record(small) {
                scale(Downsample, Downsample, pivot = Offset.Zero) {
                    translate(offset.x, offset.y) { drawLayer(source.layer) }
                }
            }
            clip.rewind()
            clip.addOutline(shape.createOutline(size, layoutDirection, this))
            clipPath(clip) {
                scale(1f / Downsample, 1f / Downsample, pivot = Offset.Zero) { drawLayer(layer) }
                drawRect(tint)
            }
        }
        drawContent()
    }
}

private const val Downsample = 0.25f
