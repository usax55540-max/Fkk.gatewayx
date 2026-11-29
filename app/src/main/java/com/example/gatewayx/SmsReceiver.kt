package com.example.gatewayx

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(i)
        if (msgs.isNullOrEmpty()) return
        val sender = msgs[0].originatingAddress ?: ""
        val body = msgs.joinToString("") { it.messageBody ?: "" }

        val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val apiKey = p.getString("api_key", "") ?: ""
        if (apiKey.isEmpty()) return

        val pending = goAsync()
        Thread {
            try {
                val json = JSONObject().put("sender", sender).put("body", body).toString()
                val conn = URL(Config.SERVER_URL + "/device/sms").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 20000
                conn.readTimeout = 20000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("X-API-Key", apiKey)
                conn.outputStream.use { it.write(json.toByteArray()) }
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}
