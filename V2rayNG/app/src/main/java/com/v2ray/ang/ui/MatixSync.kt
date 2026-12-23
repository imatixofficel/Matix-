package com.v2ray.ang.ui

import android.content.Context
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MatixSync {
    fun prefs(c: Context) = c.getSharedPreferences("matix", Context.MODE_PRIVATE)

    /** Blocking call. Returns the number of new subscriptions, or -1 on failure. */
    fun sync(c: Context): Int = runCatching {
        val p = prefs(c)
        val token = p.getString("token", null) ?: return -1
        val get = URL(p.getString("server", "") + "/api/app/sync").openConnection() as HttpURLConnection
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
