package com.beehepbe.nywall

import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Build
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
        private val prefs: SharedPreferences = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        private var speedKey = "home_speed"
        private var yKey = "home_y"

        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var w = 0
        private var h = 0
        private var last = System.nanoTime()
        private val flakes = ArrayList<Flake>()
        private val stars = ArrayList<FloatArray>()
        private val back = ArrayList<FloatArray>()    // left, top, right
        private val front = ArrayList<FloatArray>()   // left, top, right
        private val windows = ArrayList<FloatArray>() // x, y
        private var winSize = 10f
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

        // Android 14+: lock-screen-only engine uses the "lock" settings, otherwise "home"
        private fun updateKeys() {
            val lockOnly = Build.VERSION.SDK_INT >= 34 &&
                (wallpaperFlags and WallpaperManager.FLAG_LOCK) != 0 &&
                (wallpaperFlags and WallpaperManager.FLAG_SYSTEM) == 0
            val k = if (lockOnly) "lock" else "home"
            speedKey = "${k}_speed"; yKey = "${k}_y"
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            w = width; h = height
            updateKeys()
            val rnd = Random(7)
            val horizon = h * 0.80f
            sky = LinearGradient(
                0f, 0f, 0f, horizon,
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

            back.clear(); front.clear(); windows.clear()
            var x = -10f
            while (x < w) {
                val bw = w * (0.08f + rnd.nextFloat() * 0.10f)
                back += floatArrayOf(x, h * (0.66f + rnd.nextFloat() * 0.12f), x + bw)
                x += bw
            }
            winSize = w * 0.014f
            val step = w * 0.034f
            x = -10f
            while (x < w) {
                val bw = w * (0.07f + rnd.nextFloat() * 0.09f)
                val top = h * (0.72f + rnd.nextFloat() * 0.14f)
                front += floatArrayOf(x, top, x + bw)
                var wy = top + step
                while (wy < top + h * 0.14f) {
                    var wx = x + step * 0.5f
                    while (wx < x + bw - winSize) {
                        if (rnd.nextFloat() < 0.4f) windows += floatArrayOf(wx, wy)
                        wx += step
                    }
                    wy += step * 1.2f
                }
                x += bw
            }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(frame)
            if (v) { updateKeys(); last = System.nanoTime(); handler.post(frame) }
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
            val speedMul = prefs.getFloat(speedKey, 1f)
            val yFrac = prefs.getFloat(yKey, 0.16f)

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
            val sx = w * 0.5f
            val sy = h * 0.74f + sin(t * 0.3f) * 6f
            p.shader = RadialGradient(
                sx, sy, w * 0.55f,
                intArrayOf(0xFFFFF3E0.toInt(), 0x99FFB300.toInt(), 0x00FF6F00),
                floatArrayOf(0.15f, 0.4f, 1f), Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sy, w * 0.55f, p); p.shader = null
            p.color = 0xFFFFF8E1.toInt(); c.drawCircle(sx, sy, w * 0.13f, p)

            // city: back layer, front layer (fills down to the screen bottom), windows, snow caps
            p.color = 0xFF3A1457.toInt()
            for (b in back) c.drawRect(b[0], b[1], b[2], h.toFloat(), p)
            p.color = 0xFF150B2B.toInt()
            for (b in front) c.drawRect(b[0], b[1], b[2], h.toFloat(), p)
            p.color = 0xFFFFD54F.toInt()
            for (wd in windows) c.drawRect(wd[0], wd[1], wd[0] + winSize, wd[1] + winSize * 1.5f, p)
            p.color = 0xFFF5FAFF.toInt()
            for (b in front) c.drawRect(b[0], b[1], b[2], b[1] + 6f, p)

            // snow
            p.color = Color.WHITE
            for (f in flakes) {
                f.y += f.speed * speedMul * dt
                f.x += sin(t * 0.8f + f.phase) * 20f * speedMul * dt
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

            val ty = h * yFrac
            titlePaint.textSize = w * 0.13f
            c.drawText("TÄZE ÝYLA", w / 2f, ty, titlePaint)
            labelPaint.textSize = w * 0.045f
            c.drawText("${target.year}", w / 2f, ty + w * 0.08f, labelPaint)

            numPaint.textSize = w * 0.12f
            val ny = ty + h * 0.12f
            for (i in 0..3) {
                val cx = w * (0.125f + 0.25f * i)
                c.drawText("%02d".format(vals[i]), cx, ny, numPaint)
                c.drawText(labels[i], cx, ny + w * 0.06f, labelPaint)
                if (i < 3) c.drawText(":", w * (0.25f + 0.25f * i), ny - w * 0.005f, numPaint)
            }
        }
    }
}
