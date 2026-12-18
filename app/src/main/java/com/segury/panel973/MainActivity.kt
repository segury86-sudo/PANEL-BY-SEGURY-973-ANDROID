package com.segury.panel973

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.NetworkInterface
import java.security.MessageDigest
import android.util.Base64

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val appStartElapsed = SystemClock.elapsedRealtime()
    private var pendingReport: String? = null
    private val createReportRequest = 9731

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 11, 13)
        window.navigationBarColor = android.graphics.Color.rgb(8, 11, 13)

        web = WebView(this)
        web.setBackgroundColor(android.graphics.Color.rgb(8, 11, 13))
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true // Necesario para cargar los assets locales empaquetados.
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return !isTrustedLocalUrl(request.url)
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                return !isTrustedLocalUrl(Uri.parse(url))
            }
        }
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(AndroidBridge(), "SeguryNative")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    private fun isTrustedLocalUrl(uri: Uri): Boolean {
        return uri.scheme == "file" &&
            uri.host.isNullOrEmpty() &&
            uri.path?.startsWith("/android_asset/") == true
    }

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != createReportRequest) return
        val report = pendingReport
        pendingReport = null
        if (resultCode != RESULT_OK || data?.data == null || report == null) return
        try {
            contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(report)
            } ?: throw IllegalStateException("No se pudo abrir el destino.")
            Toast.makeText(this, "Informe JSON guardado.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error al guardar el informe: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun status(): String {
            val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val total = mi.totalMem
            val avail = mi.availMem.coerceAtMost(total)
            val used = (total - avail).coerceAtLeast(0L)
            val systemUptime = SystemClock.elapsedRealtime() / 1000
            val out = JSONObject()
            out.put("ok", true)
            out.put("app", "Panel By Segury-973")
            out.put("core", "SEGURY-SYSTEMS_CORE")
            out.put("android", Build.VERSION.RELEASE ?: "unknown")
            out.put("sdk", Build.VERSION.SDK_INT)
            out.put("device", Build.DEVICE ?: "Android")
            out.put("manufacturer", Build.MANUFACTURER ?: "Android")
            out.put("model", Build.MODEL ?: "Dispositivo Android")
            out.put("architecture", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown")
            out.put("cpuCores", Runtime.getRuntime().availableProcessors())
            out.put("cpuUsagePercent", JSONObject.NULL)
            out.put("totalRam", total)
            out.put("availableRam", avail)
            out.put("usedRam", used)
            out.put("ramPercent", if (total > 0L) (used * 100L / total).toInt() else 0)
            out.put("appUptimeSeconds", ((SystemClock.elapsedRealtime() - appStartElapsed) / 1000).coerceAtLeast(0))
            out.put("systemUptimeSeconds", systemUptime)
            out.put("networkInterfaces", networkInterfaces().length())
            out.put("timestamp", System.currentTimeMillis())
            return out.toString()
        }

        @JavascriptInterface
        fun network(): String {
            val out = JSONObject()
            out.put("ok", true)
            out.put("interfaces", networkInterfaces())
            out.put("source", "java.net.NetworkInterface")
            return out.toString()
        }

        private fun networkInterfaces(): JSONArray {
            val arr = JSONArray()
            try {
                val all = NetworkInterface.getNetworkInterfaces() ?: return arr
                while (all.hasMoreElements()) {
                    val ni = all.nextElement()
                    val addresses = ni.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val addr = addresses.nextElement()
                        val item = JSONObject()
                        item.put("name", ni.name ?: "unknown")
                        item.put("displayName", ni.displayName ?: ni.name ?: "unknown")
                        item.put("address", addr.hostAddress ?: "unknown")
                        item.put("family", if (addr is java.net.Inet4Address) "IPv4" else "IPv6")
                        item.put("loopback", addr.isLoopbackAddress)
                        item.put("up", try { ni.isUp } catch (_: Exception) { false })
                        arr.put(item)
                    }
                }
            } catch (_: Exception) {
                // Una consulta fallida devuelve una lista vacía; no bloquea el panel.
            }
            return arr
        }

        @JavascriptInterface
        fun processes(): String {
            return JSONObject()
                .put("ok", true)
                .put("available", false)
                .put("reason", "Android restringe la visibilidad de procesos de otras aplicaciones.")
                .put("scope", "No se intenta eludir el aislamiento del sistema. Esta versión no expone una lista global de procesos.")
                .put("items", JSONArray())
                .toString()
        }

        @JavascriptInterface
        fun hash(text: String): String {
            if (text.length > 8000) return errorJson("Máximo 8000 caracteres.")
            return try {
                val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
                JSONObject().put("ok", true).put("algorithm", "SHA-256")
                    .put("hash", bytes.joinToString("") { "%02x".format(it) }).toString()
            } catch (_: Exception) {
                errorJson("No se pudo calcular el hash.")
            }
        }

        @JavascriptInterface
        fun encode(text: String): String {
            if (text.length > 8000) return errorJson("Máximo 8000 caracteres.")
            return JSONObject().put("ok", true)
                .put("base64", Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                .toString()
        }

        @JavascriptInterface
        fun decode(text: String): String {
            if (text.length > 12000) return errorJson("Entrada demasiado extensa.")
            return try {
                JSONObject().put("ok", true)
                    .put("text", String(Base64.decode(text, Base64.DEFAULT), Charsets.UTF_8)).toString()
            } catch (_: Exception) {
                errorJson("Cadena Base64 inválida.")
            }
        }

        @JavascriptInterface
        fun saveReport(json: String): Boolean {
            if (json.length > 1_000_000) return false
            runOnUiThread {
                try {
                    pendingReport = json
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/json"
                        putExtra(Intent.EXTRA_TITLE, "informe_segury_973.json")
                    }
                    startActivityForResult(intent, createReportRequest)
                } catch (_: Exception) {
                    pendingReport = null
                    Toast.makeText(this@MainActivity, "No se pudo abrir el selector de archivos.", Toast.LENGTH_LONG).show()
                }
            }
            return true
        }

        private fun errorJson(message: String): String =
            JSONObject().put("ok", false).put("error", message).toString()
    }
}
