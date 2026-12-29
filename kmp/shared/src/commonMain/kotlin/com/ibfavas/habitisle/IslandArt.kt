package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val Night = Color(0xff0e1319)
internal val Surface = Color(0xff161d26)
internal val Raised = Color(0xff1f2834)
internal val Ink = Color(0xffeef1ee)
internal val Stone = Color(0xff98a49e)
internal val Moss = Color(0xff57a773)
internal val Amber = Color(0xffe5a952)
internal val statuses = Status.entries.filterNot { it == Status.Unlogged }
internal val Status.color get() = when (this) {
    Status.Thriving -> Moss
    Status.Partial -> Color(0xffb2b46e)
    Status.Missed -> Color(0xffcb866a)
    Status.Rest -> Color(0xff8eb4c7)
    Status.Unlogged -> Color(0xff506270)
}

private val gold = Color(0xffffd689)
private val shadow = Color(0x66202a27)

internal data class Wave(val tile: Int, val progress: Float)

internal class IslandArt(val scene: Scene, private val biome: Biome, skyMode: SkyMode) {
    private val colors = biome.palette
    private val darkLeaf = colors.pine
    private val mode = skyMode.resolved()
    private val defaultBackdrop by lazy {
        val type = scene.profile(scene.main.index).archetype
        Backdrop(colors.ecologyHorizon(skyMode, mode, type), colors.ecologySea(type))
    }
    private val path = Path()
    private val foamStroke = Stroke(.95f)
    private val sprayStroke = Stroke(1.4f)
    private val ringStroke = Stroke(2.7f)
    private val echoStroke = Stroke(1.5f)
    private val waveStroke = Stroke(2.4f)
    private val waveWash = Stroke(16f)
    private val moonGlow = Brush.radialGradient(listOf(Color(0x3afec781), Color(0x00fbc57e)), Offset.Zero, 72f)
    private val sky = TileRandom("twilight", 0, 0).let { r -> FloatArray(480) { r.unit() } }
    private val halo = Brush.radialGradient(listOf(Color(0x82ffbf58), Color(0x00ffbf58)), Offset.Zero, 16f)
    private val fog = Brush.radialGradient(listOf(Color(0x80e2e8df), Color(0x00e2e8df)), Offset.Zero, 34f)
    private inline fun DrawScope.shape(color: Color, block: Path.() -> Unit) {
        path.rewind()
        path.block()
        path.close()
        drawPath(path, color)
    }

