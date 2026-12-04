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
import android.widget.FrameLayout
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

    val BG = Color.parseColor("#0A0A0F")
    val CARD = Color.parseColor("#17121F")
    val CODE_BG = Color.parseColor("#0D0D14")
    val TXT = Color.parseColor("#F2F0F7")
    val DIM = Color.parseColor("#9690A8")
    val ACCENT = Color.parseColor("#A855F7")
    val ACCENT2 = Color.parseColor("#7C3AED")
    val GREEN = Color.parseColor("#34D399")
    val RED = Color.parseColor("#F87171")
    val BLUE = Color.parseColor("#7EC8FF")

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun box(c: Int, r: Int = 16) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    fun borderBox(c: Int, borderColor: Int, r: Int = 16) = GradientDrawable().apply {
        setColor(c); cornerRadius = dp(r).toFloat(); setStroke(dp(1), borderColor)
    }

    fun tv(t: String, s: Float = 14f, c: Int = TXT, b: Boolean = false) = TextView(this).apply {
        text = t; textSize = s; setTextColor(c); if (b) setTypeface(null, Typeface.BOLD)
    }

    fun btn(t: String, bg: Int, fg: Int, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; background = box(bg, 12); setTextColor(fg)
        setOnClickListener { f() }
    }

    fun col() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(44), dp(20), dp(24))
    }

    fun add(parent: LinearLayout, v: View, top: Int = 12) {
        parent.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }

    fun deviceId(): String =
        Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown-device"

    fun currentApiKey(): String = p.getString("api_key", "") ?: ""

    // ---------- Corner pulse dots (decorative, all 4 corners) ----------
    fun wrapWithCorners(content: View): FrameLayout {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(BG)
        frame.addView(content, FrameLayout.LayoutParams(-1, -1))

        fun dot(gravity: Int): View {
            val d = View(this)
            d.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ACCENT)
            }
            val size = dp(10)
            val lp = FrameLayout.LayoutParams(size, size, gravity)
            lp.setMargins(dp(14), dp(14), dp(14), dp(14))
            frame.addView(d, lp)
            ObjectAnimator.ofFloat(d, "alpha", 0.15f, 0.8f).apply {
                duration = 1500 + (Math.random() * 600).toLong()
                repeatMode = ObjectAnimator.REVERSE
                repeatCount = ObjectAnimator.INFINITE
                interpolator = LinearInterpolator()
                start()
            }
            return d
        }
        dot(Gravity.TOP or Gravity.START)
        dot(Gravity.TOP or Gravity.END)
        dot(Gravity.BOTTOM or Gravity.START)
        dot(Gravity.BOTTOM or Gravity.END)
        return frame
    }

    // ---------- Networking ----------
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

    fun apiOwner(method: String, path: String, body: String? = null, ownerPw: String,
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
                c.setRequestProperty("X-Owner-Password", ownerPw)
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
        val key = currentApiKey()
        if (key.isEmpty()) setContentView(wrapWithCorners(buildOnboarding()))
        else setContentView(wrapWithCorners(buildDashboard()))
    }

    // ---------- Premium header: logo + GATEWAY X + Developer-VANSH box + Telegram ----------
    fun headerBlock(): LinearLayout {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Developer - VANSH premium box
        val devBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = borderBox(Color.parseColor("#1A1326"), ACCENT, 14)
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        val devText = tv("DEVELOPER  -  VANSH", 15f, ACCENT, true)
        devBox.addView(devText)
        ObjectAnimator.ofFloat(devText, "alpha", 0.55f, 1f).apply {
            duration = 1300
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
        wrap.addView(devBox, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // Logo + title row
        val logoRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(18), 0, 0)
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.ic_logo) }
        logoRow.addView(logo, LinearLayout.LayoutParams(dp(42), dp(42)))
        val title = tv("GATEWAY X", 24f, ACCENT, true).apply { setPadding(dp(10), 0, 0, 0) }
        ObjectAnimator.ofFloat(title, "alpha", 0.6f, 1f).apply {
            duration = 1400
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
        logoRow.addView(title)
        wrap.addView(logoRow)

        wrap.addView(tv("Payment Verification Platform", 12f, DIM).apply {
            setPadding(0, dp(4), 0, 0)
        })

        return wrap
    }

    fun telegramSupportRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(Color.parseColor("#13202E"), 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iflexcoding_expert")))
            }
        }
        val icon = ImageView(this).apply { setImageResource(R.drawable.ic_telegram) }
        row.addView(icon, LinearLayout.LayoutParams(dp(32), dp(32)))
        row.addView(tv("For Support", 14f, BLUE, true).apply { setPadding(dp(12), 0, 0, 0) },
            LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    // ---------- Onboarding ----------
    fun buildOnboarding(): LinearLayout {
        val l = col()
        l.gravity = Gravity.CENTER_VERTICAL
        add(l, headerBlock(), 0)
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
                    setContentView(wrapWithCorners(buildDashboard()))
                } else {
                    status.text = j.optString("error", "Something went wrong. Please try again.")
                }
            }
        }
        add(l, submit, 22)
        add(l, status, 14)
        return l
    }

    // ---------- JSON colorer (green/red success-error, syntax colored) ----------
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

    fun codeBlockCard(title: String, jsonSample: String, note: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CODE_BG, 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val headerRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        headerRow.addView(tv(title, 13f, ACCENT, true), LinearLayout.LayoutParams(0, -2, 1f))
        val copyBtn = tv("Copy", 12f, ACCENT, true)
        copyBtn.setPadding(dp(10), dp(4), dp(10), dp(4))
        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("code", jsonSample))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        headerRow.addView(copyBtn)
        card.addView(headerRow)
        card.addView(jsonTextView(jsonSample), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        card.addView(tv(note, 11f, DIM).apply { setPadding(0, dp(8), 0, 0) })
        return card
    }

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

    // ---------- Dashboard ----------
    fun buildDashboard(): ScrollView {
        val root = col()
        val sv = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }

        add(root, headerBlock(), 0)

        val bank = p.getString("bank_name", "-") ?: "-"
        val card1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        card1.addView(tv("REGISTERED BANK", 11f, DIM))
        card1.addView(tv(bank, 18f, TXT, true))
        add(root, card1, 24)

        // ---- API key management card ----
        val apiKeyStr = currentApiKey()
        val keyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        keyCard.addView(tv("YOUR API KEY", 11f, DIM))
        val keyTv = tv(apiKeyStr, 13f, TXT).apply { setTextIsSelectable(true) }
        keyCard.addView(keyTv)

        val keyBtnRow = LinearLayout(this)
        keyBtnRow.addView(btn("Copy", CARD, TXT) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("api_key", keyTv.text.toString()))
            Toast.makeText(this, "API key copied", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
        keyBtnRow.addView(btn("Generate New", ACCENT, Color.WHITE) {
            api("POST", "/api/key/regenerate", "{}", apiKeyStr) { code, j ->
                if (code == 200 && j.has("api_key")) {
                    p.edit().putString("api_key", j.getString("api_key")).apply()
                    Toast.makeText(this, "New API key generated", Toast.LENGTH_SHORT).show()
                    setContentView(wrapWithCorners(buildDashboard()))
                } else {
                    Toast.makeText(this, j.optString("error", "Could not regenerate"), Toast.LENGTH_LONG).show()
                }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), 0, dp(6), 0) })
        keyBtnRow.addView(btn("Revoke", RED, Color.WHITE) {
            api("POST", "/api/key/revoke", "{}", apiKeyStr) { code, j ->
                if (code == 200) {
                    Toast.makeText(this, "Key revoked. Tap Generate New to get a fresh one.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, j.optString("error", "Could not revoke"), Toast.LENGTH_LONG).show()
                }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
        keyCard.addView(keyBtnRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        add(root, keyCard, 14)

        // ---- Server URL card ----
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

        // ---- Stats ----
        val statRow = LinearLayout(this)
        fun statCard(label: String): TextView {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = box(CARD)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            c.addView(tv(label, 10f, DIM))
            val v = tv("-", 20f, ACCENT, true)
            c.addView(v)
            statRow.addView(c, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
            return v
        }
        val vTotal = statCard("TOTAL")
        val vPending = statCard("PENDING")
        val vCompleted = statCard("COMPLETED")
        add(root, statRow, 20)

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

        // ---- API Response examples: create / verify / check status ----
        add(root, tv("API RESPONSE", 13f, DIM, true), 26)
        add(root, codeBlockCard(
            "To Create Order",
            "POST ${Config.SERVER_URL}/api/order\nHeader: X-API-Key: $apiKeyStr\n{\n  \"order_id\": \"A101\",\n  \"amount\": 100\n}",
            "Returns pay_amount - the exact amount the customer must pay."
        ), 10)
        add(root, codeBlockCard(
            "To Verify Order",
            "GET ${Config.SERVER_URL}/api/verify/A101\nHeader: X-API-Key: $apiKeyStr",
            "Status becomes \"paid\" automatically once the bank SMS is detected."
        ), 12)
        add(root, codeBlockCard(
            "To Check Status",
            "GET ${Config.SERVER_URL}/api/stats\nHeader: X-API-Key: $apiKeyStr",
            "Returns total_orders, pending_orders, completed_orders, total_amount_received."
        ), 12)

        // ---- Owner Panel entry ----
        add(root, tv("OWNER ACCESS", 13f, DIM, true), 28)
        val ownerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(CARD); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val ownerPwInput = EditText(this).apply {
            hint = "Owner password"
            inputType = 129
            background = box(BG, 10)
            setTextColor(TXT)
            setHintTextColor(DIM)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        ownerCard.addView(ownerPwInput)
        val ownerLoginBtn = btn("Open Owner Panel", ACCENT, Color.WHITE) {
            val pw = ownerPwInput.text.toString()
            setContentView(wrapWithCorners(buildOwnerPanel(pw)))
        }
        ownerCard.addView(ownerLoginBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        add(root, ownerCard, 10)

        add(root, telegramSupportRow(), 24)

        sv.post { refreshBtn.performClick() }
        return sv
    }

    // ---------- Owner Panel (inside the app) ----------
    fun buildOwnerPanel(ownerPw: String): ScrollView {
        val root = col()
        val sv = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }

        add(root, headerBlock(), 0)
        add(root, btn("<- Back to Dashboard", CARD, TXT) {
            setContentView(wrapWithCorners(buildDashboard()))
        }, 18)
        add(root, tv("All Registered Users", 15f, TXT, true), 20)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        add(root, list, 12)

        fun loadUsers() {
            apiOwner("GET", "/owner/users", null, ownerPw) { code, j ->
                list.removeAllViews()
                if (code != 200) {
                    list.addView(tv(j.optString("error", "Could not load users"), 13f, RED))
                    return@apiOwner
                }
                val arr = j.getJSONArray("users")
                for (i in 0 until arr.length()) {
                    val u = arr.getJSONObject(i)
                    val apiKey = u.getString("api_key")
                    val blocked = u.optBoolean("blocked", false)
                    val revoked = u.optBoolean("revoked", false)

                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = box(CARD)
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                    }
                    card.addView(tv(u.optString("bank_name", "-"), 16f, TXT, true))
                    card.addView(tv(
                        (if (blocked) "BLOCKED" else "ACTIVE") + (if (revoked) " - SELF-REVOKED" else ""),
                        12f, if (blocked) RED else GREEN, true
                    ).apply { setPadding(0, dp(2), 0, dp(4)) })
                    card.addView(tv(apiKey, 11f, DIM).apply { setTextIsSelectable(true) })
                    card.addView(tv("Orders: ${u.optInt("total", 0)}  |  Paid: ${u.optInt("paid", 0)}  |  Pending: ${u.optInt("pending", 0)}",
                        12f, DIM).apply { setPadding(0, dp(4), 0, 0) })

                    val row = LinearLayout(this)
                    row.addView(btn("View Details", CARD, TXT) {
                        setContentView(wrapWithCorners(buildUserDetail(ownerPw, apiKey)))
                    }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
                    row.addView(btn(if (blocked) "Unblock" else "Block",
                        if (blocked) GREEN else RED, Color.WHITE) {
                        val path = if (blocked) "/owner/unblock" else "/owner/block"
                        apiOwner("POST", path, JSONObject().put("api_key", apiKey).toString(), ownerPw) { _, _ ->
                            loadUsers()
                        }
                    }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
                    card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

                    add(list, card, 10)
                }
                if (arr.length() == 0) list.addView(tv("No users registered yet.", 13f, DIM))
            }
        }
        loadUsers()
        return sv
    }

    fun buildUserDetail(ownerPw: String, apiKey: String): ScrollView {
        val root = col()
        val sv = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }

        add(root, headerBlock(), 0)
        add(root, btn("<- Back to Owner Panel", CARD, TXT) {
            setContentView(wrapWithCorners(buildOwnerPanel(ownerPw)))
        }, 18)

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        add(root, content, 16)

        fun load() {
            apiOwner("GET", "/owner/user_detail/$apiKey", null, ownerPw) { code, j ->
                content.removeAllViews()
                if (code != 200) {
                    content.addView(tv(j.optString("error", "Could not load"), 13f, RED))
                    return@apiOwner
                }
                content.addView(tv(j.optString("bank_name", "-"), 20f, TXT, true))
                content.addView(tv("Live Bank SMS Log", 14f, ACCENT, true).apply { setPadding(0, dp(18), 0, dp(8)) })

                val smsArr = j.getJSONArray("sms")
                if (smsArr.length() == 0) {
                    content.addView(tv("No SMS received yet from this device.", 12f, DIM))
                }
                for (i in 0 until smsArr.length()) {
                    val s = smsArr.getJSONObject(i)
                    val c = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = box(CODE_BG, 10)
                        setPadding(dp(12), dp(8), dp(12), dp(8))
                    }
                    c.addView(tv("${s.optString("sender", "-")} — Rs ${if (s.isNull("amount")) "-" else s.get("amount")}",
                        12f, TXT, true))
                    c.addView(tv(s.optString("status", "-"), 11f,
                        if (s.optString("status", "").startsWith("PAID")) GREEN else DIM))
                    content.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                }

                content.addView(tv("Orders (manual verify if needed)", 14f, ACCENT, true).apply {
                    setPadding(0, dp(22), 0, dp(8))
                })
                val ordersArr = j.getJSONArray("orders")
                if (ordersArr.length() == 0) {
                    content.addView(tv("No orders yet.", 12f, DIM))
                }
                for (i in 0 until ordersArr.length()) {
                    val o = ordersArr.getJSONObject(i)
                    val status = o.optString("status", "-")
                    val orderId = o.optString("order_id", "-")
                    val c = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = box(CARD, 10)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }
                    c.addView(tv("Rs ${o.optDouble("amount", 0.0)}  —  $status", 13f,
                        if (status == "paid") GREEN else if (status == "pending") ACCENT else DIM, true))
                    c.addView(tv(orderId, 11f, DIM))
                    if (status == "pending" || status == "expired") {
                        c.addView(btn("Mark As Paid (Manual Verify)", GREEN, Color.parseColor("#07140F")) {
                            apiOwner("POST", "/owner/manual_verify",
                                JSONObject().put("api_key", apiKey).put("order_id", orderId).toString(),
                                ownerPw) { code2, j2 ->
                                if (code2 == 200) {
                                    Toast.makeText(this, "Order marked as paid", Toast.LENGTH_SHORT).show()
                                    load()
                                } else {
                                    Toast.makeText(this, j2.optString("error", "Failed"), Toast.LENGTH_LONG).show()
                                }
                            }
                        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    }
                    content.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                }
            }
        }
        load()
        return sv
    }
}
