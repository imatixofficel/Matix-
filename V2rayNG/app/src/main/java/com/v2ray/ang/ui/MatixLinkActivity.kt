package com.v2ray.ang.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.main.MainActivity

class MatixLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val code = intent.data?.getQueryParameter("code")
        val server = intent.data?.getQueryParameter("server")
        if (code == null || server == null || !server.startsWith("https://")) { finish(); return }
        AlertDialog.Builder(this)
            .setTitle("اتصال حساب Matix")
            .setMessage("به این سرور وصل شود؟\n$server")
            .setPositiveButton("اتصال") { _, _ -> link(server, code) }
            .setNegativeButton("لغو") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun link(server: String, code: String) = thread {
        val ok = runCatching {
            val post = URL("$server/api/app/link").openConnection() as HttpURLConnection
            post.doOutput = true
            post.setRequestProperty("content-type", "application/json")
            post.outputStream.use { it.write(JSONObject().put("code", code).toString().toByteArray()) }
            val token = JSONObject(post.inputStream.bufferedReader().readText()).getString("token")
            MatixSync.prefs(this).edit().putString("token", token).putString("server", server).apply()
            check(MatixSync.sync(this) >= 0)
        }.isSuccess
        runOnUiThread {
            Toast.makeText(this, if (ok) "حساب وصل شد" else "اتصال ناموفق بود", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).putExtra(AppConfig.EXTRA_REFRESH_AFTER_IMPORT, true))
            finish()
        }
    }
}
