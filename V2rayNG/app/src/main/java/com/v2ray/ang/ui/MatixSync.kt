package com.v2ray.ang.ui

import android.content.Context
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MatixSync {
    fun prefs(c: Context) = c.getSharedPreferences("matix", Context.MODE_PRIVATE)

    const val SERVER = "MATIX_SERVER_URL"

    /** Blocking call: exchanges the personal code for a token, then syncs. */
    fun link(c: Context, code: String): Boolean = runCatching {
        val post = URL("$SERVER/api/app/link").openConnection() as HttpURLConnection
        post.doOutput = true
        post.connectTimeout = 10000
        post.readTimeout = 10000
        post.setRequestProperty("content-type", "application/json")
        post.outputStream.use { it.write(JSONObject().put("code", code.trim()).toString().toByteArray()) }
        val token = JSONObject(post.inputStream.bufferedReader().readText()).getString("token")
        prefs(c).edit().putString("token", token).apply()
        sync(c) >= 0
    }.getOrDefault(false)

    /** Blocking call. Returns the number of new subscriptions, or -1 on failure. */
    fun sync(c: Context): Int = runCatching {
        val p = prefs(c)
        val token = p.getString("token", null) ?: return -1
        val get = URL("$SERVER/api/app/sync").openConnection() as HttpURLConnection
        get.connectTimeout = 10000
        get.readTimeout = 10000
        get.setRequestProperty("authorization", "Bearer $token")
        val body = get.inputStream.bufferedReader().readText()
        val subs = JSONObject(body).getJSONArray("subs")
        val known = MmkvManager.decodeSubscriptions().map { it.subscription.url }
        var added = 0
        for (i in 0 until subs.length()) {
            val url = subs.getJSONObject(i).getString("url")
            if (url !in known) { AngConfigManager.importBatchConfig(url, "", false); added++ }
        }
        p.edit().putString("data", body).apply()
        if (added > 0) AngConfigManager.updateConfigViaSubAll()
        added
    }.getOrDefault(-1)
}
