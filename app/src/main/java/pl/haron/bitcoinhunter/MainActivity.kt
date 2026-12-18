package pl.haron.bitcoinhunter

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var db: HunterDb

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = HunterDb(this)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = true
        web.settings.setSupportZoom(false)
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                if (uri.scheme == "file" && uri.path?.endsWith("/index.html") == true) return false
                if (uri.scheme == "https") {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                }
                return true
            }
        }
        web.addJavascriptInterface(NativeBridge(), "AndroidHost")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class NativeBridge {
        @JavascriptInterface fun loadCatalog(): String = db.loadCatalog().toString()
        @JavascriptInterface fun saveCatalog(json: String, snapshot: String): String = try {
            val rows = JSONArray(json)
            if (rows.length() != 160) "ERROR: katalog musi zawierać 160 rekordów"
            else {
                db.saveCatalog(rows, snapshot)
                "OK"
            }
        } catch (e: Exception) { "ERROR: ${e.message}" }
        @JavascriptInterface fun getSnapshot(): String = db.getSnapshot()
        @JavascriptInterface fun notify(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message.take(160), Toast.LENGTH_SHORT).show() }
        }
    }

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}

private class HunterDb(context: android.content.Context) :
    SQLiteOpenHelper(context, "hunter_mobile.sqlite", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE catalog(id INTEGER PRIMARY KEY, address TEXT NOT NULL, public_key TEXT, status TEXT, search_class TEXT, source_json TEXT NOT NULL)")
        db.execSQL("CREATE TABLE metadata(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS catalog(id INTEGER PRIMARY KEY, address TEXT NOT NULL, public_key TEXT, status TEXT, search_class TEXT, source_json TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS metadata(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
        }
    }
    fun loadCatalog(): JSONArray {
        val out = JSONArray()
        readableDatabase.rawQuery("SELECT source_json FROM catalog ORDER BY id", null).use { c ->
            while (c.moveToNext()) out.put(JSONObject(c.getString(0)))
        }
        return out
    }
    fun getSnapshot(): String {
        readableDatabase.rawQuery("SELECT v FROM metadata WHERE k='snapshot'", null).use { c ->
            return if (c.moveToFirst()) c.getString(0) else ""
        }
    }
    fun saveCatalog(rows: JSONArray, snapshot: String) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            d.delete("catalog", null, null)
            for (i in 0 until rows.length()) {
                val o = rows.getJSONObject(i)
                val id = o.getInt("id")
                val address = o.getString("address")
                require(id in 1..160 && address.matches(Regex("[13][a-km-zA-HJ-NP-Z1-9]{25,34}"))) { "Niepoprawny rekord #$id" }
                val values = ContentValues().apply {
                    put("id", id)
                    put("address", address)
                    put("public_key", o.optString("public_key").takeIf { it.isNotBlank() && it != "null" })
                    put("status", o.optString("status"))
                    put("search_class", o.optString("search_class"))
                    put("source_json", o.toString())
                }
                d.insertOrThrow("catalog", null, values)
            }
            val meta = ContentValues().apply { put("k", "snapshot"); put("v", snapshot) }
            d.insertWithOnConflict("metadata", null, meta, SQLiteDatabase.CONFLICT_REPLACE)
            d.setTransactionSuccessful()
        } finally { d.endTransaction() }
    }
}