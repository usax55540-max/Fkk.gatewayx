package com.example.gatewayx

import android.Manifest
import android.animation.ObjectAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {
    lateinit var p: SharedPreferences
    val BG = Color.parseColor("#FFFFFF")
    val CARD = Color.parseColor("#F5F5F7")
    val TXT = Color.parseColor("#111111")
    val DIM = Color.parseColor("#6B6B6B")
    val ACCENT = Color.parseColor("#0A0A0A")

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun box(c: Int, r: Int = 16) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }

    fun tv(t: String, s: Float = 14f, c: Int = TXT, b: Boolean = false) = TextView(this).apply {
        text = t; textSize = s; setTextColor(c); if (b) setTypeface(null, Typeface.BOLD)
    }

    fun btn(t: String, bg: Int, fg: Int, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; background = box(bg, 12); setTextColor(fg)
        setOnClickListener { f() }
    }

    fun col() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(48), dp(24), dp(24))
        setBackgroundColor(BG)
    }

    fun add(parent: LinearLayout, v: View, top: Int = 12) {
        parent.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }

    fun deviceId(): String =
        Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown-device"

    // ---------- Stylized (italic bold) text helper ----------
    fun styleText(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            out.append(when {
                ch in 'A'..'Z' -> (0x1D63C + (ch - 'A')).toChar()
                ch in 'a'..'z' -> (0x1D656 + (ch - 'a')).toChar()
                else -> ch
            })
        }
        return out.toString()
    }

    fun api(method: String, path: String, body: String? = null, apiKey: String? = null,
            cb: (Int, JSONObject) -> Unit) {
        Thread {
            var code = 0
            var js: JSONObject
            try {
                val c = URL(Config.SERVER_URL + path).openConnection() as HttpURLConnection
                c.requestMethod = method
                c.connectTimeout = 60000
                c.readTimeout = 60000
                c.setRequestProperty("Content-Type", "application/json")
                if (apiKey != null) c.setRequestProperty("X-API-Key", apiKey)
                if (body != null) {
                    c.doOutput = true
                    c.outputStream.use { it.write(body.toByteArray()) }
                }
                code = c.responseCode
                val s = (if (code < 400) c.inputStream else c.errorStream).bufferedReader().readText()
                js = JSONObject(s)
            } catch (e: Exception) {
                js = JSONObject().put("error", e.message ?: "Network error")
            }
            runOnUiThread { cb(code, js) }
        }.start()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("cfg", MODE_PRIVATE)
        val key = p.getString("api_key", "") ?: ""
        if (key.isEmpty()) showOnboarding() else showDashboard()
    }

    // ---------- Onboarding: ask bank SMS sender name ----------
    fun showOnboarding() {
        val l = col()
        l.gravity = Gravity.CENTER_VERTICAL
        add(l, tv("GATEWAY X", 30f, ACCENT, true).apply { gravity = Gravity.CENTER })
        add(l, tv("Payment Verification Setup", 13f, DIM).apply { gravity = Gravity.CENTER }, 4)
        add(l, tv("Which bank do you receive payments from?\nEnter the SMS sender name (example: HDFCBK)",
            14f, TXT), 36)
        val bankInput = EditText(this).apply {
            hint = "e.g. HDFCBK"
            background = box(CARD, 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        add(l, bankInput, 14)
        val status = tv("", 13f, DIM)
        val submit = btn("Continue", ACCENT, Color.WHITE) {
            val bankName = bankInput.text.toString().trim().uppercase()
            if (bankName.isEmpty()) {
                status.text = "Please enter your bank SMS sender name."
                return@btn
            }
            status.text = "Registering..."
            val payload = JSONObject().put("device_id", deviceId()).put("bank_name", bankName).toString()
            api("POST", "/register", payload) { code, j ->
                if (code == 200 && j.has("api_key")) {
                    p.edit().putString("api_key", j.getString("api_key"))
                        .putString("bank_name", j.getString("bank_name")).apply()
                    showDashboard()
                } else {
                    status.text = j.optString("error", "Something went wrong. Please try again.")
                }
            }
        }
        add(l, submit, 22)
        add(l, status, 14)
        setContentView(l)
    }

    // ---------- Telegram support button ----------
    fun telegramButton(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(Color.parseColor("#1B3A5C"), 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iflexcoding_expert"))
                startActivity(intent)
            }
        }
        row.addView(tv(styleText("Telegram Support"), 15f, Color.parseColor("#7EC8FF"), true),
            LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(tv("➜", 18f, Color.parseColor("#7EC8FF")))
        return row
    }

    // ---------- Developer - VANSH glowing footer ----------
    fun developerFooter(): TextView {
        val footer = tv(styleText("Developer - VANSH"), 13f, Color.parseColor("#C084FC"), true)
        footer.gravity = Gravity.CENTER
        val glow = ObjectAnimator.ofFloat(footer, "alpha", 0.4f, 1f).apply {
            duration = 1400
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
        }
        glow.start()
        return footer
    }

    // ---------- Colored JSON response viewer ----------
    fun showJsonResponse(container: LinearLayout, json: JSONObject, success: Boolean) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(Color.parseColor("#0D0D14"), 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val headerRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        headerRow.addView(tv(styleText("API Response"), 13f, Color.parseColor("#9690A8"), true),
            LinearLayout.LayoutParams(0, -2, 1f))
        val copyBtn = tv("Copy", 12f, Color.parseColor("#A855F7"), true)
        copyBtn.setPadding(dp(10), dp(4), dp(10), dp(4))
        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("response", json.toString(2)))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        headerRow.addView(copyBtn)
        card.addView(headerRow)

        val statusTv = tv(
            if (success) "✓ ${styleText("SUCCESS")}" else "✗ ${styleText("ERROR")}",
            13f,
            if (success) Color.parseColor("#34D399") else Color.parseColor("#F87171"),
            true
        )
        statusTv.setPadding(0, dp(6), 0, dp(6))
        card.addView(statusTv)

        val pretty = json.toString(2)
        val spannable = SpannableStringBuilder(pretty)
        val keyColor = Color.parseColor("#C084FC")
        val stringColor = Color.parseColor("#7EC8FF")
        val trueColor = Color.parseColor("#34D399")
        val falseColor = Color.parseColor("#F87171")

        for (m in Regex("\"[^\"]+\"\\s*:").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(keyColor), m.range.first, m.range.last + 1, 0)
        }
        for (m in Regex(":\\s*\"[^\"]*\"").findAll(pretty)) {
            val quoteIndex = pretty.substring(m.range.first, m.range.last + 1).indexOf("\"")
            val start = m.range.first + quoteIndex
            spannable.setSpan(ForegroundColorSpan(stringColor), start, m.range.last + 1, 0)
        }
        for (m in Regex("\\btrue\\b").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(trueColor), m.range.first, m.range.last + 1, 0)
        }
        for (m in Regex("\\bfalse\\b|\\bnull\\b").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(falseColor), m.range.first, m.range.last + 1, 0)
        }

        val bodyTv = TextView(this).apply {
            text = spannable
            textSize = 12f
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        card.addView(bodyTv, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        container.removeAllViews()
        container.addView(card)
    }

    // ---------- Dashboard ----------
    fun showDashboard() {
        val root = col()
        val sv = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }

        add(root, tv("GATEWAY X", 26f, ACCENT, true), 0)
        add(root, tv("Payment Verification Dashboard", 13f, DIM), 2)

        val bank = p.getString("bank_name", "-") ?: "-"
        val card1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        card1.addView(tv("REGISTERED BANK", 11f, DIM))
        card1.addView(tv(bank, 18f, TXT, true))
        add(root, card1, 24)

        val apiKeyStr = p.getString("api_key", "") ?: ""
        val keyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        keyCard.addView(tv("YOUR API KEY", 11f, DIM))
        val keyTv = tv(apiKeyStr, 13f, TXT).apply { setTextIsSelectable(true) }
        keyCard.addView(keyTv)
        val copyKeyBtn = btn("Copy API Key", ACCENT, Color.WHITE) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("api_key", keyTv.text.toString()))
            Toast.makeText(this, "API key copied", Toast.LENGTH_SHORT).show()
        }
        keyCard.addView(copyKeyBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        add(root, keyCard, 14)

        val urlCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        urlCard.addView(tv("SERVER URL", 11f, DIM))
        val urlTv = tv(Config.SERVER_URL, 13f, TXT).apply { setTextIsSelectable(true) }
        urlCard.addView(urlTv)
        val copyUrlBtn = btn("Copy Server URL", CARD, TXT) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("url", urlTv.text.toString()))
            Toast.makeText(this, "Server URL copied", Toast.LENGTH_SHORT).show()
        }
        urlCard.addView(copyUrlBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        add(root, urlCard, 14)

        fun statRow(): Triple<TextView, TextView, TextView> {
            val row = LinearLayout(this)
            fun statCard(label: String): TextView {
                val c = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; background = box(CARD)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                c.addView(tv(label, 10f, DIM))
                val v = tv("-", 20f, ACCENT, true)
                c.addView(v)
                row.addView(c, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
                return v
            }
            val a = statCard("TOTAL")
            val bC = statCard("PENDING")
            val cC = statCard("COMPLETED")
            add(root, row, 20)
            return Triple(a, bC, cC)
        }
        val (vTotal, vPending, vCompleted) = statRow()

        val jsonContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        add(root, jsonContainer, 14)

        val refreshBtn = btn("Refresh Stats", ACCENT, Color.WHITE) {
            api("GET", "/api/stats", null, apiKeyStr) { code, j ->
                showJsonResponse(jsonContainer, j, code == 200)
                if (code == 200) {
                    vTotal.text = j.optInt("total_orders", 0).toString()
                    vPending.text = j.optInt("pending_orders", 0).toString()
                    vCompleted.text = j.optInt("completed_orders", 0).toString()
                } else {
                    Toast.makeText(this, j.optString("error", "Could not load stats"), Toast.LENGTH_LONG).show()
                }
            }
        }
        add(root, refreshBtn, 18)

        add(root, telegramButton(), 24)
        add(root, developerFooter(), 20)

        setContentView(sv)
        refreshBtn.performClick()
    }
}
