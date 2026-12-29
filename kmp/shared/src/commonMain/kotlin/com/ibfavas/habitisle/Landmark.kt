package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

// Drawn once into the island display list, in the same local units as the trees.
internal fun DrawScope.drawLandmark(category: Category, dna: IslandDNA, colors: LandscapePalette) {
    val stage = dna.landmarkTier
    if (stage == 0) return
    val timber = Color(0xff603f30)
    val oak = Color(0xffbd7d49)
    val trim = Color(0xffe2af69)
    val window = Color(0xffffde85)
    val teal = Color(0xff315961)
    val pine = Color(0xff244641)
    val chimney = Color(0xff78645a)
    val path = Path()
    fun shape(color: Color, block: Path.() -> Unit) {
        path.rewind()
        path.block()
        path.close()
        drawPath(path, color)
    }
    fun line(c: Color, x: Int, y: Int, xx: Int, yy: Int, width: Float = 2f) =
        drawLine(c, Offset(x.toFloat(),y.toFloat()), Offset(xx.toFloat(),yy.toFloat()), width, StrokeCap.Round)
    fun oval(c: Color, x: Float, y: Float, w: Float, h: Float) =
        drawOval(c, Offset(x-w,y-h), Size(w*2,h*2))
    fun light(x: Float, y: Float) {
        val center = Offset(x,y)
        drawCircle(Brush.radialGradient(listOf(Color(0x81ffbb4a), Color(0x00ffbb4a)),center,13f),13f,center)
        drawRect(window,Offset(x-2.5f,y-4),Size(5f,8f))
        drawLine(timber,Offset(x-3,y),Offset(x+3,y),1f)
    }
    fun roof(tone: Color) {
        shape(lerp(tone,Color.Black,.25f)) {
            moveTo(-35f,-22f); lineTo(-3f,-39f); lineTo(36f,-22f)
            lineTo(9f,-12f); lineTo(-12f,-13f)
        }
        shape(tone) {
            moveTo(-37f,-24f); quadraticTo(-17f,-23f,0f,-47f)
            quadraticTo(17f,-25f,37f,-24f); lineTo(3f,-16f)
        }
        shape(lerp(tone,Ink,.18f)) {
            moveTo(-37f,-24f); quadraticTo(-17f,-23f,0f,-47f)
            lineTo(3f,-16f)
        }
        line(trim,-36,-24,3,-16,1.6f)
        line(trim,3,-16,36,-24,1.6f)
        line(timber,0,-47,0,-51,3f)
    }
    oval(Color(0x642d372d),1f,4f,32f,11f)
    if (stage == 1) {
        if (dna.archetype == Archetype.WEATHERED_OUTPOST) {
            line(timber, -23, 1, -23, -18, 3f)
            line(timber, -4, -6, -4, -25, 3f)
            line(oak, -26, -17, -2, -26, 3f)
            repeat(3) { i ->
                line(if (i == 0) oak else timber, -25+i*5, -16-i*2, -16+i*5, -8-i*2, 4f)
            }
        }
        repeat(5) { i ->
            val r = 10f-i*1.5f
            oval(Color(0xff5d6260),-10f,-i*4f,r,3.7f)
            oval(Color(0xffa5aba0),-11f,-i*4f-1.6f,r*.9f,2.4f)
        }
        line(timber,3,1,17,6,4f)
        line(timber,4,6,17,1,4f)
        val fire = Offset(10f,-3f)
        drawCircle(Brush.radialGradient(listOf(Color(0xd4ffab47),Color(0x00ffae47)),fire,20f),20f,fire)
        shape(Color(0xffee8034)) {
            moveTo(3f,0f); quadraticTo(2f,-7f,7f,-10f); lineTo(8f,-5f)
            quadraticTo(13f,-11f,10f,-17f); cubicTo(23f,-5f,17f,7f,3f,0f)
        }
        oval(window,10f,-2f,3f,5f)
        return
    }

    val sanctuary = stage == 3
    val pavilion = dna.archetype == Archetype.STILLWATER_RETREAT || sanctuary && category == Category.Mindfulness
    val observatory = sanctuary && !pavilion && category == Category.Focus
    val cottage = sanctuary && !pavilion && category == Category.Custom
    val lodge = sanctuary && !pavilion && category == Category.Fitness
    val scale = if (sanctuary) 1.08f else .78f
    scale(scale,scale,Offset.Zero) {
        if (sanctuary && (pavilion || observatory) && dna.archetype == Archetype.FLOURISHING_SANCTUARY) {
            line(chimney, 15, -24, 15, -51, 6f)
            line(timber, 12, -51, 18, -51, 3f)
        }
        shape(timber) { moveTo(-30f,-2f); lineTo(-4f,-13f); lineTo(32f,-1f); lineTo(4f,13f) }
        shape(oak) { moveTo(-30f,-5f); lineTo(-4f,-16f); lineTo(32f,-4f); lineTo(4f,10f) }
        if (pavilion || !sanctuary) {
            for (x in listOf(-23, -7, 6, 23)) {
                val y = if (x == 6) 5 else -3
                line(timber,x,y,x,y-25,4f)
                line(trim,x-1,y-2,x-1,y-24,1.1f)
            }
            line(timber,-23,-7,6,1)
            line(timber,6,1,23,-7)
            if (dna.archetype == Archetype.STEADFAST_HOMESTEAD) {
                for (i in 0..3) line(oak,-21,-7-i*4,4,1-i*4,3f)
                line(trim, 9,-1,20,-5,3f)
                line(timber, 11,-1,11,4,2f)
                line(timber, 19,-4,19,0,2f)
            }
            light(-13f,-12f)
            light(15f,-12f)
            roof(if (pavilion) pine else Color(0xff92513a))
            if (pavilion) translate(0f,-20f) {
                scale(.65f,.62f,Offset.Zero) { roof(teal) }
            }
        } else {
            val wall = if (cottage) Color(0xffe5bf8a) else Color(0xffbd7e4a)
            shape(wall) { moveTo(-25f,-28f); lineTo(5f,-17f); lineTo(5f,7f); lineTo(-25f,-4f) }
            shape(lerp(timber,wall,.38f)) { moveTo(5f,-17f); lineTo(26f,-27f); lineTo(26f,-4f); lineTo(5f,7f) }
            for (i in 0..4) line(timber,-25,-5-i*5,5,6-i*5,1f)
            line(timber,5,6,5,-22,3f)
            line(timber,-10,-2,-10,-14,7f)
            light(-19f,-15f); light(-1f,-9f); light(15f,-10f)
            if (observatory) {
                oval(pine,0f,-23f,30f,10f)
                drawArc(teal,180f,180f,true,Offset(-26f,-52f),Size(52f,57f))
                oval(teal,0f,-24f,26f,7f)
                shape(Color(0xff5b8785)) {
                    moveTo(-25f,-25f); quadraticTo(-24f,-52f,0f,-52f)
                    quadraticTo(-13f,-43f,-10f,-21f)
                }
                line(trim,2,-36,26,-53,7f)
                line(timber,23,-57,29,-49,4f)
                line(Color(0xff89d7d5),25,-58,31,-50,2.4f)
                line(trim,-25,-24,0,-18,1.8f)
                line(trim,0,-18,25,-24,1.8f)
            } else {
                line(chimney,15,-35,15,-51,7f)
                line(timber,11,-51,19,-51,3f)
                shape(timber) {
                    moveTo(-32f,-24f); lineTo(-12f,-44f); lineTo(8f,-13f); lineTo(-25f,-22f)
                }
                shape(if (cottage) Color(0xffbb563c) else pine) {
                    moveTo(-12f,-44f); lineTo(10f,-53f); lineTo(34f,-25f); lineTo(8f,-13f)
                }
                for (i in 0..4) line(if (cottage) Color(0xffdb7a49) else teal,
                    -10+4*i,-42+6*i,11+4*i,-51+6*i,1.7f)
                line(trim,-32,-24,-12,-44,2.5f)
                line(trim,-12,-44,8,-13,2.5f)
                line(trim,8,-13,34,-25,2.5f)
                light(-12f,-27f)
                if (lodge) {
                    line(timber,-23,-26,-19,-33,2f)
                    line(timber,-19,-33,-15,-26,2f)
                    line(trim,-16,2,-7,6,3f)
                    line(trim,-19,5,-10,9,3f)
                    line(timber,29,-4,29,-38,2f)
                    shape(Amber) { moveTo(29f,-38f); lineTo(43f,-34f); lineTo(29f,-29f) }
                } else {
                    repeat(4) { i -> oval(colors.leaf,14f+i*4,3f-i*2,4f,3f) }
                }
            }
        }
    }
}
