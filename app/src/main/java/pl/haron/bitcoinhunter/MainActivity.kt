package pl.haron.bitcoinhunter

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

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
        @JavascriptInterface fun syncCatalog(): String = try {
            val connection = (URL("https://lotterypuzzle.org/data/puzzles.json").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "BitcoinHunterAI/0.7")
            }
            val bytes = try { connection.inputStream.use { it.readBytes() } } finally { connection.disconnect() }
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            require(digest == "a58281a32d71d6412d87b915877d85cc782027dd77139b27f3c2fff5205a9529") { "Nie zgadza się SHA-256 katalogu" }
            val rows = JSONArray(String(bytes, Charsets.UTF_8))
            require(rows.length() == 160) { "Katalog nie zawiera 160 rekordów" }
            val seen = HashSet<Int>()
            for (i in 0 until rows.length()) {
                val item = rows.getJSONObject(i)
                val id = item.getInt("id")
                require(id in 1..160 && seen.add(id)) { "Niepoprawny lub powtórzony rekord #$id" }
                require(item.getInt("bits") == id) { "Niespójna długość zagadki #$id" }
                require(item.getString("address").matches(Regex("[13][a-km-zA-HJ-NP-Z1-9]{25,34}"))) { "Niepoprawny adres #$id" }
                require(item.getString("range_start_hex").equals(PuzzleRules.rangeStartHex(id), ignoreCase = true)) { "Błędny początek zakresu #$id" }
                require(item.getString("range_end_hex").equals(PuzzleRules.rangeEndHex(id), ignoreCase = true)) { "Błędny koniec zakresu #$id" }
                require(item.getString("range_size_decimal") == PuzzleRules.candidateCount(id).toString()) { "Błędny rozmiar zakresu #$id" }
                require(item.optString("search_class") == PuzzleRules.searchClass(item.optString("status"), item.optString("public_key").takeIf { it.isNotBlank() && it != "null" })) { "Błędna klasa algorytmiczna #$id" }
            }
            require(seen.size == 160) { "Niekompletny katalog" }
            require(saveCatalog(rows.toString(), "2026-12-13") == "OK") { "Nie udało się zapisać katalogu w SQLite" }
            JSONObject().put("ok", true).put("count", rows.length()).put("snapshot", "2026-12-13").toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "Błąd pobierania").toString()
        }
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