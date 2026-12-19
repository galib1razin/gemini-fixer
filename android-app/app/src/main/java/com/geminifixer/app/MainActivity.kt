package com.geminifixer.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    companion object {
        private const val GEMINI_URL = "https://gemini.google.com/app"
        private const val GEMINI_HOST = "gemini.google.com"
    }

    private lateinit var webView: WebView
    private lateinit var navBar: LinearLayout
    private lateinit var navHost: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var fabSettings: TextView
    private lateinit var recentBlurOverlay: View
    private lateinit var lockOverlay: LinearLayout
    private lateinit var txtLockTitle: TextView
    private lateinit var txtLockSubtitle: TextView

    private var currentSettings: FixerSettings = FixerSettings()
    private var activeSheet: SettingsSheetDialog? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingAudioPermissionRequest: PermissionRequest? = null
    private var pendingFontImportTarget: String? = null // "en" or "bn"
    private var isLocked: Boolean = false
    private var isBiometricPromptActive: Boolean = false
    private var ignoreNextLock: Boolean = false
    private var hasUnlockedThisSession: Boolean = false

    private val baseThemesCssBase64: String by lazy {
        try {
            val bytes = assets.open("themes.css").use { it.readBytes() }
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback.onReceiveValue(uris)
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val req = pendingAudioPermissionRequest ?: return@registerForActivityResult
        pendingAudioPermissionRequest = null
        if (granted) {
            req.grant(req.resources)
        } else {
            req.deny()
        }
    }

    private val fontImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingFontImportTarget
        pendingFontImportTarget = null
        if (uri == null || target == null) return@registerForActivityResult

        val importedName = FixerSettings.importFont(this, uri)
        if (importedName == null) {
            Toast.makeText(this, "Could not import font file", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }

        val customSpec = "${FixerSettings.CUSTOM_PREFIX}$importedName"
        val updated = if (target == "en") {
            currentSettings.copy(englishFont = customSpec)
        } else {
            currentSettings.copy(banglaFont = customSpec)
        }
        onSettingsChanged(updated)
        activeSheet?.syncFromSettings(updated)
        Toast.makeText(
            this,
            "Imported font: ${FixerSettings.displayNameForFont(customSpec)}",
            Toast.LENGTH_SHORT
        ).show()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentSettings = FixerSettings.load(this)

        webView = findViewById(R.id.webview)
        navBar = findViewById(R.id.nav_bar)
        navHost = findViewById(R.id.nav_host)
        progressBar = findViewById(R.id.progress_bar)
        fabSettings = findViewById(R.id.fab_settings)
        recentBlurOverlay = findViewById(R.id.recent_blur_overlay)
        lockOverlay = findViewById(R.id.lock_overlay)
        txtLockTitle = findViewById(R.id.txt_lock_title)
        txtLockSubtitle = findViewById(R.id.txt_lock_subtitle)

        findViewById<TextView>(R.id.btn_unlock).setOnClickListener {
            triggerBiometricPrompt()
        }

        findViewById<TextView>(R.id.btn_back_gemini).setOnClickListener {
            webView.loadUrl(GEMINI_URL)
        }
        findViewById<TextView>(R.id.btn_reload).setOnClickListener {
            webView.reload()
        }

        applySystemBarsTheme(currentSettings)
        configureWebView()
        setupBackNavigation()
        UpdateChecker.checkInBackground(this)

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(GEMINI_URL)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            mediaPlaybackRequiresUserGesture = false

            // Strip "; wv" and "Version/x.x" so Google Sign-In (accounts.google.com)
            // treats this as a standard Chrome mobile session instead of blocking OAuth.
            userAgentString = buildGoogleCompatibleUserAgent(userAgentString)
        }

        webView.addJavascriptInterface(JsBridge(), "GeminiFixerApp")
        setupWebViewSwipeAutoHide()

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    val cookies = CookieManager.getInstance().getCookie(url)
                    if (!cookies.isNullOrEmpty()) addRequestHeader("Cookie", cookies)
                    addRequestHeader("User-Agent", userAgent)
                    val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    setTitle(filename)
                    setDescription("Downloading from Gemini")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                }
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                Toast.makeText(this, "Downloading file…", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                openExternally(url)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val uri = request.url
                val host = uri.host?.lowercase() ?: ""
                val path = uri.path ?: ""
                if (host == FixerSettings.FONT_INTERCEPT_HOST && path.startsWith(FixerSettings.VIRTUAL_BUILTIN_FONT_PATH)) {
                    val encodedName = path.removePrefix(FixerSettings.VIRTUAL_BUILTIN_FONT_PATH)
                    val filename = Uri.decode(encodedName)
                    if (filename.contains("..") || filename.contains("/")) return null
                    val mime = when {
                        filename.endsWith(".otf", true) -> "font/otf"
                        filename.endsWith(".woff2", true) -> "font/woff2"
                        else -> "font/ttf"
                    }
                    val headers = mapOf(
                        "Access-Control-Allow-Origin" to "*",
                        "Cache-Control" to "public, max-age=31536000"
                    )
                    return try {
                        WebResourceResponse(
                            mime,
                            null,
                            200,
                            "OK",
                            headers,
                            assets.open("fonts/$filename")
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (host == FixerSettings.FONT_INTERCEPT_HOST && path.startsWith(FixerSettings.VIRTUAL_FONT_PATH)) {
                    val encodedName = path.removePrefix(FixerSettings.VIRTUAL_FONT_PATH)
                    val filename = Uri.decode(encodedName)
                    if (filename.contains("..") || filename.contains("/")) return null
                    val fontFile = File(FixerSettings.fontsDir(this@MainActivity), filename)
                    if (fontFile.exists() && fontFile.isFile) {
                        val mime = when {
                            filename.endsWith(".otf", true) -> "font/otf"
                            filename.endsWith(".woff2", true) -> "font/woff2"
                            else -> "font/ttf"
                        }
                        val headers = mapOf(
                            "Access-Control-Allow-Origin" to "*",
                            "Cache-Control" to "public, max-age=31536000"
                        )
                        return try {
                            WebResourceResponse(
                                mime,
                                null,
                                200,
                                "OK",
                                headers,
                                FileInputStream(fontFile)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme != "http" && scheme != "https") {
                    openExternally(uri.toString())
                    return true
                }
                val host = uri.host?.lowercase() ?: ""
                if (isInAppGoogleHost(host)) {
                    return false
                }
                openExternally(uri.toString())
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    updateNavBar(url)
                    if (isGeminiUrl(url)) {
                        injectFixer(view)
                    }
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                CookieManager.getInstance().flush()
                if (!url.isNullOrBlank()) {
                    updateNavBar(url)
                    if (isGeminiUrl(url)) {
                        injectFixer(view)
                    }
                }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                if (!url.isNullOrBlank()) {
                    updateNavBar(url)
                    if (isGeminiUrl(url)) {
                        injectFixer(view)
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress in 1..99) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = newProgress
                } else {
                    progressBar.visibility = View.GONE
                }
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(this@MainActivity)
                tempWebView.webViewClient = object : WebViewClient() {
                    private var handled = false

                    private fun route(url: String?): Boolean {
                        if (handled || url.isNullOrBlank()) return true
                        handled = true
                        val uri = Uri.parse(url)
                        val host = uri.host?.lowercase() ?: ""
                        if ((uri.scheme == "http" || uri.scheme == "https") && isInAppGoogleHost(host)) {
                            webView.loadUrl(url)
                        } else {
                            openExternally(url)
                        }
                        tempWebView.destroy()
                        return true
                    }

                    override fun shouldOverrideUrlLoading(
                        v: WebView,
                        request: WebResourceRequest
                    ): Boolean = route(request.url.toString())

                    override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                        route(url)
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent() ?: return false
                    ignoreNextLock = true
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    ignoreNextLock = false
                    this@MainActivity.filePathCallback = null
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val wantsAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                if (!wantsAudio) {
                    request.deny()
                    return
                }
                runOnUiThread {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) {
                        request.grant(request.resources)
                    } else {
                        pendingAudioPermissionRequest = request
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }
    }

    private fun buildGoogleCompatibleUserAgent(defaultUa: String): String {
        val cleaned = defaultUa
            .replace("; wv", "")
            .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        return if (cleaned.contains("Chrome/")) {
            cleaned
        } else {
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
    }

    private fun isGeminiUrl(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase() ?: return false
        return host == GEMINI_HOST || host.endsWith(".$GEMINI_HOST")
    }

    private fun isInAppGoogleHost(host: String): Boolean {
        if (host.isBlank()) return false
        return host == "google.com" ||
            host.endsWith(".google.com") ||
            host == "gstatic.com" ||
            host.endsWith(".gstatic.com") ||
            host == "googleapis.com" ||
            host.endsWith(".googleapis.com") ||
            host == "googleusercontent.com" ||
            host.endsWith(".googleusercontent.com") ||
            host == "accounts.youtube.com" ||
            host == "g.co"
    }

    private fun updateNavBar(url: String) {
        val isGemini = isGeminiUrl(url)
        val host = Uri.parse(url).host?.lowercase() ?: ""
        runOnUiThread {
            if (isGemini) {
                navBar.visibility = View.GONE
            } else {
                navBar.visibility = View.VISIBLE
                navHost.text = host
            }
        }
    }

    private fun injectFixer(view: WebView) {
        val script = GeminiInjector.buildApplyScript(currentSettings, baseThemesCssBase64)
        view.evaluateJavascript(script, null)
    }

    private fun onSettingsChanged(newSettings: FixerSettings) {
        currentSettings = newSettings
        FixerSettings.save(this, newSettings)
        applySystemBarsTheme(newSettings)
        if (isGeminiUrl(webView.url ?: "")) {
            injectFixer(webView)
        }
    }

    private fun applySystemBarsTheme(settings: FixerSettings) {
        val effectiveTheme = if (settings.enabled) settings.theme else "default"
        val (barColor, lightIcons) = when (effectiveTheme) {
            "sepia" -> Color.parseColor("#F4ECD8") to true
            "midnight" -> Color.parseColor("#0A0E17") to false
            else -> Color.parseColor("#131314") to false
        }
        window.statusBarColor = barColor
        window.navigationBarColor = barColor
        findViewById<View>(R.id.root_container).setBackgroundColor(barColor)
        recentBlurOverlay.setBackgroundColor(
            when (effectiveTheme) {
                "sepia" -> Color.parseColor("#CCF4ECD8")
                "midnight" -> Color.parseColor("#C80A0E17")
                else -> Color.parseColor("#C8131314")
            }
        )
        lockOverlay.setBackgroundColor(barColor)
        txtLockTitle.setTextColor(if (lightIcons) Color.parseColor("#382C1E") else Color.parseColor("#E5ECF6"))
        txtLockSubtitle.setTextColor(if (lightIcons) Color.parseColor("#6C5A44") else Color.parseColor("#93A4BC"))
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightIcons
            isAppearanceLightNavigationBars = lightIcons
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupWebViewSwipeAutoHide() {
        val density = resources.displayMetrics.density
        val hideThresholdPx = 28f * density
        val showThresholdPx = 22f * density
        var startY = 0f
        var tracking = false

        webView.setOnTouchListener { v, event ->
            if (!currentSettings.enabled || !isGeminiUrl(webView.url ?: "")) {
                return@setOnTouchListener false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val h = v.height.toFloat().coerceAtLeast(1f)
                    // Only track swipes starting in the main reading area (not top bar / bottom input)
                    val inMiddle = event.y > h * 0.12f && event.y < h * 0.84f
                    tracking = inMiddle
                    startY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (tracking && event.pointerCount == 1) {
                        val dy = startY - event.y // positive = finger moving up (scrolling down)
                        if (dy > hideThresholdPx) {
                            startY = event.y
                            webView.evaluateJavascript(
                                "if(window.__gfSetBarsHidden)window.__gfSetBarsHidden(true);",
                                null
                            )
                        } else if (dy < -showThresholdPx) {
                            startY = event.y
                            webView.evaluateJavascript(
                                "if(window.__gfSetBarsHidden)window.__gfSetBarsHidden(false);",
                                null
                            )
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tracking = false
                }
            }
            false // never consume touch events so normal WebView scrolling & clicks work untouched
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDraggableFab() {
        var downRawX = 0f
        var downRawY = 0f
        var dX = 0f
        var dY = 0f
        var isDragging = false

        fabSettings.setOnTouchListener { v, event ->
            val parent = v.parent as View
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(event.rawX - downRawX) > 12f || abs(event.rawY - downRawY) > 12f) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val maxX = (parent.width - v.width).toFloat().coerceAtLeast(0f)
                        val maxY = (parent.height - v.height).toFloat().coerceAtLeast(0f)
                        v.x = (event.rawX + dX).coerceIn(0f, maxX)
                        v.y = (event.rawY + dY).coerceIn(0f, maxY)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        openSettingsSheet()
                    } else {
                        val marginPx = (12 * resources.displayMetrics.density)
                        val snapX = if (v.x + v.width / 2f < parent.width / 2f) {
                            marginPx
                        } else {
                            (parent.width - v.width - marginPx).coerceAtLeast(0f)
                        }
                        v.animate().x(snapX).setDuration(180).start()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun openSettingsSheet() {
        activeSheet?.dismiss()
        val sheet = SettingsSheetDialog(
            context = this,
            initialSettings = currentSettings,
            hasDeviceBiometrics = hasDeviceBiometrics(),
            appVersionName = UpdateChecker.getInstalledVersionName(this),
            onSettingsUpdated = { updated -> onSettingsChanged(updated) },
            onRequestFontImport = { target ->
                pendingFontImportTarget = target
                ignoreNextLock = true
                fontImportLauncher.launch(arrayOf("*/*"))
            },
            onReloadGemini = { webView.reload() },
            onNewChat = { webView.loadUrl(GEMINI_URL) },
            onCheckForUpdates = { UpdateChecker.checkInBackground(this, showUpToDateToast = true) }
        )
        activeSheet = sheet
        sheet.show()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isLocked) {
                    moveTaskToBack(true)
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                } else if (!isGeminiUrl(webView.url ?: "")) {
                    webView.loadUrl(GEMINI_URL)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun openExternally(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Cannot open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasDeviceBiometrics(): Boolean {
        val bm = BiometricManager.from(this)
        val res = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return res == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun shouldLockNow(): Boolean {
        if (!currentSettings.isLockEnabled || !hasDeviceBiometrics()) return false
        if (isLocked) return true

        val timeoutMs = currentSettings.lockTimeoutMs
        if (timeoutMs == 0L) return true // Instantly

        val lastBg = FixerSettings.getLastBackgroundTs(this)
        if (!hasUnlockedThisSession) {
            // Cold launch: lock if no recent background timestamp or elapsed >= timeout
            if (lastBg == 0L) return true
            return (System.currentTimeMillis() - lastBg) >= timeoutMs
        }
        if (lastBg == 0L) return false
        return (System.currentTimeMillis() - lastBg) >= timeoutMs
    }

    private fun showLockScreenAndAuthenticate() {
        isLocked = true
        activeSheet?.dismiss()
        lockOverlay.visibility = View.VISIBLE
        triggerBiometricPrompt()
    }

    private fun triggerBiometricPrompt() {
        if (isBiometricPromptActive || !isLocked) return
        if (!hasDeviceBiometrics()) {
            isLocked = false
            lockOverlay.visibility = View.GONE
            return
        }
        isBiometricPromptActive = true
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isBiometricPromptActive = false
                    isLocked = false
                    hasUnlockedThisSession = true
                    FixerSettings.setLastBackgroundTs(this@MainActivity, 0L)
                    lockOverlay.visibility = View.GONE
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    isBiometricPromptActive = false
                    // Keep lock overlay visible so user can tap Unlock again
                }

                override fun onAuthenticationFailed() {
                    // System prompt stays open for retry
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Gemini Fixer")
            .setSubtitle("Verify your identity to unlock")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    private fun setRecentAppsBlur(blurred: Boolean) {
        if (blurred) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                webView.setRenderEffect(
                    RenderEffect.createBlurEffect(42f, 42f, Shader.TileMode.CLAMP)
                )
            }
            if (!isLocked) {
                recentBlurOverlay.visibility = View.VISIBLE
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                webView.setRenderEffect(null)
            }
            recentBlurOverlay.visibility = View.GONE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setRecentAppsBlur(false)
        } else if (activeSheet?.isShowing != true && !isBiometricPromptActive && !ignoreNextLock) {
            setRecentAppsBlur(true)
        }
    }

    override fun onResume() {
        super.onResume()
        setRecentAppsBlur(false)
        if (ignoreNextLock) {
            ignoreNextLock = false
            return
        }
        if (shouldLockNow()) {
            showLockScreenAndAuthenticate()
        } else if (!currentSettings.isLockEnabled && isLocked) {
            isLocked = false
            lockOverlay.visibility = View.GONE
        }
    }

    override fun onStop() {
        super.onStop()
        if (!ignoreNextLock && currentSettings.isLockEnabled && !isLocked) {
            FixerSettings.setLastBackgroundTs(this, System.currentTimeMillis())
            if (currentSettings.lockTimeoutMs == 0L && hasDeviceBiometrics()) {
                isLocked = true
                lockOverlay.visibility = View.VISIBLE
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        if (!ignoreNextLock && activeSheet?.isShowing != true && !isBiometricPromptActive) {
            setRecentAppsBlur(true)
        }
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        activeSheet?.dismiss()
        super.onDestroy()
    }

    inner class JsBridge {
        @JavascriptInterface
        fun openSettings() {
            runOnUiThread {
                openSettingsSheet()
            }
        }
    }
}
