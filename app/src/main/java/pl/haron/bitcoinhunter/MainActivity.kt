package pl.haron.bitcoinhunter

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteDatabase
import android.content.ContentValues
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var dbHelper: HunterDb

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dbHelper = HunterDb(this)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = true
        web.settings.setSupportZoom(false)
        web.webViewClient = WebViewClient()
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }
                return try { startActivityForResult(intent, 41); true } catch (_: Exception) { fileCallback = null; false }
            }
        }
        web.addJavascriptInterface(NativeBridge(), "AndroidHost")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class NativeBridge {
        @JavascriptInterface fun loadRecords(): String = dbHelper.loadRecords().toString()
        @JavascriptInterface fun saveRecords(json: String): String = try {
            dbHelper.saveRecords(JSONArray(json)); "OK"
        } catch (e: Exception) { "ERROR: ${e.message}" }
        @JavascriptInterface fun notify(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message.take(160), Toast.LENGTH_SHORT).show() }
        }
        @JavascriptInterface fun saveText(filename: String, content: String) {
            try {
                val dir = getExternalFilesDir(null) ?: filesDir
                val safe = filename.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
                File(dir, safe).writeText(content, Charsets.UTF_8)
                runOnUiThread { Toast.makeText(this@MainActivity, "Zapisano plik: $safe", Toast.LENGTH_LONG).show() }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this@MainActivity, "Błąd zapisu: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41) {
            val result = if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null
            fileCallback?.onReceiveValue(result)
            fileCallback = null
        }
    }
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}

private class HunterDb(context: android.content.Context) : SQLiteOpenHelper(context, "hunter_mobile.sqlite", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records(id INTEGER PRIMARY KEY AUTOINCREMENT, pubkey TEXT, address TEXT, valid INTEGER, source TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun loadRecords(): JSONArray {
        val out = JSONArray()
        readableDatabase.rawQuery("SELECT pubkey,address,valid,source FROM records ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                val o = JSONObject()
                o.put("pubkey", c.getString(0) ?: "")
                o.put("address", c.getString(1) ?: "")
                o.put("valid", c.getInt(2) == 1)
                o.put("source", c.getString(3) ?: "")
                out.put(o)
            }
        }
        return out
    }
    fun saveRecords(rows: JSONArray) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("records", null, null)
            val values = ContentValues()
            for (i in 0 until rows.length()) {
                val o = rows.getJSONObject(i)
                values.clear()
                values.put("pubkey", o.optString("pubkey"))
                values.put("address", o.optString("address"))
                values.put("valid", if (o.optBoolean("valid")) 1 else 0)
                values.put("source", o.optString("source"))
                writableDatabase.insert("records", null, values)
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
}