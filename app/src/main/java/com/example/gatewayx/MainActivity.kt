package com.example.gatewayx

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {
    lateinit var p: SharedPreferences

    // ---------- Dark theme colors ----------
    val BG = Color.parseColor("#0A0A0F")
    val CARD = Color.parseColor("#17121F")
    val CODE_BG = Color.parseColor("#0D0D14")
    val TXT = Color.parseColor("#F2F0F7")
    val DIM = Color.parseColor("#9690A8")
    val ACCENT = Color.parseColor("#A855F7")
    val GREEN = Color.parseColor("#34D399")
    val RED = Color.parseColor("#F87171")
    val BLUE = Color.parseColor("#7EC8FF")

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

    // ---------- Header: logo with pulse + round Telegram button ----------
    fun headerRow(): LinearLayout {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = tv("GATEWAY X", 24f, ACCENT, true)
        ObjectAnimator.ofFloat(title, "alpha", 0.55f, 1f).apply {
            duration = 1300
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
        row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))

        val tgIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_telegram)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iflexcoding_expert")))
            }
        }
        row.addView(tgIcon, LinearLayout.LayoutParams(dp(40), dp(40)))
        return row
    }

    // ---------- Onboarding ----------
    fun showOnboarding() {
        val l = col()
        l.gravity = Gravity.CENTER_VERTICAL
        add(l, headerRow())
        add(l, tv("Payment Verification Setup", 13f, DIM), 4)
        add(l, tv("Which bank do you receive payments from?\nEnter the SMS sender name (example: HDFCBK)",
            14f, TXT), 36)
        val bankInput = EditText(this).apply {
            hint = "e.g. HDFCBK"
            background = box(CARD, 12)
            setTextColor(TXT)
            setHintTextColor(DIM)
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

    // ---------- Colored JSON response viewer ----------
    fun showJsonResponse(container: LinearLayout, json: JSONObject, success: Boolean) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CODE_BG, 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val headerRow2 = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        headerRow2.addView(tv("API Response", 13f, DIM, true), LinearLayout.LayoutParams(0, -2, 1f))
        val copyBtn = tv("Copy", 12f, ACCENT, true)
        copyBtn.setPadding(dp(10), dp(4), dp(10), dp(4))
        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("response", json.toString(2)))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        headerRow2.addView(copyBtn)
        card.addView(headerRow2)

        val statusTv = tv(if (success) "✓ SUCCESS" else "✗ ERROR", 13f, if (success) GREEN else RED, true)
        statusTv.setPadding(0, dp(6), 0, dp(6))
        card.addView(statusTv)

        card.addView(jsonTextView(json.toString(2)))
        container.removeAllViews()
        container.addView(card)
    }

    fun jsonTextView(pretty: String): TextView {
        val spannable = SpannableStringBuilder(pretty)
        for (m in Regex("\"[^\"]+\"\\s*:").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(ACCENT), m.range.first, m.range.last + 1, 0)
        }
        for (m in Regex(":\\s*\"[^\"]*\"").findAll(pretty)) {
            val segment = pretty.substring(m.range.first, m.range.last + 1)
            val quoteIndex = segment.indexOf("\"")
            val start = m.range.first + quoteIndex
            spannable.setSpan(ForegroundColorSpan(BLUE), start, m.range.last + 1, 0)
        }
        for (m in Regex("\\btrue\\b").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(GREEN), m.range.first, m.range.last + 1, 0)
        }
        for (m in Regex("\\bfalse\\b|\\bnull\\b").findAll(pretty)) {
            spannable.setSpan(ForegroundColorSpan(RED), m.range.first, m.range.last + 1, 0)
        }
        return TextView(this).apply {
            text = spannable
            textSize = 12f
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
    }

    // ---------- API usage instructions card ----------
    fun apiUsageCard(apiKeyStr: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CODE_BG, 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        card.addView(tv("HOW TO USE THIS API", 12f, DIM, true))
        card.addView(tv("1. Create an order", 13f, ACCENT, true).apply { setPadding(0, dp(10), 0, dp(4)) })
        card.addView(jsonTextView(
            "POST ${Config.SERVER_URL}/api/order\n" +
            "Header: X-API-Key: $apiKeyStr\n" +
            "{\n  \"order_id\": \"A101\",\n  \"amount\": 100\n}"
        ))
        card.addView(tv("Response gives you pay_amount — the exact amount the customer must pay.",
            11f, DIM).apply { setPadding(0, dp(6), 0, 0) })

        card.addView(tv("2. Verify the order", 13f, ACCENT, true).apply { setPadding(0, dp(16), 0, dp(4)) })
        card.addView(jsonTextView(
            "GET ${Config.SERVER_URL}/api/verify/A101\n" +
            "Header: X-API-Key: $apiKeyStr"
        ))
        card.addView(tv("Response status will be \"paid\" once the bank SMS is detected.",
            11f, DIM).apply { setPadding(0, dp(6), 0, 0) })

        card.addView(tv("3. Check your stats", 13f, ACCENT, true).apply { setPadding(0, dp(16), 0, dp(4)) })
        card.addView(jsonTextView(
            "GET ${Config.SERVER_URL}/api/stats\n" +
            "Header: X-API-Key: $apiKeyStr"
        ))
        return card
    }

    // ---------- Dashboard ----------
    fun showDashboard() {
        val root = col()
        val sv = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }

        add(root, headerRow(), 0)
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

        val statTriple = run {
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
            Triple(a, bC, cC)
        }
        val vTotal = statTriple.first
        val vPending = statTriple.second
        val vCompleted = statTriple.third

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

        add(root, apiUsageCard(apiKeyStr), 20)

        val footer = tv("Developer - VANSH", 13f, ACCENT, true)
        footer.gravity = Gravity.CENTER
        ObjectAnimator.ofFloat(footer, "alpha", 0.4f, 1f).apply {
            duration = 1400
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
        add(root, footer, 24)

        setContentView(sv)
        refreshBtn.performClick()
    }
}
