package com.example.gatewayx

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class SplashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        val rain = CodeRainView(this)
        root.addView(rain, FrameLayout.LayoutParams(-1, -1))

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val logoText = TextView(this).apply {
            text = "𝙂𝘼𝙏𝙀𝙒𝘼𝙔 𝙓"
            textSize = 34f
            setTextColor(Color.parseColor("#C084FC"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            alpha = 0f
        }
        val subText = TextView(this).apply {
            text = "𝘐𝘯𝘪𝘵𝘪𝘢𝘭𝘪𝘻𝘪𝘯𝘨 𝘴𝘦𝘤𝘶𝘳𝘦 𝘨𝘢𝘵𝘦𝘸𝘢𝘺..."
            textSize = 13f
            setTextColor(Color.parseColor("#9690A8"))
            gravity = Gravity.CENTER
            alpha = 0f
            setPadding(0, 24, 0, 0)
        }
        center.addView(logoText)
        center.addView(subText)
        root.addView(center, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        setContentView(root)

        logoText.animate().alpha(1f).scaleX(1.1f).scaleY(1.1f)
            .setStartDelay(300).setDuration(900)
            .setInterpolator(OvershootInterpolator()).start()
        subText.animate().alpha(1f).setStartDelay(900).setDuration(700).start()

        val pulse = ValueAnimator.ofFloat(0.85f, 1f).apply {
            duration = 1200
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val v = it.animatedValue as Float
                logoText.alpha = v
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ pulse.start() }, 1300)

        Handler(Looper.getMainLooper()).postDelayed({
            rain.stop()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 10000)
    }
}