    private fun DrawScope.oval(color: Color, x: Float, y: Float, rx: Float, ry: Float) =
        drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))

    private fun DrawScope.line(c: Color, x: Float, y: Float, x2: Float, y2: Float, w: Float = 1f) =
        drawLine(c, Offset(x, y), Offset(x2, y2), w, StrokeCap.Round)

    fun draw(scope: DrawScope, time: Float = 0f, camera: Camera = Camera(), wave: Wave? = null,
             connected: Boolean = true, highlight: JournalEntry? = null, layers: Map<Int, TerrainImage>? = null,
             backdrop: Backdrop? = defaultBackdrop) = with(scope) {
        val view = Viewport(size, scene.main)
        val factor = view.scale * camera.zoom
        val center = view.center + camera.pan
        val lod = ((camera.zoom - 1.8f) * 2.5f).coerceIn(0f, 1f)
        if (backdrop != null) atmosphere(time, backdrop)
        val visible = if (connected) scene.inView(size, camera)
            else scene.main.index..scene.main.index
        withTransform({
            translate(center.x, center.y)
            scale(factor, factor, Offset.Zero)
        }) {
            for (i in visible) {
                val layer = layers?.get(i)
                if (layers != null && layer == null) continue
                val origin = scene.center(i)
                translate(origin.x, origin.y) {
                    val land = layer?.land ?: scene.land(i)
                    val active = i == scene.main.index
                    if (layer == null) paintLand(this, land, connected)
                    else scale(1f / layer.scale, 1f / layer.scale, Offset.Zero) {
                        drawImage(layer.bitmap, Offset(-layer.bitmap.width / 2f, -layer.bitmap.height / 2f))
                    }
                    motion(land, time, lod, wave.takeIf { active }, highlight?.takeIf { it.island == i }?.tile?.index, layer?.biome?.palette ?: colors)
                }
            }
        }
        if (backdrop != null && mode == SkyMode.Rain) {
            for (i in 0 until 88) {
                val y = ((sky[i+200]+time*.5f)%1f)*size.height
                val x = sky[i]*size.width - y*.14f
                line(Color(0x55c9e5ee),x,y,x-2*density,y+11*density,density*.75f)
            }
        }
    }

    private fun DrawScope.atmosphere(time: Float, backdrop: Backdrop) {
        val w = size.width
        val h = size.height
        scale(w / 420, h / 600, Offset.Zero) { drawRect(backdrop.water, size = Size(420f, 600f)) }
        val s = minOf(w / 420, h / 400)
        val horizon = h * .28f
        val mx = .73f * w
        val my = horizon - 48 * s
        if (mode != SkyMode.Rain) for (i in 0 until 40) {
            val center = Offset(w * sky[i], sky[i + 40] * horizon)
            drawCircle(Ink.copy(alpha = .12f + sky[i + 80] * .45f), (.35f + sky[i + 120]) * s, center)
        }
        val moon = Offset(mx, my)
        translate(mx, my) { scale(s, s, Offset.Zero) { drawCircle(moonGlow, 72f, Offset.Zero) } }
        drawCircle(when (mode) {
            SkyMode.Night -> Color(0xffeeefe0)
            SkyMode.Rain -> Color(0xffaababe)
            else -> Color(0xffffd695)
        }, (if (mode == SkyMode.Sunrise) 22 else 15)*s, moon)
        for (layer in 0..2) {
            shape(backdrop.ridges[layer]) {
                moveTo(0f, horizon)
                repeat(18) { i ->
                    val x = i * w / 17
                    val y = horizon - s * (6 + 40 * sky[160 + i + layer * 18]) * (1 - layer * .29f)
                    lineTo(x - w/38, y + 7*s)
                    lineTo(x, y)
                }
                lineTo(w, horizon)
            }
        }
        for (i in 0 until 100) {
            val r = sky[220 + i]
            val x = w * sky[i + 320] + s * 6 * sin(i + time * .45f)
            val y = horizon + r * (h - horizon)
            val width = s * (3f + 14f * sky[i + 64])
            line(Color(0xff90b8b9).copy(alpha = (.04f + sky[i] * .16f) * (1 - r)), x, y, x + width, y, s)
        }
        for (i in 0..14) {
            val x = mx + sin(i*44f + time*.6f)*s*12
            val y = horizon + s * (2 + i * 4f)
            oval(gold.copy(alpha = .26f - .016f*i), x, y, (4 + sky[i]*20)*s, s*.8f)
        }
    }

    private fun DrawScope.bridge(island: Island) {
        val from = island.project((island.rows / 2) * island.cols + island.cols - 1) + Offset(HW, HH) * .5f
        translate(from.x, from.y) {
            for (rail in listOf(-1f, 1f)) {
                val d = Offset(-8f, 4f) * rail
                line(Color(0xff594131), d.x, d.y, HW*2.6f+d.x, HH*2.6f+d.y, 3f)
            }
            repeat(16) {
                val f = it / 15f
                val x = HW*2.6f*f
                val y = HH*2.6f*f + 5f*sin(PI.toFloat()*f)
                line(if (it%3 == 0) Color(0xff987553) else Color(0xffbd9667), x-9, y+4, x+9, y-4, 4f)
                if (it%5 == 0) line(Color(0xff644b39), x-9, y+5, x-9, y-5, 3f)
            }
        }
    }

    fun paintLand(scope: DrawScope, land: Land, connected: Boolean, fine: Boolean = true) = with(scope) {
        val dna = land.dna
        for (plot in land.coast) {
            if (plot.left) cliff(plot, plot.west, dna)
            if (plot.right) cliff(plot, plot.east, dna)
        }
        for (plot in land.plots) terrace(plot, dna)
        mistVeil(land)
        for (course in land.courses) river(land, course)
        val ponds = reflectionPools(land)
        val site = land.landmark
        for (plot in land.plots) translate(plot.p.x, plot.p.y) {
            if (site !== plot && plot.tile.index !in ponds) {
                val near = site != null && (site.p - plot.p).getDistanceSquared() < 2300f
                vegetation(plot, near || plot in land.riverPlots, fine, dna.archetype)
            }
        }
        trails(land)
        if (site != null) translate(site.p.x, site.p.y) {
            if (dna.archetype == Archetype.STILLWATER_RETREAT) {
                val side = if (site.right) -1f else 1f
                scale(side, 1f, Offset.Zero) {
                    line(colors.stream, -17f, -7f, 21f, 7f, 3f)
                    pond(Offset(21f, 7f), 25f)
                }
            }
            drawLandmark(scene.world.category, dna, colors)
            if (dna.archetype == Archetype.STILLWATER_RETREAT) {
                scale(if (site.right) -1f else 1f, 1f, Offset.Zero) { deck(Offset(9f, 7f)) }
            }
        }
        if (dna.waterFlowLevel >= .55f) crossing(land)
        if (dna.waterFlowLevel >= .80f) {
            val bank = land.river.lastOrNull { it.tile.status != Status.Missed && it !== site }
            if (bank != null) {
                val p = bend(land, bank)
                oval(colors.stream, p.x, p.y, 15f, 7f)
                deck(p + Offset(-20f, -4f))
            }
        }
        for (i in dna.clusterFeatures.recoveries) {
            val plot = land[i]
            translate(plot.p.x, plot.p.y) {
                if (dna.archetype == Archetype.RECLAIMED_GROVE && i == dna.clusterFeatures.recoveries.first())
                    translate(-12f, 2f) { ruin() }
                val x = if (plot.right) -12f else 12f
                translate(x, 8f) { scale(1.38f, 1.38f, Offset.Zero) { lantern(0f, 0f) } }
                flowers(x, 9f)
            }
        }
        if (connected && land.island.index < scene.world.islands.lastIndex) bridge(land.island)
    }

    private fun bend(land: Land, plot: Plot) = plot.p + when {
        plot === land.landmark -> Offset(-19f, 6f)
        plot === land.river.first() -> Offset.Zero
        else -> Offset((plot.noise[6] - .5f) * 13, (plot.noise[3] - .5f) * 5)
    }

    private fun DrawScope.crossing(land: Land) {
        val route = land.river
        val i = (1 until route.size).filter { i ->
            route[i-1].tile.status != Status.Missed && route[i].tile.status != Status.Missed
        }.minByOrNull { i ->
            abs(i - route.size / 2) + if (route[i] === land.landmark || route[i-1] === land.landmark) 10 else 0
        } ?: return
        val a = bend(land, route[i-1])
        val b = bend(land, route[i])
        val center = (a+b) * .5f
        translate(center.x, center.y) {
            scale(if (b.x < a.x) -1f else 1f, 1f, Offset.Zero) {
                for (j in -3..3) {
                    val x = j*4f
                    val y = -j*1.6f
                    line(Color(0xff70452d),x-3,y-2,x+3,y+4,4.4f)
                    line(Color(0xffcf9555),x-3,y-3,x+3,y+3,3.6f)
                }
                line(Color(0xff754d32),-15f,-2f,9f,-12f,1.8f)
                line(Color(0xff754d32),-15f,-2f,-15f,4f,2.1f)
                line(Color(0xff754d32),9f,-12f,9f,-6f,2.1f)
            }
        }
    }

    private fun DrawScope.flowers(x: Float, y: Float) {
        for (j in -3..3) {
            val h = 3f + (j * j % 5)
            line(colors.pine, x+j*2, y, x+j*2.6f, y-h, .85f)
            oval(if (j % 2 == 0) gold else Color(0xffffc6bb), x+j*2.6f, y-h, 1.9f, 1.4f)
        }
    }

    private fun DrawScope.ruin() {
        val stone = lerp(colors.slate, colors.rock, .42f)
        for (side in listOf(-1f, 1f)) {
            for (i in 0..2) stone(side * 14, -i * 6f, 7f - i * .5f, stone)
        }
        for (i in 0..8) {
            val angle = i * PI.toFloat() / 8
            val x = 14 * cos(angle)
            val y = -14 - 14 * sin(angle)
            stone(x, y, 5.4f, lerp(stone, Ink, i * .04f))
            if (i in 2..6) shrub(x, y-3, 4f, colors.meadow)
        }
        for (i in 0..4) shrub(-16f, -24f+i*4, 4.5f-i*.55f, colors.leaf)
        flowers(-10f, 4f)
    }

    private fun DrawScope.deck(anchor: Offset) = translate(anchor.x, anchor.y) {
        for (i in 0..6) {
            val x = i * 3.3f
            val y = i * 1.45f
            line(Color(0xff563928), x-6,y+5,x+6,y-1,4f)
            line(if (i%2 == 0) Color(0xffc08c5c) else Color(0xffe0ac75), x-6,y+3,x+6,y-3,3.1f)
            if (i%3 == 0) line(Color(0xff694937), x-6,y+5,x-6,y-2,2.4f)
        }
        lantern(24f, 7f)
    }

    private fun DrawScope.pond(p: Offset, radius: Float) {
        val (x, y) = p
        oval(colors.rock, x, y, radius+2, radius*.48f)
        oval(lerp(colors.stream, colors.sea, .42f), x, y, radius, radius*.42f)
        oval(colors.stream, x-2, y+2, radius*.82f, radius*.28f)
        line(Ink.copy(alpha=.68f), x-radius*.6f, y+2, x+3, y+2, 1.2f)
        line(gold, x+4, y-2, x+8, y-2)
        for (i in 0..2) stone(x-radius*.57f+i*7, y+radius*.39f-i, 4f, colors.steppingStone)
    }

    private fun DrawScope.reflectionPools(land: Land): Set<Int> {
        val pairs = land.dna.clusterFeatures.pools
        val shores = pairs.flatMapTo(mutableSetOf()) { listOf(it.first, it.second) }
        // Paint the complete bank before any water so adjoining pools have no internal rim.
        fun fill(color: Color, radius: Float) {
            for ((a,b) in pairs) {
                val start = land[a].p
                val end = land[b].p
                val depth = radius * .54f
                shape(color) {
                    moveTo(start.x, start.y - depth)
                    lineTo(end.x, end.y - depth)
                    lineTo(end.x, end.y + depth)
                    lineTo(start.x, start.y + depth)
                }
            }
            for (i in shores) {
                val plot = land[i]
                oval(color, plot.p.x, plot.p.y, radius, radius * .52f)
                // Fill the interior of a 2x2 pool, leaving stones only on its banks.
                val below = i + land.island.cols
                if (!plot.right && i+1 in shores && below in shores && below+1 in shores) {
                    val right = land[i+1].p
                    val left = land[below].p
                    val front = land[below+1].p
                    shape(color) {
                        moveTo(plot.p.x, plot.p.y)
                        lineTo(right.x, right.y)
                        lineTo(front.x, front.y)
                        lineTo(left.x, left.y)
                    }
                }
            }
        }
        fill(lerp(colors.rock, colors.slate, .4f), 21f)
        fill(lerp(colors.stream, colors.sea, .41f), 18f)
        fill(lerp(colors.stream, colors.sea, .23f), 13f)
        for (i in shores) {
            val (x,y) = land[i].p
            val n = land[i].noise
            line(colors.stream,x-9,y+1,x+5,y+1,2f)
            line(Ink.copy(alpha=.65f),x-4,y-2,x+n[2]*9,y-2)
            if (n[14] < .3f) lantern(x+14, y+5)
            if (n[15] < .6f) for (j in 0..2) stone(x-15+j*6, y+7-j*2, 4f, colors.steppingStone)
        }
        return shores
    }

    private fun DrawScope.trails(land: Land) {
        for (run in land.dna.clusterFeatures.trails) for (i in run) {
            val p = land[i].p
            // A chronological run can wrap onto a new row across the island.
            if (i != run.first && i % land.island.cols != 0) {
                val prev = land[i-1].p
                for (j in 1..5) {
                    val q = prev + (p-prev) * (j/5f)
                    stone(q.x, q.y+3, 4.4f, colors.steppingStone)
                }
            }
            if (i == run.first || i == run.last || i % land.island.cols == 0)
                repeat(4) { j -> stone(p.x+8, p.y+4-j*3, 6f-j, colors.slate) }
        }
    }

    private fun DrawScope.motion(land: Land, time: Float, lod: Float, wave: Wave?, next: Int?, palette: LandscapePalette) {
        val span = land.halfSpan
        val origin = wave?.let { land[it.tile].p }
        val progress = wave?.progress ?: 0f
        for (plot in land.wisps) {
            val n = plot.noise
            if (origin != null && (plot.p - origin).getDistance() < progress * span * 2.3f) continue
            val drift = 17f * sin(time * .23f + n[8] * 6f)
            translate(plot.p.x + drift, plot.p.y - 5 + 3 * cos(time * .26f + n[6] * 6)) {
                scale(1.6f + n[3], .32f + n[7] * .2f, Offset.Zero) {
                    drawCircle(fog, 34f, Offset.Zero, alpha = if (plot.dense) .68f else .42f)
                }
            }
        }
        if (lod > 0f) for (plot in land.fireflies) {
            val t = time + plot.noise[4] * 22
            drawCircle(gold.copy(alpha = lod * (.62f + .36f * sin(2*t))), 1.1f,
                plot.p + Offset(20*cos(t*.6f), -13+8*sin(t*.8f)))
        }
        for (plot in land.coast) {
            if (!plot.left && !plot.right) continue
            val edge = (plot.front + if (plot.left) plot.west else plot.east) * .5f
            val r = (time*.23f + plot.noise[13])%1f
            val x = edge.x
            val y = edge.y + 34
            drawOval(Color(0xffb6e4da).copy(alpha=.4f*(1-r)), Offset(x-18*r,y-6*r),
                Size(36*r,12*r),style=foamStroke)
        }
        val flow = land.dna.waterFlowLevel
        if (flow >= .25f) for (course in land.courses) course.mouth?.let { mouth ->
            val width = (.18f + flow) * (if (course.left) -1f else 1f)
            translate(mouth.x, mouth.y) { scale(width, 1f, Offset.Zero) { waterfall(time, palette.stream, flow) } }
        }
        if (land.stage == 3 && land.dna.archetype == Archetype.FLOURISHING_SANCTUARY) {
            val roof = checkNotNull(land.landmark).p + Offset(16f, -55f)
            repeat(5) { i ->
                val t = (time * .29f + i * .2f) % 1f
                drawCircle(Ink.copy(alpha = .30f * (1f - t)), 2f + t * 5f,
                    roof + Offset(t * 10f + sin(t * 8) * 2f, -t * 26f))
            }
        }
        if (next != null) {
            val pos = land[next].p
            val pulse = .5f+.5f*sin(time*2.7f)
            scale(1f,.52f,pos) {
                drawCircle(Amber.copy(alpha=.28f),15f+2*pulse,pos)
                drawCircle(gold,12f+2*pulse,pos,style=ringStroke)
                drawCircle(Amber.copy(alpha=.7f*(1-pulse)),17f+5*pulse,pos,style=echoStroke)
            }
        }
        if (origin != null) {
            val pulse = sin(PI.toFloat() * progress)
            val radius = span*2.3f*progress
            scale(1f, .62f, origin) {
                drawCircle(gold.copy(alpha = .32f*pulse), radius, origin, style = waveStroke)
                drawCircle(gold.copy(alpha = .08f*pulse), radius, origin, style = waveWash)
            }
            for (i in 0..65) {
                val x = (sky[i] -.5f)*span*1.55f
                val y = ((sky[i+70] + progress*2.3f)%1f-.5f)*span*.85f - 25f
                line(Color(0xffd4edf0).copy(alpha = pulse*.5f), x, y, x-1.6f, y+6f, .85f)
            }
        }
    }

    private fun DrawScope.cliff(plot: Plot, end: Offset, dna: IslandDNA) {
        val n = plot.noise
        val delta = end - plot.front
        val cut = plot.tile.index in dna.erosionMask
        val bluff = dna.coastlineShape == CoastlineShape.TWIN_BLUFF
        val depth = (if (cut) 23f else if (bluff) 35f else 29f) + n[9] * 4
        val rock = if (delta.x > 0) colors.rock else lerp(colors.rock, Color(0xffc19466), .28f)
        translate(plot.front.x, plot.front.y) {
            fun band(c: Color, d: Float, sag: Float) = shape(c) {
                moveTo(0f, -2f)
                lineTo(delta.x, delta.y - 2f)
                lineTo(delta.x, delta.y + d)
                cubicTo(delta.x * .72f, delta.y * .72f + d + sag,
                    delta.x * .55f, delta.y * .55f + d - 2f, delta.x * .44f, delta.y * .44f + d)
                quadraticTo(delta.x * .21f, delta.y * .21f + d + sag, 0f, d)
            }
            band(lerp(rock,colors.sea,.66f),depth,7f)
            band(lerp(rock,Color(0xff302a2b),.5f),depth-5,5f)
            band(lerp(rock,Color(0xffd29864),.27f),depth-11,7f*n[8])
            band(rock,depth-14,6f*n[4])
            band(lerp(rock,colors.earth,.45f),7f,2f)
            val rocks = when {
                cut -> 4
                bluff -> 2 + (n[16] * 2).toInt()
                dna.coastlineShape == CoastlineShape.CRESCENT_COVE -> if (n[16] < .5f) 0 else 3
                else -> 1
            }
            repeat(rocks) { j ->
                val shore = delta * (.1f + n[17+j] * .8f)
                val tide = depth + shore.y + n[20+j] * 6
                val r = 3f + n[5+j] * (if (bluff) 11 else 8)
                stone(shore.x, tide, r, lerp(rock,colors.slate,.25f+n[19+j]*.45f))
                line(Color(0x99a7d3cb),shore.x-r,tide+4,shore.x+r,tide+4,1.2f)
            }
            if (!cut) for (i in 0..3) {
                if (n[24+i] < .33f) continue
                val (x, y) = delta * ((i + n[32+i]) * .25f)
                val length = 6+9*n[10+i]
                line(colors.earth,x,y+1,x-1,y+length,2.1f)
                oval(colors.meadow,x-1,y+length,1.7f,2.7f)
            }
        }
    }

    private fun Path.outline(plot: Plot) {
        moveTo(plot.top.x, plot.top.y)
        lineTo(plot.east.x, plot.east.y)
        lineTo(plot.front.x, plot.front.y)
        lineTo(plot.west.x, plot.west.y)
        close()
    }

    private fun DrawScope.terrace(plot: Plot, dna: IslandDNA) {
        val n = plot.noise
        val status = plot.tile.status
        val eroded = plot.tile.index in dna.erosionMask
        val base = when (status) {
            Status.Thriving -> lerp(colors.earth,colors.meadow,.28f+n[0]*.5f)
            Status.Partial -> lerp(colors.earth,Color(0xff998856),.58f)
            Status.Missed -> lerp(Color(0xffb37f5e),colors.rock,if (eroded) .68f else n[0]*.42f)
            Status.Rest -> lerp(colors.earth,colors.slate,.46f)
            Status.Unlogged -> when (biome) {
                Biome.Kyoto -> lerp(colors.slate, colors.meadow, .46f)
                Biome.Nordic -> lerp(colors.slate, colors.meadow, .58f)
                else -> lerp(colors.slate, Ink, .10f)
            }
        }
        path.rewind()
        path.outline(plot)
        drawPath(path, base, style = Stroke(2.4f))
        drawPath(path, base)
        fun rim(a: Offset, b: Offset, start: Int) {
            val count = 3 + (n[start] * 3).toInt()
            val edge = if (status == Status.Unlogged) lerp(base, colors.earth, .39f) else base
            val scale = when {
                eroded -> .56f
                dna.coastlineShape == CoastlineShape.TWIN_BLUFF -> 1.28f
                dna.coastlineShape == CoastlineShape.CRESCENT_COVE -> .83f
                else -> 1f
            }
            for (i in 0 until count) {
                val p = a + (b - a) * ((i + .18f + n[start+i+1]*.64f) / count)
                val x = p.x
                val y = p.y + (n[13+i]-.5f) * 5f
                val r = (5.5f + n[start+i+6]*8.5f) * scale
                val moss = lerp(edge, colors.leaf, n[i+2]*.32f)
                oval(lerp(moss,colors.rock,.38f),x,y+2f,r,r*.61f)
                oval(moss,x,y-1,r,r*(.42f+n[i+6]*.22f))
                if (n[i+22] > .34f) oval(lerp(moss,colors.light,.25f),x-1,y-3,r*.65f,r*.28f)
                if (eroded || n[start+i+1] < .18f)
                    stone(x, y+4, 3+n[15+i]*4, lerp(colors.rock,colors.slate,n[10+i]))
            }
        }
        if (plot.left) rim(plot.front, plot.west, 44)
        if (plot.right) rim(plot.front, plot.east, 30)
        if (plot.backLeft) rim(plot.top, plot.west, 49)
        if (plot.backRight) rim(plot.top, plot.east, 35)
        translate(plot.p.x, plot.p.y) {
            if (eroded) {
                oval(Color(0x55392622),0f,1f,21f,9f)
                for (i in 0..4) stone(-15f+i*7f, 4+n[i]*3, 3+n[7+i]*3, colors.rock)
            }
            if (plot.tile.index in dna.elevationBonus) {
                oval(lerp(base, colors.rock, .32f), 0f, 1f, 23f, 10f)
                oval(lerp(base, colors.light, .13f), 0f, -2f, 24f, 10f)
            }
            if (status != Status.Unlogged) repeat(18) { i ->
                val x = (n[i+2]-.5f)*58
                val y = (n[i+20]-.5f)*(32-abs(x))
                val c = if (i%3 == 0) Color(0x3042342b) else Color(0x2ae1d69b)
                oval(c,x,y,1f+n[i]*4f,.6f+n[i+5]*1.6f)
            }
        }
    }

    private fun DrawScope.mistVeil(land: Land) {
        if (land.next < 0) return
        path.rewind()
        for (plot in land.plots) if (plot.tile.status == Status.Unlogged) path.outline(plot)
        val span = land.halfSpan
        drawPath(path, Brush.linearGradient(listOf(Color(0x1ae0f2fa), Color(0x7fe3eeeb), Color(0x24ecf4f7)),
            Offset(-span*.65f, -span*.42f), Offset(span*.72f, span*.37f)))
    }

    private fun DrawScope.river(land: Land, course: Watercourse) {
        val stream = colors.stream
        val route = course.route
        val flow = land.dna.waterFlowLevel
        val width = 3f + flow * 13f
        val points = route.map { bend(land, it) }
        val source = points.first()
        // A Bézier control point can lie off the water. Start a fork on the first
        // curve itself, at t = 1/2, so even a narrow brook has no gap at the split.
        val fork = if (course === land.courses.first()) 0 else land.river.indexOf(route.first())
        val startPoint = if (fork > 0) {
            val before = (bend(land, land.river[fork-1]) + source) * .5f
            val after = land.river.getOrNull(fork+1)?.let { (bend(land, it) + source) * .5f } ?: land.mouth ?: source
            (before + source * 2f + after) * .25f
        } else source
        if (route.size > 1 || course.mouth != null) {
            // Shared midpoints give adjacent Béziers the same tangent. Only dry beds interrupt the water.
            fun trace(wet: Boolean) {
                path.rewind()
                var start = startPoint
                path.moveTo(start.x, start.y)
                for ((i, plot) in route.withIndex()) {
                    val p = points[i]
                    val end = if (i < points.lastIndex) (p + points[i+1]) * .5f else course.mouth ?: p
                    if (wet && (plot.tile.status == Status.Missed || flow < .25f)) {
                        path.moveTo(end.x, end.y)
                        repeat(11) { j ->
                            val t = j / 10f
                            val q = start * ((1-t)*(1-t)) + p * (2*t*(1-t)) + end * (t*t)
                            oval(if (j%2 == 0) Color(0xff806655) else Color(0xffe1b795),
                                q.x + (plot.noise[j]-.5f)*5, q.y, 1.6f+plot.noise[j],1.4f)
                        }
                    } else path.quadraticTo(p.x, p.y, end.x, end.y)
                    start = end
                }
            }
            fun stroke(color: Color, width: Float) = drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
            trace(false)
            stroke(lerp(colors.rock, colors.earth, .36f), width + 4)
            stroke(Color(0xffc19672), width + 1)
            trace(true)
            if (flow >= .25f) {
                stroke(Color(0xff367f81), width)
                stroke(Color(0xff53b0ae), width * .8f)
                stroke(stream, width * .58f)
                stroke(Color(0xace2f5de), 1.2f)
            }
        }
        if (course !== land.courses.first() || route.first().tile.status != Status.Thriving) return
        oval(Color(0xff357c7a), source.x, source.y, 9f, 4.6f)
        oval(stream, source.x, source.y, 7.5f, 3.2f)
        oval(Color(0x99e2f5de), source.x-2, source.y-1, 3.6f, .8f)
    }

    private fun DrawScope.waterfall(time: Float, stream: Color, flow: Float) {
        shape(Color(0xff398a93)) {
            moveTo(-7f,3f); quadraticTo(-5f,10f,-4f,21f)
            lineTo(-5f,38f); lineTo(17f,37f)
            cubicTo(13f,24f,18f,6f,5f,-4f)
        }
        shape(stream) {
            moveTo(-5f,2f); cubicTo(4f,10f,-5f,26f,-2f,36f)
            lineTo(12f,38f); cubicTo(9f,26f,16f,4f,3f,-4f)
        }
        repeat(9) { i ->
            val f = (time*.95f+sky[60+i])%1f
            val y = f*28+3
            val x = 1f+i*1.25f+sin(f*4+i)*.8f
            line(Color(0xaddff9e9),x,y,x+.35f,y+6,1.3f)
        }
        for (i in 0..2) {
            val t = (time*.58f+i/3f)%1f
            val w = 10f+24*t
            drawOval(stream.copy(alpha=(1-t)*.65f),Offset(6-w,39-w*.32f),Size(w*2,w*.64f),style=sprayStroke)
        }
        repeat(3 + (flow * 10).toInt()) { i ->
            val f = (time*.82f+sky[i])%1f
            val x = 6+(sky[144+i]-.5f)*(19+20*f)
            val y = 36-12*f*sky[10+i]
            oval(Ink.copy(alpha=(1-f)*.69f),x,y,4.8f,3.5f)
        }
        translate(6f,35f) { scale(.85f,.38f,Offset.Zero) { drawCircle(fog,34f,Offset.Zero,alpha = flow) } }
    }

    private fun DrawScope.vegetation(plot: Plot, clearing: Boolean, fine: Boolean, type: Archetype) {
        val n = plot.noise
        when (plot.tile.status) {
            Status.Thriving -> {
                val weathered = type == Archetype.WEATHERED_OUTPOST
                val thriving = type == Archetype.FLOURISHING_SANCTUARY
                val height = (.66f + n[5]*.5f) * when {
                    weathered -> .66f
                    clearing -> .54f
                    plot.dense -> 1.14f
                    else -> .9f
                }
                val x = if (n[8] < .5f) -15f else 15f
                if (!weathered || n[10] < .52f) translate(x, -2f) {
                    rotate(if (weathered) 23f else 0f, Offset.Zero) {
                        scale(height, height, Offset.Zero) {
                            if (n[6] < .52f) pine(n[3]) else oak(n[3])
                        }
                    }
                }
                if (!weathered && (plot.dense || thriving) && !clearing)
                    translate(-x, 3f) { scale(.54f,.54f,Offset.Zero) {
                        if (thriving && n[6] < .52f) oak(n[2]) else pine(n[2])
                    } }
                if (thriving || type == Archetype.RECLAIMED_GROVE && n[8] < .45f)
                    flowers(-x * .6f, 7f)
                shrub(-16f,5f,5f,colors.earth)
                shrub(8f,9f,4f,colors.leaf)
                if (!weathered && n[12] < .35f) lantern(19f, 3f)
                if (n[9] < .32f) accent(-17f,-3f)
                repeat(if (fine) 15 else 6) { i ->
                    val x0 = (n[12+i]-.5f)*51
                    val y = (n[24+i]-.4f)*(27-abs(x0))
                    line(colors.light,x0,y,x0-1,y-2,1.2f)
                    line(colors.meadow,x0,y,x0+1.4f,y-2.6f,1.2f)
                    if (fine && i % 4 == 0) drawCircle(if (i == 0) gold else Ink, .94f, Offset(x0, y-3.7f))
                }
            }
            Status.Partial -> {
                if (type == Archetype.STEADFAST_HOMESTEAD) {
                    for (i in 0..5) {
                        val x = -21f + i * 7f
                        val y = 1f + i * 2.8f
                        stone(x, y, 5f, colors.rock)
                        stone(x, y - 3, 4.5f, colors.steppingStone)
                    }
                    shrub(9f, -6f, 11f, Color(0xff889741))
                }
                stone(-8f, 0f, 11f, Color(0xff899072))
                stone(2f, 5f, 6f, Color(0xffa5a58a))
                shrub(11f,-4f,6f,Color(0xff969c4e))
                shrub(-15f,4f,4f,Color(0xff7e8e43))
            }
            Status.Rest -> {
                for (i in 0..3) stone(-16f+i*10f, 7f-i*5f, 5f+n[i]*2, colors.steppingStone)
                for (i in 0..6) {
                    val x = (n[3+i]-.5f)*40
                    val y = (n[10+i]-.5f)*13
                    repeat(3) { j ->
                        oval(Color(0xff99bd79), x+cos(j*2.1f)*1.6f, y+sin(j*2.1f)*1.3f,1.7f,1.35f)
                    }
                }
                lantern(12f,7f)
            }
            Status.Missed -> {
                val crack = Color(0xff79523c)
                for (i in 0..5) {
                    val x = (n[i+6]-.5f)*37
                    val y = (n[i+12]-.5f)*14
                    line(crack,x-5,y+2,x,y-1,.9f)
                    line(crack,x,y-1,x+5,y+1,1.25f)
                    line(crack,x,y-1,x+1,y-4,.75f)
                }
                stone(9f,-1f,8f+n[20]*3, Color(0xff77675b))
                stone(16f,3f,4f, Color(0xff8c7861))
                line(Color(0xff594841),4f,-5f,9f,-4f)
                line(Color(0xff594841),9f,-4f,12f,-7f)
                repeat(6) { i ->
                    val x = (n[i+18]-.5f)*42
                    val y = (n[i+10]-.5f)*16
                    for (k in -2..2) {
                        line(if (k < 0) Color(0xff805d38) else Color(0xffdcc083),
                            x,y,x+k*1.6f,y-3-n[i+3+k]*6,1.05f)
                    }
                }
            }
            Status.Unlogged -> Unit
        }
    }

    private fun DrawScope.pine(tint: Float) {
        oval(shadow,4f,1f,12f,4f)
        line(Color(0xff523e30),0f,0f,0f,-32f,3f)
        for (i in 0..3) {
            val y = -6f-i*8
            val w = 15f-i*2.55f
            val top = y-21f+i
            val leaf = lerp(darkLeaf,colors.pineTip,tint*.45f+i*.17f)
            shape(leaf) {
                moveTo(0f,top)
                cubicTo(-w*.3f,top+6,-w*.44f,y-6,-w,y-2)
                quadraticTo(-w*.85f,y,-w*.55f,y-1)
                quadraticTo(-w*.78f,y+2,0f,y+2)
                quadraticTo(w*.7f,y+3,w*.63f,y)
                quadraticTo(w*.96f,y+1,w,y-2)
                cubicTo(w*.44f,y-7,w*.26f,top+5,0f,top)
            }
            shape(lerp(leaf,colors.light,if (biome == Biome.Nordic) .93f else .38f)) {
                moveTo(0f,top); quadraticTo(-w*.41f,y-6,-w,y-2)
                lineTo(-w*.38f,y-5); lineTo(-w*.45f,y-2); quadraticTo(-1f,y-5,0f,top)
            }
        }
    }

    private fun DrawScope.oak(tint: Float) {
        oval(shadow,4f,1f,15f,5f)
        val trunk = Color(0xff584032)
        line(trunk,0f,0f,-1f,-23f,4.5f)
        line(trunk,0f,-9f,9f,-20f,2.8f)
        line(trunk,0f,-13f,-9f,-22f,2.6f)
        val crown = lerp(colors.leaf,colors.light,tint*.55f)
        val blossom = biome == Biome.SPRING_BLOSSOM
        val shade = if (blossom) Color(0xffb9657a) else darkLeaf
        shape(lerp(shade,crown,.5f)) {
            moveTo(-16f,-19f)
            cubicTo(-24f,-21f,-22f,-33f,-15f,-34f)
            cubicTo(-15f,-43f,-6f,-47f,1f,-43f)
            cubicTo(8f,-46f,17f,-40f,16f,-34f)
            cubicTo(24f,-31f,22f,-21f,17f,-20f)
            cubicTo(12f,-14f,6f,-18f,1f,-16f)
            cubicTo(-5f,-12f,-13f,-14f,-16f,-19f)
        }
        for (i in 0..7) {
            val x = cos(i*2.4f) * (if (i < 4) 11f else 7f)
            val y = -30 + sin(i*2.4f)*7 - if (i < 4) 0 else 3
            shrub(x,y, 7.5f,lerp(crown,colors.light,(.3f-x*.02f)*.65f), shade)
            if (blossom) {
                oval(colors.light, x-2f, y-3.5f, 1.8f, 1.1f)
                oval(colors.leaf, x+2f, y-1.5f, 2.2f, 1.5f)
            }
        }
    }

    private fun DrawScope.shrub(x: Float, y: Float, r: Float, c: Color, shade: Color = darkLeaf) {
        oval(lerp(shade,c,.48f),x,y,r,r*.66f)
        oval(c,x-r*.33f,y-r*.38f,r*.76f,r*.6f)
        oval(c,x+r*.44f,y-r*.17f,r*.55f,r*.49f)
        oval(lerp(c,colors.light,.5f),x-r*.52f,y-r*.68f,r*.37f,r*.18f)
    }

    private fun DrawScope.stone(x: Float, y: Float, r: Float, c: Color) {
        oval(shadow,x+1,y+1,r*1.1f,r*.53f)
        oval(lerp(c,Color.Black,.34f),x,y-r*.19f,r,r*.55f)
        oval(c,x-r*.08f,y-r*.41f,r*.9f,r*.43f)
        oval(lerp(c,Ink,.26f),x-r*.29f,y-r*.59f,r*.44f,r*.15f)
    }

    private fun DrawScope.lantern(x: Float, y: Float) = translate(x,y) {
        val wood = Color(0xff49372b)
        line(wood,0f,0f,0f,-10f,2f)
        translate(0f,-10f) { drawCircle(halo,16f,Offset.Zero) }
        line(gold,0f,-8f,0f,-12f,5f)
        line(wood,-3.4f,-14.2f,3.4f,-14.2f,1.7f)
        drawCircle(Color(0xfffff1b5),1.8f,Offset(0f,-10f))
    }

    private fun DrawScope.accent(x: Float, y: Float) = translate(x,y) {
        when (scene.world.category) {
            Category.Fitness -> {
                line(Color(0xff604633),0f,0f,0f,-16f,1.5f)
                shape(Color(0xffe6a364)) { moveTo(0f,-16f); lineTo(9f,-14f); lineTo(0f,-10f) }
            }
            Category.Focus -> {
                line(Color(0xff684631),-5f,-1f,5f,-1f,4f)
                line(Color(0xffe2c98e),-4f,-5f,4f,-5f,3f)
                line(Color(0xffc87759),-4f,-8f,2f,-8f,2f)
            }
            Category.Mindfulness -> repeat(3) { stone(0f,-it*4f,6f-it*1.6f,Color(0xffa1aaa1)) }
            Category.Custom -> repeat(4) { drawCircle(gold,1.6f,Offset(3*cos(it*1.6f),3*sin(it*1.6f))) }
        }
    }
}
