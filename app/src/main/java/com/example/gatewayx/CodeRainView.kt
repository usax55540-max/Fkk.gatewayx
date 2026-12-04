package com.example.gatewayx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.View
import kotlin.random.Random

class CodeRainView(context: Context) : View(context) {
    private val chars = "01{}()[]<>/\\#$%;=+-*GATEWAYX".toCharArray()
    private val columns = mutableListOf<Column>()
    private val stars = mutableListOf<Star>()
    private val paint = Paint().apply { isAntiAlias = true; textSize = 34f }
    private val starPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE }
    private val handler = Handler(Looper.getMainLooper())
    private var running = true

    data class Column(var x: Float, var y: Float, var speed: Float, var text: String)
    data class Star(var x: Float, var y: Float, var r: Float, var alpha: Int, var phase: Float)

    init {
        setBackgroundColor(Color.parseColor("#05050A"))
        post {
            val w = width.takeIf { it > 0 } ?: 1080
            val h = height.takeIf { it > 0 } ?: 2000
            repeat((w / 60)) {
                columns.add(Column(
                    x = (it * 60).toFloat(),
                    y = Random.nextInt(-h, 0).toFloat(),
                    speed = Random.nextInt(8, 22).toFloat(),
                    text = chars.random().toString()
                ))
            }
            repeat(90) {
                stars.add(Star(
                    x = Random.nextInt(0, w).toFloat(),
                    y = Random.nextInt(0, h).toFloat(),
                    r = Random.nextInt(1, 4).toFloat(),
                    alpha = Random.nextInt(60, 255),
                    phase = Random.nextFloat() * 6.28f
                ))
            }
            startLoop()
        }
    }

    private fun startLoop() {
        val r = object : Runnable {
            override fun run() {
                if (!running) return
                invalidate()
                handler.postDelayed(this, 40)
            }
        }
        handler.post(r)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#05050A"))

        for (s in stars) {
            s.phase += 0.08f
            val twinkle = (Math.sin(s.phase.toDouble()) * 60 + 150).toInt().coerceIn(40, 255)
            starPaint.alpha = twinkle
            canvas.drawCircle(s.x, s.y, s.r, starPaint)
        }

        for (c in columns) {
            c.y += c.speed
            if (c.y > height + 40) {
                c.y = -40f
                c.text = chars.random().toString()
            }
            paint.color = Color.parseColor("#A855F7")
            paint.alpha = 230
            canvas.drawText(c.text, c.x, c.y, paint)
            paint.color = Color.parseColor("#C084FC")
            paint.alpha = 90
            canvas.drawText(c.text, c.x, c.y - 34, paint)
            paint.alpha = 40
            canvas.drawText(c.text, c.x, c.y - 68, paint)
        }
    }

    fun stop() {
        running = false
    }
}
