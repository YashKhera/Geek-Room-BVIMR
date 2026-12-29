package com.example.ui.room

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.ui.theme.RoomPaint
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class RoomSpot { PEOPLE, EVENTS, PROJECTS }

private const val WALL = 6.2f
private const val COLUMNS = 8
private const val MAX_HOOKS = 40

/**
 * The same camera as scene/room.js, so the flat picture and the 3D room line up exactly.
 * Coordinates run from the back corner: x along the banner wall, z along the tag wall, y up.
 */
private class RoomView(private val size: Size) {
    val unit = size.height / (2f * max(7.5f * size.height / size.width, 6.75f))

    fun at(x: Float, y: Float, z: Float): Offset {
        val across = (x - z) / sqrt(2f)
        val up = (y - 2.9f) * 0.866f - (x + z - 10f) * 0.3536f
        return Offset(size.width / 2f + across * unit, size.height / 2f - up * unit)
    }
}

private fun inside(point: Offset, corners: List<Offset>): Boolean {
    var hit = false
    var previous = corners.last()
    for (corner in corners) {
        if ((corner.y > point.y) != (previous.y > point.y) &&
            point.x < (previous.x - corner.x) * (point.y - corner.y) / (previous.y - corner.y) + corner.x
        ) hit = !hit
        previous = corner
    }
    return hit
}

/** What a tap landed on: the bench is in front of the walls, so it is checked first. */
fun roomSpotAt(point: Offset, size: Size): RoomSpot? {
    val view = RoomView(size)
    val bench = listOf(
        view.at(3f, 3.2f, .75f), view.at(9.4f, 3.2f, .75f), view.at(9.4f, 1.9f, .75f),
        view.at(9.4f, 1.9f, 3.65f), view.at(3f, 1.9f, 3.65f), view.at(3f, 3.2f, 3.65f)
    )
    val tagWall = listOf(view.at(0f, WALL, 0f), view.at(0f, WALL, 10f), view.at(0f, 0f, 10f), view.at(0f, 0f, 0f))
    val bannerWall = listOf(view.at(0f, WALL, 0f), view.at(10f, WALL, 0f), view.at(10f, 0f, 0f), view.at(0f, 0f, 0f))
    return when {
        inside(point, bench) -> RoomSpot.PROJECTS
        inside(point, tagWall) -> RoomSpot.PEOPLE
        inside(point, bannerWall) -> RoomSpot.EVENTS
        else -> null
    }
}

/** Night colours of the walls and floor, as the 3D room's dimmer light leaves them. */
private val NightWallLeft = Color(0xFF2C5363)
private val NightWallRight = Color(0xFF356273)
private val NightFloor = Color(0xFF5D1F18)

