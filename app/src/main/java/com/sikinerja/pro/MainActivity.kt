package com.sikinerja.pro

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    companion object {
        // GANTI DENGAN URL GITHUB PAGES SIKINERJA PRO ANDA:
        private const val URL_SIKINERJA_PRO = "https://liraordora-tech.github.io/sikinerja-pro/"
        private const val URL_EKINERJA_BKN = "https://kinerja.bkn.go.id"
        private const val URL_ASNDIGITAL_BKN = "https://asndigital.bkn.go.id"
    }

    private lateinit var rootLayout: LinearLayout
    private lateinit var topWebView: WebView
    private lateinit var dividerHandle: TextView
    private lateinit var bottomWebView: WebView

    private var isSplitVisible = true
    private var currentBknUrl = URL_EKINERJA_BKN
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var cameraPhotoUri: Uri? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val results: Array<Uri>? = when {
            result.resultCode != Activity.RESULT_OK -> {
                cameraPhotoUri?.let { contentResolver.delete(it, null, null) }
                null
            }
            result.data?.data != null -> arrayOf(result.data!!.data!!)
            result.data?.clipData != null -> {
                val clip = result.data!!.clipData!!
                Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
            }
            cameraPhotoUri != null -> arrayOf(cameraPhotoUri!!)
            else -> null
        }
        filePathCallback?.onReceiveValue(results)
        filePathCallback = null
        cameraPhotoUri = null
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestCameraPermissionIfNeeded()

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#060A12"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Toolbar Kontrol Atas
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleText = TextView(this).apply {
            text = "SiKinerja Pro • Dual View"
            setTextColor(Color.parseColor("#F3E5AB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnToggleSplit = createToolbarButton("◫ Layar Belah", "#D4AF37", "#060A12") {
            toggleSplitScreen()
        }

        val btnSwitchBkn = createToolbarButton("🌐 SSO / BKN", "#1E293B", "#F8FAFC") {
            currentBknUrl = if (currentBknUrl == URL_EKINERJA_BKN) URL_ASNDIGITAL_BKN else URL_EKINERJA_BKN
            bottomWebView.loadUrl(currentBknUrl)
        }

        val btnReloadBkn = createToolbarButton("↻", "#1E293B", "#F8FAFC") {
            bottomWebView.reload()
        }

        toolbar.addView(titleText)
        toolbar.addView(btnToggleSplit)
        toolbar.addView(btnSwitchBkn)
        toolbar.addView(btnReloadBkn)

        // 2. WebView Atas (SiKinerja Pro)
        topWebView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                0.48f
            )
        }
        configureWebView(topWebView, enableFileUpload = true)

        // 3. Pembatas Geser (Draggable Divider)
        dividerHandle = TextView(this).apply {
            text = "⇕  GESER BATAS LAYAR  ⇕"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F3E5AB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(26)
            )
        }

        // 4. WebView Bawah (MyASN / E-Kinerja BKN Top-Level)
        bottomWebView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                0.52f
            )
        }
        configureWebView(bottomWebView, enableFileUpload = false)

        // Logika Geser Tinggi Layar
        dividerHandle.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_MOVE && isSplitVisible) {
                val totalHeight = rootLayout.height - toolbar.height - dividerHandle.height
                if (totalHeight > 0) {
                    val rawTop = event.rawY - toolbar.height
                    val ratio = (rawTop / totalHeight).coerceIn(0.20f, 0.80f)
                    (topWebView.layoutParams as LinearLayout.LayoutParams).weight = ratio
                    (bottomWebView.layoutParams as LinearLayout.LayoutParams).weight = 1f - ratio
                    rootLayout.requestLayout()
                }
            }
            true
        }

        rootLayout.addView(toolbar)
        rootLayout.addView(topWebView)
        rootLayout.addView(dividerHandle)
        rootLayout.addView(bottomWebView)
        setContentView(rootLayout)

        topWebView.loadUrl(URL_SIKINERJA_PRO)
        bottomWebView.loadUrl(currentBknUrl)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    isSplitVisible && bottomWebView.canGoBack() -> bottomWebView.goBack()
                    topWebView.canGoBack() -> topWebView.goBack()
                    else -> finish()
                }
            }
        })
    }

    private fun toggleSplitScreen() {
        isSplitVisible = !isSplitVisible
        if (isSplitVisible) {
            dividerHandle.visibility = View.VISIBLE
            bottomWebView.visibility = View.VISIBLE
            (topWebView.layoutParams as LinearLayout.LayoutParams).weight = 0.48f
            (bottomWebView.layoutParams as LinearLayout.LayoutParams).weight = 0.52f
        } else {
            dividerHandle.visibility = View.GONE
            bottomWebView.visibility = View.GONE
            (topWebView.layoutParams as LinearLayout.LayoutParams).weight = 1f
        }
        rootLayout.requestLayout()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(webView: WebView, enableFileUpload: Boolean) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Gunakan User-Agent Chrome Android standar agar portal BKN tidak menolak sesi
            userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false
                }
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    true
                } catch (e: Exception) {
                    true
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.grant(request.resources)
            }

            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                if (!enableFileUpload) return false
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback

                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.TITLE, "SiKinerja_${System.currentTimeMillis()}.jpg")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                }
                cameraPhotoUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)

                val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    cameraPhotoUri?.let { putExtra(MediaStore.EXTRA_OUTPUT, it) }
                }

                val contentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }

                val chooser = Intent(Intent.ACTION_CHOOSER).apply {
                    putExtra(Intent.EXTRA_INTENT, contentIntent)
                    putExtra(Intent.EXTRA_TITLE, "Ambil Foto Kamera / Galeri")
                    putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(captureIntent))
                }

                return try {
                    fileChooserLauncher.launch(chooser)
                    true
                } catch (e: Exception) {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = null
                    false
                }
            }
        }
    }

    private fun createToolbarButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setBackgroundColor(Color.parseColor(bgHex))
            setPadding(dp(8), dp(2), dp(8), dp(2))
            minHeight = dp(28)
            minimumHeight = dp(28)
            minWidth = 0
            minimumWidth = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(5)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun requestCameraPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 101)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
