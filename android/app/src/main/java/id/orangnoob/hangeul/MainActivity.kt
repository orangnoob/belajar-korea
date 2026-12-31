package id.orangnoob.hangeul

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private lateinit var webView: WebView
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitialized = false
    private val pendingSpeech = mutableListOf<Triple<String, String, Float>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(246, 242, 234)
        window.navigationBarColor = Color.rgb(246, 242, 234)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        textToSpeech = TextToSpeech(this, this)
        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(246, 242, 234))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.textZoom = 100
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            addJavascriptInterface(AndroidBridge(), "AndroidBridge")
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    view: WebView?,
                    callback: ValueCallback<Array<Uri>>?,
                    params: FileChooserParams?
                ): Boolean {
                    fileChooserCallback?.onReceiveValue(null)
                    fileChooserCallback = callback
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    return try {
                        startActivityForResult(intent, FILE_CHOOSER_REQUEST)
                        true
                    } catch (_: Exception) {
                        fileChooserCallback?.onReceiveValue(null)
                        fileChooserCallback = null
                        false
                    }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    return when (uri.scheme) {
                        "mailto", "tel" -> {
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            true
                        }
                        else -> false
                    }
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    installAndroidDownloadHandler()
                }
            }
        }

        setContentView(webView)
        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/Korea.html")
        } else {
            webView.restoreState(savedInstanceState)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    override fun onInit(status: Int) {
        ttsInitialized = true
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            val result = textToSpeech?.setLanguage(Locale.KOREAN)
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
        if (ttsReady) {
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    utteranceId?.let { dispatchSpeechEvent("start", it) }
                }
                override fun onDone(utteranceId: String?) {
                    utteranceId?.let { dispatchSpeechEvent("end", it) }
                }
                @Deprecated("Deprecated by Android")
                override fun onError(utteranceId: String?) {
                    utteranceId?.let { dispatchSpeechEvent("error", it) }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    utteranceId?.let { dispatchSpeechEvent("error", it) }
                }
            })
            pendingSpeech.toList().forEach { (id, text, rate) -> speakNow(id, text, rate) }
        } else {
            pendingSpeech.toList().forEach { (id, _, _) -> dispatchSpeechEvent("error", id) }
        }
        pendingSpeech.clear()
    }

    private fun dispatchSpeechEvent(event: String, id: String) {
        runOnUiThread {
            if (::webView.isInitialized) {
                webView.evaluateJavascript(
                    "window.__hangeulNativeSpeech && window.__hangeulNativeSpeech('$event', ${org.json.JSONObject.quote(id)});",
                    null
                )
            }
        }
    }

    private fun speakNow(id: String, text: String, rate: Float) {
        textToSpeech?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
    }

    private fun installAndroidDownloadHandler() {
        val script = """
            (function () {
              if (window.__hangeulDownloadBridgeInstalled || !window.AndroidBridge) return;
              window.__hangeulDownloadBridgeInstalled = true;
              document.addEventListener('click', function (event) {
                var anchor = event.target && event.target.closest ? event.target.closest('a[download]') : null;
                if (!anchor || !anchor.href || !anchor.href.startsWith('blob:')) return;
                event.preventDefault();
                event.stopImmediatePropagation();
                fetch(anchor.href).then(function (response) { return response.blob(); }).then(function (blob) {
                  var reader = new FileReader();
                  reader.onloadend = function () {
                    var data = String(reader.result || '').split(',')[1] || '';
                    window.AndroidBridge.saveFile(anchor.download || 'hangeul-data.json', blob.type || 'application/octet-stream', data);
                  };
                  reader.readAsDataURL(blob);
                }).catch(function () {
                  window.AndroidBridge.showMessage('Ekspor file gagal.');
                });
              }, true);
            })();
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun speak(id: String, text: String, rate: Float) {
            runOnUiThread {
                when {
                    !ttsInitialized -> pendingSpeech.add(Triple(id, text, rate))
                    ttsReady -> speakNow(id, text, rate)
                    else -> dispatchSpeechEvent("error", id)
                }
            }
        }
        @JavascriptInterface
        fun cancelSpeech() {
            runOnUiThread { textToSpeech?.stop() }
        }
        @JavascriptInterface
        fun copyText(text: String) {
            runOnUiThread {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("hangeul", text))
            }
        }
        @JavascriptInterface
        fun saveFile(name: String, mimeType: String, base64Data: String) {
            runOnUiThread {
                runCatching {
                    val safeName = name.substringAfterLast('/').substringAfterLast('\\')
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .ifBlank { "hangeul-export.json" }
                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                            put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: error("Tidak dapat membuat file unduhan")
                        contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: error("Tidak dapat menulis file unduhan")
                    } else {
                        val folder = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                            ?: error("Folder unduhan tidak tersedia")
                        File(folder, safeName).writeBytes(bytes)
                    }
                    Toast.makeText(this@MainActivity, "File disimpan: $safeName", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(this@MainActivity, "Gagal menyimpan file: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
        @JavascriptInterface
        fun showMessage(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show() }
        }
    }

    @Deprecated("Deprecated by Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_REQUEST) {
            val result = if (resultCode == Activity.RESULT_OK) data?.data?.let { arrayOf(it) } else null
            fileChooserCallback?.onReceiveValue(result)
            fileChooserCallback = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.removeJavascriptInterface("AndroidBridge")
            webView.destroy()
        }
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val FILE_CHOOSER_REQUEST = 4102
    }
}