/** The room as a flat drawing: shown while the 3D one loads, and instead of it on phones that cannot run it. */
@Composable
fun RoomPicture(data: RoomData, night: Boolean, modifier: Modifier = Modifier) {
    val writer = rememberTextMeasurer(cacheSize = MAX_HOOKS + ROOM_BANNERS)
    Canvas(modifier) {
        val view = RoomView(size)
        fun shaded(color: Color, dim: Float) = lerp(color, Color(0xFF1C0510), dim)
        fun paint(color: Color, dim: Float = 0f) = shaded(color, dim + if (night) .16f else 0f)

        fun face(color: Color, points: List<Offset>) {
            drawPath(Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }, color)
        }

        fun box(color: Color, x: Float, y: Float, z: Float, w: Float, h: Float, d: Float) {
            face(shaded(color, .22f), listOf(view.at(x, y, z + d), view.at(x + w, y, z + d), view.at(x + w, y + h, z + d), view.at(x, y + h, z + d)))
            face(shaded(color, .10f), listOf(view.at(x + w, y, z), view.at(x + w, y, z + d), view.at(x + w, y + h, z + d), view.at(x + w, y + h, z)))
            face(color, listOf(view.at(x, y + h, z), view.at(x + w, y + h, z), view.at(x + w, y + h, z + d), view.at(x, y + h, z + d)))
        }

        /** Anything round and upright: a stool, the lamp. Seen from here a flat circle is half as tall as it is wide. */
        fun drum(color: Color, x: Float, y: Float, z: Float, bottom: Float, top: Float, h: Float) {
            val low = view.at(x, y, z)
            val high = view.at(x, y + h, z)
            val wide = bottom * view.unit
            val narrow = top * view.unit
            val side = shaded(color, .16f)
            drawOval(side, Offset(low.x - wide, low.y - wide / 2), Size(wide * 2, wide))
            face(side, listOf(Offset(low.x - wide, low.y), Offset(high.x - narrow, high.y), Offset(high.x + narrow, high.y), Offset(low.x + wide, low.y)))
            drawOval(color, Offset(high.x - narrow, high.y - narrow / 2), Size(narrow * 2, narrow))
        }

        /** Letters lying flat on a wall. [lean] is -1 on the tag wall and 1 on the banner wall. */
        fun write(text: String, middle: Offset, height: Float, lean: Int, color: Color) {
            val words = writer.measure(text, TextStyle(color = color, fontSize = (height * view.unit).toSp(), fontWeight = FontWeight.ExtraBold), maxLines = 1)
            withTransform({
                transform(Matrix().apply {
                    values[Matrix.ScaleX] = .7071f
                    values[Matrix.SkewY] = .3536f * lean
                    values[Matrix.ScaleY] = .866f
                    values[Matrix.TranslateX] = middle.x
                    values[Matrix.TranslateY] = middle.y
                })
            }) { drawText(words, topLeft = Offset(-words.size.width / 2f, -words.size.height / 2f)) }
        }

        box(if (night) NightFloor else Color(0xFFC9462F), 0f, -.4f, 0f, 10f, .4f, 10f)
        box(if (night) NightWallLeft else RoomPaint.Sky, -.3f, -.4f, -.3f, .3f, WALL + .4f, 10.3f)
        box(if (night) NightWallRight else Color(0xFFB4E0F2), 0f, -.4f, -.3f, 10f, WALL + .4f, .3f)
        face(if (night) NightWallLeft else Color(0xFF86C6E0), listOf(view.at(0f, 0f, 0f), view.at(0f, 0f, 10f), view.at(0f, WALL, 10f), view.at(0f, WALL, 0f)))
        face(if (night) NightWallRight else Color(0xFFA9D3E4), listOf(view.at(0f, 0f, 0f), view.at(10f, 0f, 0f), view.at(10f, WALL, 0f), view.at(0f, WALL, 0f)))

        hangTags(data.people, view, { paint(it) }) { text, middle, height, color -> write(text, middle, height, -1, color) }
        data.banners.forEachIndexed { i, banner ->
            val x = 1f + i * 3.05f
            val low = 5.7f - (1.7f + banner.ready / 100f * 1.9f)
            face(
                paint(banner.color, .03f), listOf(view.at(x, 5.7f, .08f), view.at(x + 2.2f, 5.7f, .08f), view.at(x + 2.2f, low, .08f),
                view.at(x + 1.1f, low + .5f, .08f), view.at(x, low, .08f)))
            drawLine(paint(RoomPaint.Maroon), view.at(x - .2f, 5.7f, .1f), view.at(x + 2.4f, 5.7f, .1f), strokeWidth = size.height / 95f)
            write("${banner.ready}%", view.at(x + 1.1f, 4.98f, .1f), .62f, 1, inkOn(banner.color))
        }

        val maroon = paint(RoomPaint.Maroon)
        listOf(3.3f to 1f, 8.8f to 1f, 3.3f to 3.1f, 8.8f to 3.1f).forEach { (x, z) -> box(maroon, x, 0f, z, .3f, 1.9f, .3f) }
        box(paint(RoomPaint.Marigold), 3f, 1.9f, .75f, 6.4f, .3f, 2.9f)
        data.builds.forEachIndexed { i, build ->
            val color = listOf(RoomPaint.Tomato, RoomPaint.Sky, Color.White, RoomPaint.Maroon)[(i + i / 4) % 4]
            box(paint(color), 3.35f + (i % 4) * 1.48f, 2.2f, 1f + (i / 4) * 1.3f, 1f, if (build.shipped) 1.05f else .42f, .95f)
        }

        box(maroon, 1.6f, .75f, 5.8f, .35f, .85f, 3.2f)
        box(maroon, 1.6f, 0f, 5.8f, 1.1f, .75f, 3.2f)
        box(paint(Color(0xFFE8A20C)), 3.5f, 0f, 6.2f, 2.3f, .03f, 2.4f)
        box(paint(Color.White), 4f, .03f, 6.8f, 1.3f, .8f, 1.3f)
        listOf(7f to 6.4f, 7.7f to 8f).forEach { (x, z) ->
            drum(maroon, x, 0f, z, .32f, .1f, .87f)
            drum(paint(RoomPaint.Tomato), x, .87f, z, .5f, .5f, .16f)
        }
        // The lamp is lit while a meeting is live, so night does not dim it then.
        drum(maroon, 9.2f, 0f, 6.4f, .42f, .42f, .1f)
        drum(maroon, 9.2f, .1f, 6.4f, .05f, .05f, 2.2f)
        drum(if (data.live) RoomPaint.Marigold else maroon, 9.2f, 2.12f, 6.4f, .62f, .34f, .75f)
    }
}

private fun DrawScope.hangTags(
    people: List<RoomPerson>,
    view: RoomView,
    paint: (Color) -> Color,
    write: (text: String, middle: Offset, height: Float, color: Color) -> Unit
) {
    val colors = listOf(RoomPaint.Tomato, Color.White, RoomPaint.Maroon, RoomPaint.Marigold)
    val shown = people.take(MAX_HOOKS)
    val rows = max(3, ceil(shown.size / COLUMNS.toFloat()).toInt())
    val gap = min(1.25f, 4.9f / rows)
    val scale = min(1f, gap / 1.2f)
    for (i in 0 until rows * COLUMNS) {
        val y = 5.6f - (i / COLUMNS) * gap
        val z = 9.35f - (i % COLUMNS) * 1.2f
        val person = shown.getOrNull(i)
        if (person?.here == true) {
            val color = colors[(i + i / COLUMNS) % colors.size]
            val outline = listOf(-.24f to .12f, .24f to .12f, .4f to -.06f, .4f to -.86f, -.4f to -.86f, -.4f to -.06f)
            drawPath(Path().apply {
                outline.forEachIndexed { n, (across, up) ->
                    val p = view.at(.1f, y + up * scale, z - across * scale)
                    if (n == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }, paint(color))
            write(person.initials, view.at(.1f, y - .48f * scale, z), .42f * scale, inkOn(color))
        }
        drawCircle(paint(RoomPaint.Maroon), radius = size.height / 190f, center = view.at(.1f, y, z))
    }
}
