package com.beehepbe.nywall

import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.sin
import kotlin.random.Random

class NewYearWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = SnowEngine()

    private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val phase: Float)

    private inner class SnowEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var w = 0
        private var h = 0
        private var last = System.nanoTime()
        private val flakes = ArrayList<Flake>()
        private val stars = ArrayList<FloatArray>()
        private val buildings = ArrayList<FloatArray>()   // left, top, right
        private val windows = ArrayList<FloatArray>()     // x, y
        private var sky: Shader? = null

        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER; setShadowLayer(18f, 0f, 4f, 0xFFFF4081.toInt())
        }
        private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER; setShadowLayer(14f, 0f, 3f, 0xFFFFB300.toInt())
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE0B2.toInt(); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        private val frame = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible) handler.postDelayed(this, 16)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            w = width; h = height
            val rnd = Random(7)
            sky = LinearGradient(
                0f, 0f, 0f, h * 0.8f,
                intArrayOf(0xFF140B3A.toInt(), 0xFF5B1A6E.toInt(), 0xFFD81B60.toInt(), 0xFFFF8F00.toInt(), 0xFFFFCC80.toInt()),
                floatArrayOf(0f, 0.3f, 0.55f, 0.8f, 1f), Shader.TileMode.CLAMP
            )
            flakes.clear()
            repeat(140) {
                flakes += Flake(
                    rnd.nextFloat() * w, rnd.nextFloat() * h,
                    2f + rnd.nextFloat() * 5f, 50f + rnd.nextFloat() * 130f, rnd.nextFloat() * 6.28f
                )
            }
            stars.clear()
            repeat(70) { stars += floatArrayOf(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.4f, rnd.nextFloat() * 6.28f) }
            buildings.clear(); windows.clear()
            val base = h * 0.8f
            var x = -10f
            while (x < w) {
                val bw = w * (0.07f + rnd.nextFloat() * 0.09f)
                val bh = h * (0.06f + rnd.nextFloat() * 0.17f)
                buildings += floatArrayOf(x, base - bh, x + bw)
                var wy = base - bh + 18f
                while (wy < base - 20f) {
                    var wx = x + 10f
                    while (wx < x + bw - 14f) {
                        if (rnd.nextFloat() < 0.4f) windows += floatArrayOf(wx, wy)
                        wx += 22f
                    }
                    wy += 30f
                }
                x += bw + 2f
            }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(frame)
            if (v) { last = System.nanoTime(); handler.post(frame) }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false; handler.removeCallbacks(frame)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val c = try { holder.lockCanvas() } catch (e: Exception) { null } ?: return
            try { render(c) } finally { holder.unlockCanvasAndPost(c) }
        }

        private fun render(c: Canvas) {
            if (w == 0) return
            val now = System.nanoTime()
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            val t = now / 1e9f
            val base = h * 0.8f

            // sky
            p.shader = sky; c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null

            // stars
            p.color = Color.WHITE
            for (s in stars) {
                p.alpha = (110 + 100 * sin(t * 2f + s[2])).toInt().coerceIn(0, 255)
                c.drawCircle(s[0], s[1], 2f, p)
            }
            p.alpha = 255

            // sun
            val sx = w * 0.5f; val sy = base - h * 0.03f + sin(t * 0.3f) * 6f
            p.shader = RadialGradient(
                sx, sy, w * 0.55f,
                intArrayOf(0xFFFFF3E0.toInt(), 0x99FFB300.toInt(), 0x00FF6F00),
                floatArrayOf(0.15f, 0.4f, 1f), Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sy, w * 0.55f, p); p.shader = null
            p.color = 0xFFFFF8E1.toInt(); c.drawCircle(sx, sy, w * 0.13f, p)

            // city
            p.color = 0xFF150B2B.toInt()
            for (b in buildings) c.drawRect(b[0], b[1], b[2], base + 4f, p)
            p.color = 0xFFFFD54F.toInt()
            for (wd in windows) c.drawRect(wd[0], wd[1], wd[0] + 9f, wd[1] + 14f, p)

            // snowy ground
            p.shader = LinearGradient(0f, base, 0f, h.toFloat(), 0xFFE3F2FD.toInt(), 0xFF90A4AE.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, base, w.toFloat(), h.toFloat(), p); p.shader = null

            // snow
            p.color = Color.WHITE
            for (f in flakes) {
                f.y += f.speed * dt
                f.x += sin(t * 0.8f + f.phase) * 20f * dt
                if (f.y > h + 10) { f.y = -10f; f.x = Random.nextFloat() * w }
                p.alpha = (140 + f.r * 22).toInt().coerceAtMost(255)
                c.drawCircle(f.x, f.y, f.r, p)
            }
            p.alpha = 255

            // countdown
            val nowT = LocalDateTime.now()
            val target = LocalDateTime.of(nowT.year + 1, 1, 1, 0, 0)
            val d = Duration.between(nowT, target)
            val vals = longArrayOf(d.toDays(), d.toHours() % 24, d.toMinutes() % 60, d.seconds % 60)
            val labels = arrayOf("gün", "sagat", "minut", "sekunt")

            titlePaint.textSize = w * 0.13f
            c.drawText("TÄZE ÝYLA", w / 2f, h * 0.16f, titlePaint)
            labelPaint.textSize = w * 0.045f
            c.drawText("${target.year}", w / 2f, h * 0.16f + w * 0.08f, labelPaint)

            numPaint.textSize = w * 0.12f
            val ny = h * 0.28f
            for (i in 0..3) {
                val cx = w * (0.125f + 0.25f * i)
                c.drawText("%02d".format(vals[i]), cx, ny, numPaint)
                c.drawText(labels[i], cx, ny + w * 0.06f, labelPaint)
                if (i < 3) c.drawText(":", w * (0.25f + 0.25f * i), ny - w * 0.005f, numPaint)
            }
        }
    }
}
