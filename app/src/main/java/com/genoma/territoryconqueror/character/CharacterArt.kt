package com.genoma.territoryconqueror.character

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A character's picture, read from an SVG file in `assets/characters`. Pure data: the same art is
 * drawn by the game renderer and by the menus (see [CharacterSprite]).
 *
 * ### Drawing your own
 * Any drawing program or a text editor will do. The rules:
 * - Draw on a 100 x 100 square. Shapes: `path`, `circle`, `ellipse`, `rect`, in groups if you like
 *   (no transforms, gradients or text).
 * - Paint the body in these three blues and they become the player's own colour in the game:
 *   [BASE] `#36A9F7`, [LIGHT] `#9BD4FB`, [DARK] `#2A74B0`. Every other colour stays as it is.
 * - Put the eyes in `<g id="eyes">` and, inside it, the pupils in `<g id="pupils">`: they look where
 *   the player is going.
 * - Or draw the character from above, facing right, and add `data-turns="true"` to the `svg` tag:
 *   then the whole picture turns instead.
 *
 * Then add the file's name to [GameCharacters] and a price to `StoreCatalog`.
 */
class CharacterArt(val layers: List<Layer>, val turns: Boolean) {

    /** What a layer does when the character looks around. */
    enum class Part { BODY, EYES, PUPILS }

    /** One shape: an outline in SVG path syntax with its colours (packed ARGB, or null for none). */
    class Layer(
        val path: String,
        val fill: Int?,
        val stroke: Int?,
        val strokeWidth: Float,
        val opacity: Float,
        val part: Part,
    )

    companion object {
        const val SIZE = 100f
        const val BASE = 0xFF36A9F7.toInt()
        const val LIGHT = 0xFF9BD4FB.toInt()
        const val DARK = 0xFF2A74B0.toInt()

        /** @throws IllegalArgumentException if the file uses something this small reader does not know. */
        fun parse(svg: InputStream): CharacterArt {
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg).documentElement
            require(root.tagName == "svg") { "Not an SVG file" }
            val layers = ArrayList<Layer>()
            readChildren(root, Part.BODY, layers)
            require(layers.isNotEmpty()) { "Nothing to draw" }
            return CharacterArt(layers, turns = root.getAttribute("data-turns") == "true")
        }

        private fun readChildren(parent: Element, part: Part, out: MutableList<Layer>) {
            var node: Node? = parent.firstChild
            while (node != null) {
                if (node is Element) read(node, part, out)
                node = node.nextSibling
            }
        }

        private fun read(e: Element, part: Part, out: MutableList<Layer>) {
            require(!e.hasAttribute("transform")) { "Transforms are not supported" }
            if (e.tagName == "g") {
                val inner = when (e.getAttribute("id")) {
                    "eyes" -> Part.EYES
                    "pupils" -> Part.PUPILS
                    else -> part
                }
                readChildren(e, inner, out)
                return
            }
            if (e.tagName == "title" || e.tagName == "desc") return
            out += Layer(
                path = outlineOf(e),
                fill = color(e.getAttribute("fill").ifEmpty { "#000000" }), // SVG's default is black
                stroke = color(e.getAttribute("stroke").ifEmpty { "none" }),
                strokeWidth = e.number("stroke-width", 1f),
                opacity = e.number("opacity", 1f),
                part = part,
            )
        }

        private fun outlineOf(e: Element): String = when (e.tagName) {
            "path" -> e.getAttribute("d").also { require(it.isNotBlank()) { "A path without d" } }
            "circle" -> e.number("r").let { ellipse(e.number("cx"), e.number("cy"), it, it) }
            "ellipse" -> ellipse(e.number("cx"), e.number("cy"), e.number("rx"), e.number("ry"))
            "rect" -> roundRect(e.number("x"), e.number("y"), e.number("width"), e.number("height"), e.number("rx", 0f))
            else -> throw IllegalArgumentException("<${e.tagName}> is not supported")
        }

        private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): String =
            "M${cx - rx},$cy A$rx,$ry 0 1,1 ${cx + rx},$cy A$rx,$ry 0 1,1 ${cx - rx},$cy Z"

        private fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float): String =
            "M${x + r},$y L${x + w - r},$y A$r,$r 0 0,1 ${x + w},${y + r} L${x + w},${y + h - r} A$r,$r 0 0,1 ${x + w - r},${y + h} " +
                "L${x + r},${y + h} A$r,$r 0 0,1 $x,${y + h - r} L$x,${y + r} A$r,$r 0 0,1 ${x + r},$y Z"

        private fun Element.number(name: String, default: Float? = null): Float {
            val text = getAttribute(name)
            if (text.isEmpty() && default != null) return default
            return requireNotNull(text.toFloatOrNull()) { "<$tagName> needs a number for $name" }
        }

        private fun color(text: String): Int? {
            if (text == "none") return null
            require(text.length == 7 && text[0] == '#') { "Colours must look like #RRGGBB, not $text" }
            return text.substring(1).toInt(16) or 0xFF000000.toInt()
        }
    }
}
