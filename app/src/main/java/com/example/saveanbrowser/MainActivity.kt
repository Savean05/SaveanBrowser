package com.example.saveanbrowser

import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs

@SuppressLint("SetTextI18n", "HardcodedText", "SetJavaScriptEnabled", "RestrictedApi")
class MainActivity : ComponentActivity() {

    private lateinit var browserView: WebView
    private lateinit var webViewContainer: FrameLayout
    private lateinit var controlsOverlay: RelativeLayout
    private lateinit var loadingProgressBar: ProgressBar
    private var isEdgeScrolling = false
    private var isSimulatingScroll = false

    private lateinit var btnSettings: Button
    private lateinit var btnBack: Button
    private lateinit var btnForward: Button
    private lateinit var btnRefresh: Button
    private lateinit var btnHome: Button
    private lateinit var urlInput: EditText
    private lateinit var btnShowBookmarks: Button
    private lateinit var btnShowPasswords: Button
    private lateinit var tabsContainer: LinearLayout
    private lateinit var topBar: LinearLayout

    private lateinit var mouseCursor: ImageView

    private lateinit var settingsOverlay: RelativeLayout
    private lateinit var inputHomePage: EditText
    private lateinit var btnSaveHome: Button
    private lateinit var btnClearCache: Button
    private lateinit var btnClearHistory: Button
    private lateinit var btnManageBookmarks: Button
    private lateinit var btnManageHistory: Button
    private lateinit var btnManagePasswords: Button
    private lateinit var btnCloseSettings: Button
    private lateinit var spinnerMouseSpeed: Spinner
    private lateinit var spinnerMaxMouseSpeed: Spinner
    private lateinit var spinnerEdgeScrollSpeed: Spinner
    private lateinit var spinnerHoldScrollSpeed: Spinner

    private lateinit var passwordManagerOverlay: RelativeLayout
    private lateinit var passwordsListContainer: LinearLayout
    private lateinit var btnClosePasswords: Button
    private lateinit var inputPasswordUrl: EditText
    private lateinit var inputPasswordUser: EditText
    private lateinit var inputPasswordPass: EditText
    private lateinit var btnSaveNewPassword: Button

    private lateinit var bookmarksOverlay: RelativeLayout
    private lateinit var bookmarksListContainer: LinearLayout
    private lateinit var btnCloseBookmarksOverlay: Button

    private lateinit var manageBookmarksOverlay: RelativeLayout
    private lateinit var manageBookmarksListContainer: LinearLayout
    private lateinit var btnCloseManageBookmarks: Button
    private lateinit var inputBookmarkUrl: EditText
    private lateinit var btnSaveNewBookmark: Button

    private lateinit var historyOverlay: RelativeLayout
    private lateinit var historyListContainer: LinearLayout
    private lateinit var btnCloseHistory: Button
    private lateinit var tvHistoryCount: TextView
    private lateinit var historyLoadingBar: ProgressBar

    private lateinit var videoContainer: FrameLayout
    private lateinit var btnPlayPause: ImageButton
    private lateinit var btnRewind: ImageButton
    private lateinit var btnFastForward: ImageButton
    private lateinit var nextEpisodeButton: ImageButton
    private lateinit var spinnerVideoSpeed: Spinner
    private lateinit var spinnerVideoQuality: Spinner
    private lateinit var spinnerVolumeBoost: Spinner
    private lateinit var spinnerCaptions: Spinner
    private lateinit var btnExitFullscreen: Button
    private lateinit var playerControlsContent: LinearLayout
    private lateinit var skipHUD: LinearLayout
    private lateinit var tvCurrentTime: TextView
    private lateinit var tvTotalTime: TextView
    private lateinit var pbVideoProgress: ProgressBar
    private lateinit var tvVideoTitle: TextView
    private lateinit var tvTopRightTime: TextView
    private lateinit var videoTitleContainer: LinearLayout
    private lateinit var videoLoadingSpinner: ProgressBar

    private lateinit var prefs: SharedPreferences
    private var structuralVideoView: View? = null
    private var nativePlayerCallback: WebChromeClient.CustomViewCallback? = null
    private var configurableSkipSeconds: Int = 10
    private var mouseSpeed: Int = 15
    private var maxMouseSpeed: Int = 32
    private var edgeScrollSpeed: Int = 10
    private var holdScrollSpeed: Int = 30
    private var cursorX: Float = 0f
    private var cursorY: Float = 0f
    private val controlsHideRunnable = Runnable { 
        fadeView(playerControlsContent, false)
        fadeView(skipHUD, false)
        fadeView(videoTitleContainer, false)
        controlsOverlay.postDelayed({
            if (playerControlsContent.alpha < 0.1f && skipHUD.alpha < 0.1f && videoTitleContainer.alpha < 0.1f) {
                controlsOverlay.isVisible = false
            }
        }, 650)
    }
    private var isScrollMode: Boolean = false
    private var isKeyboardVisible: Boolean = false
    private var isVideoPaused: Boolean = false
    private var okDownTime: Long = 0
    private var lastDpadCenterTime: Long = 0
    private var handledLongPress: Boolean = false
    private var isUpdatingSpinners: Boolean = false
    private var lastCaptionCount = -1
    private var channelDownPressTime: Long = 0
    private var channelDownLongPressTriggered: Boolean = false
    private var isTv: Boolean = true
    
    // Official LookMovie Proxy Mirror List
    private val activeDomains = listOf(
        "https://www.lookmovie2.to",
        "https://lookmovie.ag",
        "https://lookmovie.site",
        "https://lookmovie2.la",
        "https://lookmovie.buzz",
        "https://lookmovie.click",
        "https://lookmovie.digital",
        "https://lookmovie.clinic",
        "https://lookmovie.download",
        "https://lookmovie.foundation",
        "https://lookmovie.fun",
        "https://lookmovie.fyi",
        "https://lookmovie.guru",
        "https://lookmovie.media",
        "https://lookmovie.mobi",
        "https://lookmovie.com"
    )

    private val timeUpdateHandler = Handler(Looper.getMainLooper())
    private val timeUpdateRunnable = object : Runnable {
        override fun run() {
            if ((skipHUD.isVisible || videoTitleContainer.isVisible) && structuralVideoView != null) {
                val js = """
                    (function() {
                        var v = document.querySelector('video');
                        var doc = document;
                        if (!v) {
                            var iframes = document.querySelectorAll('iframe');
                            for (var i = 0; i < iframes.length; i++) {
                                try {
                                    var d = iframes[i].contentDocument || iframes[i].contentWindow.document;
                                    if (d) { var iv = d.querySelector('video'); if (iv) { v = iv; doc = d; break; } }
                                } catch(e) {}
                            }
                        }
                        if(!v) return null;
                        
                        return JSON.stringify({
                            current: v.currentTime, 
                            duration: v.duration,
                            paused: v.paused
                        });
                    })();
                """.trimIndent()
                browserView.evaluateJavascript(js) { result ->
                    if (result != null && result != "null") {
                        try {
                            val data = JSONObject(result.removeSurrounding("\"").replace("\\", ""))
                            val current = data.optDouble("current", 0.0)
                            val duration = data.optDouble("duration", 0.0)
                            val paused = data.optBoolean("paused", isVideoPaused)
                            
                            runOnUiThread {
                                val currentStr = formatTime(current)
                                val durationStr = formatTime(duration)
                                tvCurrentTime.text = currentStr
                                tvTotalTime.text = durationStr
                                
                                if (duration > 0) {
                                    tvTopRightTime.text = "$currentStr / $durationStr"
                                    tvTopRightTime.isVisible = true
                                    pbVideoProgress.max = duration.toInt()
                                    pbVideoProgress.progress = current.toInt()
                                    pbVideoProgress.isVisible = true
                                } else {
                                    tvTopRightTime.isVisible = false
                                }
                                
                                // Auto-sync paused state to prevent stuck overlays!
                                if (paused != isVideoPaused) {
                                    isVideoPaused = paused
                                    if (paused) {
                                        btnPlayPause.setImageResource(R.drawable.ic_play)
                                    } else {
                                        btnPlayPause.setImageResource(R.drawable.ic_pause)
                                    }
                                    
                                    if (!paused && controlsOverlay.isVisible) {
                                        controlsOverlay.removeCallbacks(controlsHideRunnable)
                                        controlsOverlay.postDelayed(controlsHideRunnable, 5000)
                                    } else if (paused && controlsOverlay.isVisible) {
                                        controlsOverlay.removeCallbacks(controlsHideRunnable)
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }
                timeUpdateHandler.postDelayed(this, 500)
            }
        }
    }

    private val pressedKeys = mutableSetOf<Int>()
    private var keyboardLayoutListener: android.view.ViewTreeObserver.OnGlobalLayoutListener? = null

    private val edgeScrollHandler = Handler(Looper.getMainLooper())
    private var edgeScrollAmount = 0
    private val edgeScrollRunnable = object : Runnable {
        override fun run() {
            if (!isEdgeScrolling) return

            if (!isOverlayOpen() || historyOverlay.isVisible) {
                if (historyOverlay.isVisible) {
                    val scroll = historyOverlay.getChildAt(0) as? ScrollView
                    scroll?.scrollBy(0, edgeScrollAmount)
                } else {
                    scrollAtCursor(edgeScrollAmount, false)
                }
            }
            edgeScrollHandler.postDelayed(this, 32) // Smooth ~30fps loop
        }
    }
    private lateinit var passwordBridge: PasswordManagerBridge

    private val tabList = mutableListOf<WebView>()
    private var currentTabIdx = 0

    private val cursorHideRunnable = Runnable {
        mouseCursor.animate().alpha(0f).setDuration(400).withEndAction {
            mouseCursor.isVisible = false
        }.start()
    }

    private fun getBaseDomain(): String {
        val homeUrl = prefs.getString("homeUrl", "https://www.lookmovie2.to/account/watch-history?type=show") ?: "https://www.lookmovie2.to/account/watch-history?type=show"
        return try {
            val uri = java.net.URI(homeUrl)
            "${uri.scheme}://${uri.host}"
        } catch (e: Exception) {
            "https://www.lookmovie2.to"
        }
    }
    
    // Test the current domain; if it fails, auto-switch to the next available mirror
    private fun ensureDomainIsActive() {
        thread {
            try {
                val currentDomain = getBaseDomain()
                val url = java.net.URL(currentDomain)
                val connection = url.openConnection() as java.net.HttpURLConnection
                connection.connectTimeout = 3000
                connection.readTimeout = 3000
                connection.requestMethod = "HEAD"
                connection.connect()
                
                if (connection.responseCode >= 400 && connection.responseCode != 403 && connection.responseCode != 401) {
                    throw Exception("Domain returned error code ${connection.responseCode}")
                }
            } catch (e: Exception) {
                // Connection failed. Cycle through active mirrors until one connects
                val currentDomain = getBaseDomain()
                var newDomain = ""
                for (mirror in activeDomains) {
                    if (mirror == currentDomain) continue
                    try {
                        val url = java.net.URL(mirror)
                        val connection = url.openConnection() as java.net.HttpURLConnection
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        connection.requestMethod = "HEAD"
                        connection.connect()
                        if (connection.responseCode < 400 || connection.responseCode == 403 || connection.responseCode == 401) {
                            newDomain = mirror
                            break
                        }
                    } catch (_: Exception) {}
                }
                
                if (newDomain.isNotEmpty()) {
                    runOnUiThread {
                        val currentHome = prefs.getString("homeUrl", "") ?: ""
                        val wasHistory = currentHome.contains("/watch-history")
                        val newHomeUrl = if (wasHistory) "$newDomain/account/watch-history?type=show" else "$newDomain/"
                        
                        // Update our settings permanently
                        prefs.edit { putString("homeUrl", newHomeUrl) }
                        
                        // Update the active browser window immediately if we are on the broken page
                        val curUrl = browserView.url ?: ""
                        if (curUrl.isEmpty() || curUrl.startsWith(currentDomain)) {
                            browserView.loadUrl(newHomeUrl)
                            android.widget.Toast.makeText(this@MainActivity, "Switched to active mirror: $newDomain", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("SaveanPrefs", MODE_PRIVATE)
        // REDESIGN: watch history moved from /watch-history to /account/watch-history (TV shows tab by default)
        prefs.getString("homeUrl", null)?.let { saved ->
            val migrated = saved.replace(Regex("^(https?://[^/]+)/(account/)?watch-history/?$"), "$1/account/watch-history?type=show")
            if (migrated != saved) prefs.edit().putString("homeUrl", migrated).apply()
        }
        passwordBridge = PasswordManagerBridge(applicationContext) {
            browserView.url ?: ""
        }

        bindViews()
        setupTopBarNavigation()
        setupSettingsMenu()
        setupVideoControls()
        setupKeyboardDetection()

        val rootView = findViewById<View>(android.R.id.content)

        val currentVersionCode = try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0).versionCode
            }
        } catch (_: Exception) { 1 }

        val isExistingUser = prefs.contains("homeUrl") || !prefs.getBoolean("isFirstRun", true)
        val defaultHome = "${getBaseDomain()}/account/watch-history?type=show"
        val loginUrl = "${getBaseDomain()}/account/login"
        // Site login comes from local.properties (not committed); see app/build.gradle.kts
        val defaultEmail = BuildConfig.DEFAULT_LOGIN_EMAIL
        val defaultPass = BuildConfig.DEFAULT_LOGIN_PASSWORD
        val hasDefaultLogin = defaultEmail.isNotBlank() && defaultPass.isNotBlank()

        if (!isExistingUser) {
            prefs.edit {
                putString("homeUrl", defaultHome)
                putStringSet("bookmarks", setOf(defaultHome, getBaseDomain()))
                putBoolean("isFirstRun", false)
                putInt("lastVersionCode", currentVersionCode)
            }
            if (hasDefaultLogin) passwordBridge.saveCredentials(loginUrl, defaultEmail, defaultPass)
        } else {
            // Force update defaults for returning users if needed
            val currentHome = prefs.getString("homeUrl", "")
            if (currentHome == "https://www.google.com" || currentHome.isNullOrEmpty()) {
                prefs.edit { putString("homeUrl", defaultHome) }
            }
            
            val currentBookmarks = prefs.getStringSet("bookmarks", emptySet()) ?: emptySet()
            if (currentBookmarks.size <= 1 && currentBookmarks.contains("https://www.google.com")) {
                prefs.edit { putStringSet("bookmarks", setOf(defaultHome, getBaseDomain())) }
            }

            // Ensure the specific login is always there
            if (hasDefaultLogin) passwordBridge.saveCredentials(loginUrl, defaultEmail, defaultPass)
            
            prefs.edit { putInt("lastVersionCode", currentVersionCode) }
        }

        var homeUrl = prefs.getString("homeUrl", defaultHome) ?: defaultHome
        if (!homeUrl.startsWith("http")) homeUrl = "https://$homeUrl"

        rootView.post {
            createNewTab(homeUrl)
            cursorX = rootView.width / 2f
            cursorY = rootView.height / 2f
            mouseCursor.x = cursorX - (mouseCursor.width / 2f)
            mouseCursor.y = cursorY - (mouseCursor.height / 2f)
            wakeUpCursor()
        }
        
        ensureDomainIsActive()
        AppUpdater(this).checkForUpdates()
    }

    override fun onDestroy() {
        edgeScrollHandler.removeCallbacks(edgeScrollRunnable)
        timeUpdateHandler.removeCallbacks(timeUpdateRunnable)

        keyboardLayoutListener?.let {
            findViewById<View>(android.R.id.content).viewTreeObserver.removeOnGlobalLayoutListener(it)
        }

        for (webView in tabList) {
            webViewContainer.removeView(webView)
            webView.destroy()
        }
        tabList.clear()
        super.onDestroy()
    }

    private fun bindViews() {
        webViewContainer = findViewById(R.id.webViewContainer)
        videoContainer = findViewById(R.id.fullscreenContainer)
        controlsOverlay = findViewById(R.id.tvControlsOverlay)
        loadingProgressBar = findViewById(R.id.loadingProgressBar)

        topBar = findViewById(R.id.topBar)

        btnSettings = findViewById(R.id.btnSettings)
        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnHome = findViewById(R.id.btnHome)
        urlInput = findViewById(R.id.urlInput)
        btnShowBookmarks = findViewById(R.id.btnShowBookmarks)
        btnShowPasswords = findViewById(R.id.btnShowPasswords)
        tabsContainer = findViewById(R.id.tabsContainer)

        val urlLp = urlInput.layoutParams as LinearLayout.LayoutParams
        urlLp.width = 0
        urlLp.weight = 1.0f
        urlLp.marginStart = 8.dpToPx()
        urlLp.marginEnd = 8.dpToPx()
        urlInput.layoutParams = urlLp

        val navButtons = listOf(btnSettings, btnBack, btnForward, btnRefresh, btnHome, btnShowBookmarks, btnShowPasswords)
        for (btn in navButtons) {
            val lp = btn.layoutParams as LinearLayout.LayoutParams
            lp.marginStart = 4.dpToPx()
            lp.marginEnd = 4.dpToPx()
            btn.layoutParams = lp

            btn.background = GradientDrawable().apply {
                cornerRadius = 10.dpToPx().toFloat()
                setColor("#2A2A2A".toColorInt())
            }
            btn.setTextColor(Color.WHITE)
            btn.setPadding(0, 0, 0, 0)
        }

        btnSettings.text = "⚙"
        mouseCursor = findViewById<ImageView>(R.id.mouseCursor).apply {
            val lp = this.layoutParams
            lp.width = 24.dpToPx()
            lp.height = 24.dpToPx()
            this.layoutParams = lp

            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#4D000000".toColorInt())
                setStroke(2.dpToPx(), Color.WHITE)
            }
            setImageResource(android.R.color.transparent)
            elevation = 150f
            translationZ = 150f
        }

        urlInput.background = GradientDrawable().apply {
            cornerRadius = 10.dpToPx().toFloat()
            setColor("#33FFFFFF".toColorInt())
            setStroke(1.dpToPx(), "#4DFFFFFF".toColorInt())
        }

        btnBack.text = "❮"
        btnForward.text = "❯"
        btnRefresh.text = "↻"
        btnHome.text = "🏠"
        btnShowBookmarks.apply {
            text = "★"
            val lp = layoutParams as LinearLayout.LayoutParams
            lp.width = 36.dpToPx()
            layoutParams = lp
        }
        btnShowPasswords.apply {
            text = "🔑"
            val lp = layoutParams as LinearLayout.LayoutParams
            lp.width = 36.dpToPx()
            layoutParams = lp
        }

        settingsOverlay = findViewById(R.id.settingsOverlay)
        inputHomePage = findViewById(R.id.inputHomePage)
        btnSaveHome = findViewById(R.id.btnSaveHome)

        btnClearCache = findViewById(R.id.btnClearCache)
        btnClearHistory = findViewById(R.id.btnClearHistory)
        btnManageBookmarks = findViewById(R.id.btnManageBookmarks)
        btnManageHistory = findViewById(R.id.btnManageHistory)
        btnManagePasswords = findViewById(R.id.btnManagePasswords)
        btnCloseSettings = findViewById(R.id.btnCloseSettings)
        spinnerMouseSpeed = findViewById(R.id.spinnerMouseSpeed)
        spinnerMaxMouseSpeed = findViewById(R.id.spinnerMaxMouseSpeed)
        spinnerEdgeScrollSpeed = findViewById(R.id.spinnerEdgeScrollSpeed)
        spinnerHoldScrollSpeed = findViewById(R.id.spinnerHoldScrollSpeed)

        val container = settingsOverlay.findViewById<LinearLayout>(R.id.settingsContentContainer)
        container?.let {
            for (i in 0 until it.childCount) {
                val view = it.getChildAt(i)
                val lp = view.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.width = LinearLayout.LayoutParams.MATCH_PARENT

                if (view is Button) {
                    lp.topMargin = 4.dpToPx()
                    lp.bottomMargin = 10.dpToPx()
                    view.background = GradientDrawable().apply {
                        cornerRadius = 10.dpToPx().toFloat()
                        setColor("#333333".toColorInt())
                    }
                    view.setTextColor(Color.WHITE)
                    view.textSize = 13f
                    view.isAllCaps = false
                    view.setPadding(16.dpToPx(), 0, 16.dpToPx(), 0)
                } else if (view is Spinner) {
                    lp.bottomMargin = 12.dpToPx()
                } else if (view is EditText) {
                    lp.bottomMargin = 12.dpToPx()
                } else if (view is TextView) {
                    val txt = view.text.toString()
                    if (txt.contains("&") || txt.contains("Maintenance") || txt.contains("Management") || txt.contains("Controls")) {
                        lp.topMargin = 20.dpToPx()
                        lp.bottomMargin = 8.dpToPx()
                    }
                }
                view.layoutParams = lp
            }
        }

        passwordManagerOverlay = findViewById(R.id.passwordManagerOverlay)
        passwordsListContainer = findViewById(R.id.passwordsListContainer)
        btnClosePasswords = findViewById(R.id.btnClosePasswords)
        inputPasswordUrl = findViewById(R.id.inputPasswordUrl)
        inputPasswordUser = findViewById(R.id.inputPasswordUser)
        inputPasswordPass = findViewById(R.id.inputPasswordPass)
        btnSaveNewPassword = findViewById(R.id.btnSaveNewPassword)

        bookmarksOverlay = findViewById(R.id.bookmarksOverlay)
        bookmarksListContainer = findViewById(R.id.bookmarksListContainer)
        btnCloseBookmarksOverlay = findViewById(R.id.btnCloseBookmarksOverlay)

        manageBookmarksOverlay = findViewById(R.id.manageBookmarksOverlay)
        manageBookmarksListContainer = findViewById(R.id.manageBookmarksListContainer)
        btnCloseManageBookmarks = findViewById(R.id.btnCloseManageBookmarks)
        inputBookmarkUrl = findViewById(R.id.inputBookmarkUrl)
        btnSaveNewBookmark = findViewById(R.id.btnSaveNewBookmark)

        historyOverlay = findViewById(R.id.historyOverlay)
        historyListContainer = findViewById(R.id.historyListContainer)
        btnCloseHistory = findViewById(R.id.btnCloseHistory)
        tvHistoryCount = findViewById(R.id.tvHistoryCount)
        historyLoadingBar = findViewById(R.id.historyLoadingBar)

        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnRewind = findViewById(R.id.btnRewind)
        btnFastForward = findViewById(R.id.btnFastForward)
        nextEpisodeButton = findViewById(R.id.btnNextEpisode)
        spinnerVideoSpeed = findViewById(R.id.spinnerVideoSpeed)
        spinnerVideoQuality = findViewById(R.id.spinnerVideoQuality)
        spinnerVolumeBoost = findViewById(R.id.spinnerVolumeBoost)
        spinnerCaptions = findViewById(R.id.spinnerCaptions)
        btnExitFullscreen = findViewById(R.id.btnExitFullscreen)
        playerControlsContent = findViewById(R.id.playerControlsContent)
        skipHUD = findViewById(R.id.skipHUD)
        tvCurrentTime = findViewById(R.id.tvCurrentTime)
        tvTotalTime = findViewById(R.id.tvTotalTime)
        pbVideoProgress = findViewById(R.id.pbVideoProgress)
        tvVideoTitle = findViewById(R.id.tvVideoTitle)
        tvTopRightTime = findViewById(R.id.tvTopRightTime)
        videoTitleContainer = findViewById(R.id.videoTitleContainer)
        videoLoadingSpinner = findViewById(R.id.videoLoadingSpinner)

        applyTVFocusBehavior(
            btnSettings, btnBack, btnForward, btnRefresh, btnHome, btnShowBookmarks, btnShowPasswords,
            inputHomePage, btnSaveHome, btnClearCache, btnClearHistory, btnManageBookmarks,
            btnManageHistory, btnManagePasswords, spinnerMouseSpeed, spinnerMaxMouseSpeed,
            spinnerEdgeScrollSpeed, spinnerHoldScrollSpeed, btnCloseSettings,
            inputPasswordUrl, inputPasswordUser, inputPasswordPass, btnSaveNewPassword, btnClosePasswords,
            inputBookmarkUrl, btnSaveNewBookmark, btnCloseManageBookmarks, btnCloseBookmarksOverlay, btnCloseHistory
        )

        urlInput.setOnFocusChangeListener { _, hasFocus ->
            urlInput.background = GradientDrawable().apply {
                cornerRadius = 10.dpToPx().toFloat()
                setColor("#33FFFFFF".toColorInt())
                setStroke(if (hasFocus) 4.dpToPx() else 1.dpToPx(), if (hasFocus) "#009CFF".toColorInt() else "#4DFFFFFF".toColorInt())
            }
        }

        applyVideoFocusBehavior(btnRewind, btnPlayPause, btnFastForward, nextEpisodeButton, btnExitFullscreen, spinnerVideoQuality, spinnerVolumeBoost, spinnerCaptions, spinnerVideoSpeed)
    }

    private fun applyCurrentAudioMode() {
        val savedModeIndex = prefs.getInt("audioModeIndex", 0)
        val modes = arrayOf("normal", "auto", "2.0", "3.0", "4.0")
        val mode = if (savedModeIndex in modes.indices) modes[savedModeIndex] else "normal"
        
        val js = """
            (function(mode) {
                function applyAudio(doc, win) {
                    var v = doc.querySelector('video');
                    if (!v) return false;
                    
                    if (!v.__audioContext) {
                        try {
                            var AudioContext = win.AudioContext || win.webkitAudioContext;
                            if (!AudioContext) return false;
                            v.__audioContext = new AudioContext();
                            v.__mediaSource = v.__audioContext.createMediaElementSource(v);
                            
                            v.__audioNodes = {};
                            
                            // Advanced Broadcast-Style Audio Chain
                            v.__audioNodes.preAmp = v.__audioContext.createGain();             // Initial boost
                            v.__audioNodes.eqLow = v.__audioContext.createBiquadFilter();      // Sub-bass control
                            v.__audioNodes.eqHigh = v.__audioContext.createBiquadFilter();     // Dialogue clarity
                            v.__audioNodes.deEsser = v.__audioContext.createBiquadFilter();    // Harsh sibilance control
                            v.__audioNodes.compressor = v.__audioContext.createDynamicsCompressor(); // Dynamic Leveler
                            v.__audioNodes.postGain = v.__audioContext.createGain();           // Final Make-up
                            v.__audioNodes.limiter = v.__audioContext.createDynamicsCompressor(); // Brickwall Peak Limiter
                            
                            // Configure EQ logic
                            v.__audioNodes.eqLow.type = 'highpass';
                            v.__audioNodes.eqLow.frequency.value = 85; // Sharp cutoff at 85Hz to protect TV speakers
                            v.__audioNodes.eqLow.Q.value = 0.707;
                            
                            v.__audioNodes.eqHigh.type = 'peaking';
                            v.__audioNodes.eqHigh.frequency.value = 2500; // Fletcher-Munson vocal presence
                            v.__audioNodes.eqHigh.Q.value = 1.1;
                            
                            v.__audioNodes.deEsser.type = 'peaking';
                            v.__audioNodes.deEsser.frequency.value = 7500; // Tame harsh 'S' sounds
                            v.__audioNodes.deEsser.Q.value = 1.8;
                            
                            // Connect the chain
                            v.__mediaSource.connect(v.__audioNodes.preAmp);
                            v.__audioNodes.preAmp.connect(v.__audioNodes.eqLow);
                            v.__audioNodes.eqLow.connect(v.__audioNodes.eqHigh);
                            v.__audioNodes.eqHigh.connect(v.__audioNodes.deEsser);
                            v.__audioNodes.deEsser.connect(v.__audioNodes.compressor);
                            v.__audioNodes.compressor.connect(v.__audioNodes.postGain);
                            v.__audioNodes.postGain.connect(v.__audioNodes.limiter);
                            v.__audioNodes.limiter.connect(v.__audioContext.destination);
                            
                        } catch (e) {
                            return false;
                        }
                    } else if (v.__audioNodes && !v.__audioNodes.deEsser) {
                        // Purge old topology
                        try {
                            if (v.__audioNodes.leveler) v.__audioNodes.leveler.disconnect();
                            if (v.__audioNodes.makeup) v.__audioNodes.makeup.disconnect();
                            if (v.__audioNodes.limiter) v.__audioNodes.limiter.disconnect();
                            if (v.__audioNodes.preGain) v.__audioNodes.preGain.disconnect();
                            if (v.__audioNodes.compressor) v.__audioNodes.compressor.disconnect();
                            if (v.__audioNodes.postGain) v.__audioNodes.postGain.disconnect();
                            if (v.__audioNodes.preAmp) v.__audioNodes.preAmp.disconnect();
                            if (v.__audioNodes.eqLow) v.__audioNodes.eqLow.disconnect();
                            if (v.__audioNodes.eqHigh) v.__audioNodes.eqHigh.disconnect();
                            v.__mediaSource.disconnect();
                        } catch(e) {}
                        
                        // Rebuild Advanced Reference-Grade Chain
                        v.__audioNodes.preAmp = v.__audioContext.createGain();             
                        v.__audioNodes.eqLow = v.__audioContext.createBiquadFilter();      
                        v.__audioNodes.eqHigh = v.__audioContext.createBiquadFilter();     
                        v.__audioNodes.deEsser = v.__audioContext.createBiquadFilter();    
                        v.__audioNodes.compressor = v.__audioContext.createDynamicsCompressor(); 
                        v.__audioNodes.postGain = v.__audioContext.createGain();           
                        v.__audioNodes.limiter = v.__audioContext.createDynamicsCompressor(); 
                        
                        v.__audioNodes.eqLow.type = 'highpass';
                        v.__audioNodes.eqLow.frequency.value = 85; 
                        v.__audioNodes.eqLow.Q.value = 0.707;
                        
                        v.__audioNodes.eqHigh.type = 'peaking';
                        v.__audioNodes.eqHigh.frequency.value = 2500; 
                        v.__audioNodes.eqHigh.Q.value = 1.1;
                        
                        v.__audioNodes.deEsser.type = 'peaking';
                        v.__audioNodes.deEsser.frequency.value = 7500; 
                        v.__audioNodes.deEsser.Q.value = 1.8;
                        
                        v.__mediaSource.connect(v.__audioNodes.preAmp);
                        v.__audioNodes.preAmp.connect(v.__audioNodes.eqLow);
                        v.__audioNodes.eqLow.connect(v.__audioNodes.eqHigh);
                        v.__audioNodes.eqHigh.connect(v.__audioNodes.deEsser);
                        v.__audioNodes.deEsser.connect(v.__audioNodes.compressor);
                        v.__audioNodes.compressor.connect(v.__audioNodes.postGain);
                        v.__audioNodes.postGain.connect(v.__audioNodes.limiter);
                        v.__audioNodes.limiter.connect(v.__audioContext.destination);
                    }
                    
                    if (v.__audioNodes) {
                        var ctx = v.__audioContext;
                        var t = ctx.currentTime;
                        
                        if (mode === 'normal') {
                            // Flat Bypass
                            v.__audioNodes.preAmp.gain.setTargetAtTime(1.0, t, 0.1);
                            v.__audioNodes.eqLow.gain.setTargetAtTime(0, t, 0.1);     // Highpass becomes a flat shelf at 0dB (effectively off for peaking/shelf, but since it's a highpass, we must handle it by modifying the Q or freq, or just accept the tiny 85hz roll-off which is fine for TVs)
                            // To properly bypass a highpass, we can set frequency to 10Hz
                            v.__audioNodes.eqLow.frequency.setTargetAtTime(10, t, 0.1);
                            v.__audioNodes.eqHigh.gain.setTargetAtTime(0, t, 0.1);
                            v.__audioNodes.deEsser.gain.setTargetAtTime(0, t, 0.1);
                            
                            v.__audioNodes.compressor.threshold.setTargetAtTime(0, t, 0.1);
                            v.__audioNodes.compressor.ratio.setTargetAtTime(1, t, 0.1);
                            
                            v.__audioNodes.postGain.gain.setTargetAtTime(1.0, t, 0.1);
                            
                            v.__audioNodes.limiter.threshold.setTargetAtTime(0, t, 0.1);
                            v.__audioNodes.limiter.ratio.setTargetAtTime(1, t, 0.1);
                        } else if (mode === 'auto') {
                            // ULTIMATE TV AUTO-BALANCE MODE (Reference Broadcast Grade)
                            
                            // 1. Pre-amp: Boost everything so quiet videos trigger the LUFS leveler
                            v.__audioNodes.preAmp.gain.setTargetAtTime(1.5, t, 0.1);
                            
                            // 2. EQ: Speaker Protection & Vocal Presence
                            v.__audioNodes.eqLow.frequency.setTargetAtTime(85, t, 0.1); // Cut rumbling bass that blows TV speakers
                            v.__audioNodes.eqHigh.gain.setTargetAtTime(4.5, t, 0.1);  // +4.5dB Vocal Clarity Peak
                            v.__audioNodes.deEsser.gain.setTargetAtTime(-2.5, t, 0.1); // -2.5dB cut on harsh 'S' and 'T' sounds
                            
                            // 3. Smart Compressor (Auto-Leveler): Smoothly rides the volume
                            v.__audioNodes.compressor.threshold.setTargetAtTime(-35, t, 0.1);
                            v.__audioNodes.compressor.knee.setTargetAtTime(30, t, 0.1); 
                            v.__audioNodes.compressor.ratio.setTargetAtTime(8, t, 0.1);
                            v.__audioNodes.compressor.attack.setTargetAtTime(0.05, t, 0.1);  // 50ms: Smooth envelope
                            v.__audioNodes.compressor.release.setTargetAtTime(0.5, t, 0.1);  // 500ms: Smooth recovery
                            
                            // 4. Post-Gain: Master Volume Boost
                            v.__audioNodes.postGain.gain.setTargetAtTime(4.0, t, 0.1);
                            
                            // 5. Peak Brickwall Limiter: Absolute protection against digital clipping
                            v.__audioNodes.limiter.threshold.setTargetAtTime(-1.0, t, 0.1);
                            v.__audioNodes.limiter.knee.setTargetAtTime(0.0, t, 0.1);
                            v.__audioNodes.limiter.ratio.setTargetAtTime(20.0, t, 0.1);
                            v.__audioNodes.limiter.attack.setTargetAtTime(0.002, t, 0.1); // 2ms lightning fast catch
                            v.__audioNodes.limiter.release.setTargetAtTime(0.06, t, 0.1); // 60ms release
                            
                        } else {
                            // RAW BOOST MODES (2x, 3x, 4x)
                            var mult = parseFloat(mode);
                            
                            // Pre-amp flat
                            v.__audioNodes.preAmp.gain.setTargetAtTime(1.0, t, 0.1);
                            
                            // Still apply the 85Hz bass cut to protect speakers from the massive boost
                            v.__audioNodes.eqLow.frequency.setTargetAtTime(85, t, 0.1);
                            v.__audioNodes.eqHigh.gain.setTargetAtTime(0, t, 0.1);
                            v.__audioNodes.deEsser.gain.setTargetAtTime(0, t, 0.1);
                            
                            // Disable the auto-leveler
                            v.__audioNodes.compressor.threshold.setTargetAtTime(0, t, 0.1);
                            v.__audioNodes.compressor.ratio.setTargetAtTime(1, t, 0.1);
                            
                            // Apply the massive raw boost
                            v.__audioNodes.postGain.gain.setTargetAtTime(mult, t, 0.1);
                            
                            // Engage the Brickwall Safety Limiter
                            v.__audioNodes.limiter.threshold.setTargetAtTime(-1.5, t, 0.1);
                            v.__audioNodes.limiter.knee.setTargetAtTime(0.0, t, 0.1);
                            v.__audioNodes.limiter.ratio.setTargetAtTime(20.0, t, 0.1);
                            v.__audioNodes.limiter.attack.setTargetAtTime(0.002, t, 0.1); // 2ms 
                            v.__audioNodes.limiter.release.setTargetAtTime(0.06, t, 0.1); // 60ms
                        }
                    }
                    return true;
                }
                
                if(!applyAudio(document, window)) {
                    var frames = document.querySelectorAll('iframe');
                    for(var j=0; j<frames.length; j++) {
                        try {
                            var d = frames[j].contentDocument || frames[j].contentWindow.document;
                            var w = frames[j].contentWindow;
                            if(d && applyAudio(d, w)) return;
                        } catch(e) {}
                    }
                }
            })('$mode');
        """.trimIndent()
        browserView.evaluateJavascript(js, null)
    }

    private fun applyVideoFocusBehavior(vararg views: View?) {
        for (v in views) {
            if (v == null) continue
            val originalTint = v.backgroundTintList
            val originalZ = v.translationZ
            v.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    v.animate().scaleX(1.02f).scaleY(1.02f).translationZ(30f).setDuration(150).start()
                    if (v is Button || v is ImageButton) {
                        v.backgroundTintList = ColorStateList.valueOf("#E50914".toColorInt())
                    }
                } else {
                    v.animate().scaleX(1f).scaleY(1f).translationZ(originalZ).setDuration(150).start()
                    if (v is Button || v is ImageButton) {
                        v.backgroundTintList = originalTint
                    }
                }
            }
        }
    }

    private fun applyTVFocusBehavior(vararg views: View?) {
        for (v in views) {
            if (v == null) continue
            val originalTint = v.backgroundTintList
            val originalZ = v.translationZ
            val originalBackground = v.background
            v.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    if (v is Button || v is ImageButton || v is EditText) {
                        if (v.id != R.id.urlInput) {
                            v.animate().scaleX(1.02f).scaleY(1.02f).translationZ(30f).setDuration(150).start()
                        }
                        v.background = GradientDrawable().apply {
                            setStroke(4.dpToPx(), Color.parseColor("#009CFF"))
                            cornerRadius = 10.dpToPx().toFloat()
                            setColor(Color.parseColor("#333333"))
                        }
                    }
                } else {
                    if (v.id != R.id.urlInput) {
                        v.animate().scaleX(1f).scaleY(1f).translationZ(originalZ).setDuration(150).start()
                    }
                    v.backgroundTintList = originalTint
                    v.background = originalBackground
                }
            }
        }
    }

    private fun updateHistoryTitle(view: View, newTitle: String) {
        if (view is TextView && (view.text.toString().contains("History", true))) {
            view.text = newTitle
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                updateHistoryTitle(view.getChildAt(i), newTitle)
            }
        }
    }

    private fun wakeUpCursor() {
        if (structuralVideoView != null) return
        mouseCursor.removeCallbacks(cursorHideRunnable)
        mouseCursor.alpha = 1f
        mouseCursor.isVisible = true
        mouseCursor.postDelayed(cursorHideRunnable, 3500)
    }

    private fun setupTopBarNavigation() {
        btnSettings.setOnClickListener { openSettings() }
        btnBack.setOnClickListener { if (browserView.canGoBack()) browserView.goBack() }
        btnForward.setOnClickListener { if (browserView.canGoForward()) browserView.goForward() }
        btnRefresh.setOnClickListener { browserView.reload() }
        btnHome.setOnClickListener {
            val h = prefs.getString("homeUrl", "https://www.lookmovie2.to/account/watch-history?type=show") ?: "https://www.lookmovie2.to/account/watch-history?type=show"
            loadUrlRobustly(h)
        }
        btnShowBookmarks.setOnClickListener { showBookmarksListOverlay() }
        btnShowPasswords.setOnClickListener { openOverlay(passwordManagerOverlay, inputPasswordUrl); loadPasswordsList() }
        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) { loadCustomUrl(); true } else false
        }
    }

    private fun loadUrlRobustly(url: String) {
        var f = url.trim()
        if (f.isNotEmpty()) {
            if (!f.startsWith("http")) f = "https://$f"
            browserView.loadUrl(f)
            browserView.requestFocus()
        }
    }

    private fun loadCustomUrl() {
        val input = urlInput.text.toString().trim()
        if (input.isNotEmpty()) {
            val isUrl = android.util.Patterns.WEB_URL.matcher(input).matches()

            if (isUrl) {
                var f = input
                if (!f.startsWith("http")) f = "https://$f"
                browserView.loadUrl(f)
            } else {
                val encodedQuery = java.net.URLEncoder.encode(input, "UTF-8")
                browserView.loadUrl("https://www.google.com/search?q=$encodedQuery")
            }
            hideKeyboard(urlInput)
            browserView.requestFocus()
        }
    }

    private fun openSettings() {
        openOverlay(settingsOverlay, btnSaveHome)
        inputHomePage.setText(prefs.getString("homeUrl", "https://www.lookmovie2.to/account/watch-history?type=show"))
    }

    private fun closeAllOverlays() {
        settingsOverlay.isVisible = false; passwordManagerOverlay.isVisible = false; bookmarksOverlay.isVisible = false; manageBookmarksOverlay.isVisible = false; historyOverlay.isVisible = false
        topBar.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        webViewContainer.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        browserView.requestFocus()
    }

    private fun openOverlay(overlay: View, initialFocus: View) {
        closeAllOverlays()
        topBar.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        webViewContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        overlay.isVisible = true
        if (overlay is RelativeLayout) { overlay.isFocusable = true; overlay.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS }
        initialFocus.isVisible = true
        initialFocus.requestFocus()
        mouseCursor.bringToFront()
        wakeUpCursor()
    }

    private fun Int.dpToPx() = (this * resources.displayMetrics.density).toInt()

    private fun setupSettingsMenu() {
        btnSaveHome.setOnClickListener {
            val h = inputHomePage.text.toString().trim()
            if (h.isNotEmpty()) {
                prefs.edit { putString("homeUrl", h) }
                Toast.makeText(this, "Home Updated", Toast.LENGTH_SHORT).show()
            }
        }
        btnClearCache.setOnClickListener {
            browserView.clearCache(true)
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            Toast.makeText(this, "Cache & Cookies Cleared", Toast.LENGTH_SHORT).show()
        }
        btnClearHistory.setOnClickListener {
            prefs.edit { remove("BrowserHistoryList") }
            Toast.makeText(this, "History Cleared", Toast.LENGTH_SHORT).show()
        }
        btnManageBookmarks.setOnClickListener { openOverlay(manageBookmarksOverlay, inputBookmarkUrl); loadManageBookmarksList() }
        btnManageHistory.setOnClickListener {
            openOverlay(historyOverlay, btnCloseHistory)
            loadBrowserHistoryList()
        }
        btnManagePasswords.setOnClickListener { openOverlay(passwordManagerOverlay, inputPasswordUrl); loadPasswordsList() }
        btnCloseSettings.setOnClickListener { closeAllOverlays() }

        setupMouseSettings()

        btnSaveNewPassword.setOnClickListener {
            val u = inputPasswordUrl.text.toString().trim()
            val us = inputPasswordUser.text.toString().trim()
            val p = inputPasswordPass.text.toString().trim()
            if (u.isNotEmpty() && us.isNotEmpty() && p.isNotEmpty()) {
                passwordBridge.saveCredentials(u, us, p)
                loadPasswordsList()
                inputPasswordUrl.setText(""); inputPasswordUser.setText(""); inputPasswordPass.setText("")
            }
        }
        btnClosePasswords.setOnClickListener { closeAllOverlays() }
        passwordManagerOverlay.setOnClickListener { closeAllOverlays() }

        btnSaveNewBookmark.setOnClickListener {
            val u = inputBookmarkUrl.text.toString().trim()
            if (u.isNotEmpty()) {
                saveBookmark(if (!u.startsWith("http")) "https://$u" else u)
                loadManageBookmarksList()
                inputBookmarkUrl.setText("")
            }
        }
        btnCloseManageBookmarks.setOnClickListener { closeAllOverlays() }
        btnCloseBookmarksOverlay.setOnClickListener { closeAllOverlays() }
        btnCloseHistory.setOnClickListener { closeAllOverlays() }
    }

    private fun loadPasswordsList() {
        passwordsListContainer.removeAllViews()
        val all = passwordBridge.getAllCredentials()
        if (all.isEmpty()) {
            passwordsListContainer.addView(TextView(this).apply { text = "No passwords"; setTextColor(Color.GRAY); gravity = android.view.Gravity.CENTER; setPadding(0, 16.dpToPx(), 0, 0) })
            btnClosePasswords.requestFocus()
        } else {
            val entries = all.entries.toList()
            for (i in entries.indices) {
                val entry = entries[i]
                val creds = try { JSONObject(entry.value.toString()) } catch(_: Exception) { JSONObject() }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(12.dpToPx(), 12.dpToPx(), 12.dpToPx(), 12.dpToPx())
                }

                val textDisplay = TextView(this).apply {
                    text = "${entry.key}\nUser: ${creds.optString("user")}"
                    setTextColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 16.dpToPx() }
                    isFocusable = true
                    setOnFocusChangeListener { _, has ->
                        setBackgroundColor(if (has) "#009CFF".toColorInt() else Color.TRANSPARENT)
                    }
                }

                val fillBtn = Button(this).apply {
                    text = "Fill"
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 48.dpToPx()).apply { marginEnd = 8.dpToPx() }
                    backgroundTintList = ColorStateList.valueOf("#009CFF".toColorInt())
                    setOnClickListener {
                        injectAutofillScript(browserView, creds.optString("user"), creds.optString("pass"))
                        closeAllOverlays()
                        Toast.makeText(this@MainActivity, "Attempting Autofill...", Toast.LENGTH_SHORT).show()
                    }
                }
                applyTVFocusBehavior(fillBtn)

                val domain = getBaseDomain()
                if (i == 0 && browserView.url?.contains("/account/login", ignoreCase = true) == true && browserView.url?.startsWith(domain) == true) {
                    fillBtn.postDelayed({
                        if (passwordManagerOverlay.isVisible) {
                            fillBtn.performClick()
                        }
                    }, 500)
                }

                val deleteBtn = Button(this).apply {
                    text = "Delete"
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 48.dpToPx())
                    backgroundTintList = ColorStateList.valueOf("#8B0000".toColorInt())
                    setOnClickListener { passwordBridge.deleteCredentials(entry.key); loadPasswordsList() }
                }
                applyTVFocusBehavior(deleteBtn)

                row.addView(textDisplay)
                row.addView(fillBtn)
                row.addView(deleteBtn)
                passwordsListContainer.addView(row)
            }
        }
    }

    private fun loadManageBookmarksList() {
        manageBookmarksListContainer.removeAllViews()
        val saved = prefs.getStringSet("bookmarks", setOf()) ?: setOf()
        if (saved.isEmpty()) {
            manageBookmarksListContainer.addView(TextView(this).apply { text = "No bookmarks"; setTextColor(Color.GRAY); gravity = android.view.Gravity.CENTER; setPadding(0, 16.dpToPx(), 0, 0) })
            btnCloseManageBookmarks.requestFocus()
        } else {
            val list = saved.toList()
            val rowIds = List(list.size) { View.generateViewId() to View.generateViewId() }

            inputBookmarkUrl.nextFocusDownId = rowIds[0].first
            btnSaveNewBookmark.nextFocusDownId = rowIds[0].first

            for (i in list.indices) {
                val url = list[i]
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(12.dpToPx(), 12.dpToPx(), 12.dpToPx(), 12.dpToPx())
                }

                val ids = rowIds[i]
                val tvId = ids.first
                val btnId = ids.second

                val textDisplay = TextView(this).apply {
                    id = tvId
                    text = url
                    setTextColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 16.dpToPx() }
                    isFocusable = true
                    nextFocusRightId = btnId

                    if (i > 0) {
                        nextFocusUpId = rowIds[i - 1].first
                    } else {
                        nextFocusUpId = R.id.inputBookmarkUrl
                    }

                    if (i < list.size - 1) {
                        nextFocusDownId = rowIds[i + 1].first
                    }

                    setOnFocusChangeListener { _, has ->
                        setBackgroundColor(if (has) "#009CFF".toColorInt() else Color.TRANSPARENT)
                        animate().scaleX(if(has) 1.02f else 1f).scaleY(if(has) 1.02f else 1f).setDuration(100).start()
                    }
                }

                val deleteBtn = Button(this).apply {
                    id = btnId
                    text = "X"
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 48.dpToPx())
                    backgroundTintList = ColorStateList.valueOf("#8B0000".toColorInt())
                    nextFocusLeftId = tvId

                    if (i > 0) nextFocusUpId = rowIds[i - 1].second
                    else nextFocusUpId = R.id.btnSaveNewBookmark

                    if (i < list.size - 1) nextFocusDownId = rowIds[i + 1].second

                    setOnClickListener {
                        val newSet = saved.filter { it != url }.toSet()
                        prefs.edit { putStringSet("bookmarks", newSet) }
                        loadManageBookmarksList()
                    }
                }
                applyTVFocusBehavior(deleteBtn)

                row.addView(textDisplay)
                row.addView(deleteBtn)
                manageBookmarksListContainer.addView(row)
            }
        }
    }

    private fun showBookmarksListOverlay() {
        bookmarksListContainer.removeAllViews()

        val addCurrentBtn = Button(this).apply {
            text = "★ Add current page as bookmark"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = 12.dpToPx().toFloat()
                setColor(Color.parseColor("#009CFF"))
            }
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 52.dpToPx()).apply {
                bottomMargin = 24.dpToPx()
            }
            setOnClickListener {
                val url = browserView.url
                if (!url.isNullOrEmpty()) {
                    saveBookmark(url)
                    Toast.makeText(this@MainActivity, "Bookmark Added", Toast.LENGTH_SHORT).show()
                    showBookmarksListOverlay()
                }
            }
        }
        applyTVFocusBehavior(addCurrentBtn)
        bookmarksListContainer.addView(addCurrentBtn)

        val saved = prefs.getStringSet("bookmarks", setOf()) ?: setOf()
        if (saved.isEmpty()) {
            bookmarksListContainer.addView(TextView(this).apply {
                text = "No saved bookmarks"; setTextColor(Color.GRAY); gravity = android.view.Gravity.CENTER; setPadding(0, 16.dpToPx(), 0, 16.dpToPx())
            })
        } else {
            for (url in saved) {
                val btn = Button(this).apply {
                    text = url
                    setTextColor(Color.WHITE)
                    backgroundTintList = ColorStateList.valueOf("#222222".toColorInt())
                    isAllCaps = false
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END

                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = 8.dpToPx()
                        minHeight = 48.dpToPx()
                    }
                    setPadding(16.dpToPx(), 12.dpToPx(), 16.dpToPx(), 12.dpToPx())
                    setOnClickListener { browserView.loadUrl(url); closeAllOverlays() }
                }
                applyTVFocusBehavior(btn)
                bookmarksListContainer.addView(btn)
            }
        }
        openOverlay(bookmarksOverlay, btnCloseBookmarksOverlay)
    }

    private fun saveBookmark(url: String) {
        val s = prefs.getStringSet("bookmarks", setOf())?.toMutableSet() ?: mutableSetOf()
        s.add(url)
        prefs.edit { putStringSet("bookmarks", s) }
    }

    private fun setupKeyboardDetection() {
        val root = findViewById<View>(android.R.id.content)
        keyboardLayoutListener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
            val r = android.graphics.Rect(); root.getWindowVisibleDisplayFrame(r)
            val wasVisible = isKeyboardVisible
            isKeyboardVisible = (root.rootView.height - r.bottom) > root.rootView.height * 0.15
            
            if (wasVisible && !isKeyboardVisible) {
                // Keyboard was just hidden (e.g. Back button pressed on keyboard)
                if (urlInput.hasFocus()) {
                    urlInput.clearFocus()
                    browserView.requestFocus()
                }
            }

            if (!isKeyboardVisible && !isOverlayOpen() && structuralVideoView == null) {
                wakeUpCursor()
            } else if (isKeyboardVisible && !isOverlayOpen()) {
                // Keep cursor available even with keyboard to allow clicking out
                wakeUpCursor()
            } else if (isKeyboardVisible) {
                mouseCursor.isVisible = false
            }
        }
        root.viewTreeObserver.addOnGlobalLayoutListener(keyboardLayoutListener)
    }

    private fun isOverlayOpen() = settingsOverlay.isVisible || passwordManagerOverlay.isVisible || bookmarksOverlay.isVisible || manageBookmarksOverlay.isVisible || historyOverlay.isVisible

    // REDESIGN: the new site uses JW Player. These helpers reach it through its JavaScript API when
    // the page exposes window.jwplayer, and otherwise press its menu items the way JW Player expects.
    private val jwHelpersJs = """
        function saveanGetJw() {
            try {
                if (typeof window.jwplayer !== 'function') return null;
                var p = window.jwplayer();
                if (p && typeof p.getState === 'function') return p;
                var el = document.querySelector('.jwplayer');
                if (el && el.id) { p = window.jwplayer(el.id); if (p && typeof p.getState === 'function') return p; }
            } catch(e) {}
            return null;
        }
        function saveanJwPress(el, withClick) {
            if (!el) return;
            var o = { bubbles: true, cancelable: true, view: window };
            try {
                if (window.PointerEvent) {
                    el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, pointerType: 'mouse', isPrimary: true }));
                    el.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true, pointerType: 'mouse', isPrimary: true }));
                }
            } catch(e) {}
            try { el.dispatchEvent(new MouseEvent('mousedown', o)); el.dispatchEvent(new MouseEvent('mouseup', o)); } catch(e) {}
            if (withClick !== false) { try { el.dispatchEvent(new MouseEvent('click', o)); } catch(e) {} }
        }
        function saveanIsEnglish(t) {
            t = (t || '').toLowerCase();
            return t.indexOf('english') !== -1 || t.indexOf('eng') !== -1 || t === 'en' || t.indexOf('en ') === 0 || t.indexOf('en-') === 0;
        }
        function saveanJwCaptionItems() {
            return document.querySelectorAll('.jw-settings-submenu-captions .jw-settings-content-item, [id*="submenu-captions"] .jw-settings-content-item');
        }
    """.trimIndent()

    private fun setupVideoControls() {
        val playPauseJs = """
            javascript:(function() {
                var v = document.querySelector('video');
                if (!v) {
                    var iframes = document.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        try {
                            var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                            if (doc) { var iv = doc.querySelector('video'); if (iv) { v = iv; break; } }
                        } catch(e) {}
                    }
                }
                if (v) { if (v.paused) v.play(); else v.pause(); }
            })();
        """.trimIndent()

        btnPlayPause.setOnClickListener {
            browserView.evaluateJavascript(playPauseJs, null)
        }

        btnRewind.setOnClickListener {
            triggerInstantSkipUI(-configurableSkipSeconds, true)
        }

        btnFastForward.setOnClickListener {
            triggerInstantSkipUI(configurableSkipSeconds, true)
        }
        
        val qualities = arrayOf("FullHD", "HD", "480p")
        spinnerVideoQuality.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, qualities)
        spinnerVideoQuality.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                if (isUpdatingSpinners) return
                val q = qualities[pos]
                val js = """
                    (function(q) {
                        $jwHelpersJs
                        // REDESIGN: JW Player names qualities 1080p / 720p / 480p
                        var qRe = q === 'FullHD' ? /1080/ : (q === 'HD' ? /720/ : /480/);
                        var jp = saveanGetJw();
                        if (jp && jp.getQualityLevels) {
                            var ql = jp.getQualityLevels() || [];
                            for (var qi = 0; qi < ql.length; qi++) {
                                if (qRe.test(ql[qi].label || '')) { jp.setCurrentQuality(qi); return; }
                            }
                        }
                        var jwq = document.querySelectorAll('.jw-settings-submenu-quality .jw-settings-content-item, [id*="submenu-quality"] .jw-settings-content-item');
                        for (var qj = 0; qj < jwq.length; qj++) {
                            if (qRe.test(jwq[qj].innerText || jwq[qj].textContent || '')) { saveanJwPress(jwq[qj]); return; }
                        }
                        function trySet(doc) {
                            var items = doc.querySelectorAll('.art-quality-item, .vjs-menu-item, .jw-reset.jw-settings-submenu-button, .quality-item, [class*="quality"] li');
                            for(var i=0; i<items.length; i++) {
                                if((items[i].innerText || '').includes(q)) {
                                    items[i].click();
                                    return true;
                                }
                            }
                            return false;
                        }
                        if(!trySet(document)) {
                            var frames = document.querySelectorAll('iframe');
                            for(var j=0; j<frames.length; j++) {
                                try {
                                    var d = frames[j].contentDocument || frames[j].contentWindow.document;
                                    if(d && trySet(d)) return;
                                } catch(e) {}
                            }
                        }
                    })('$q');
                """.trimIndent()
                browserView.evaluateJavascript(js, null)
                resetControlsTimer()
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        val volumeBoostOptions = arrayOf("Audio: Normal", "Audio: Auto-Balance", "Boost: 200%", "Boost: 300%", "Boost: 400%")
        spinnerVolumeBoost.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, volumeBoostOptions)
        val savedMode = prefs.getInt("audioModeIndex", 0)
        if (savedMode in volumeBoostOptions.indices) {
            spinnerVolumeBoost.setSelection(savedMode, false)
        }
        spinnerVolumeBoost.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                if (prefs.getInt("audioModeIndex", 0) != pos) {
                    prefs.edit { putInt("audioModeIndex", pos) }
                }
                if (isUpdatingSpinners) return
                applyCurrentAudioMode()
                resetControlsTimer()
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        val vSpeeds = arrayOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        spinnerVideoSpeed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, vSpeeds.map { "${it}x" })
        spinnerVideoSpeed.setSelection(3)
        spinnerVideoSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                val speedJs = """
                    javascript:(function() {
                        var v = document.querySelector('video');
                        if (!v) {
                            var iframes = document.querySelectorAll('iframe');
                            for (var i = 0; i < iframes.length; i++) {
                                try {
                                    var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                                    if (doc) { var iv = doc.querySelector('video'); if (iv) { v = iv; break; } }
                                } catch(e) {}
                            }
                        }
                        if(v) v.playbackRate = ${vSpeeds[pos]};
                    })();
                """.trimIndent()
                browserView.evaluateJavascript(speedJs, null)
                resetControlsTimer()
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        nextEpisodeButton.setOnClickListener {
            // Restore hidden overlay first so the website can handle the click
            browserView.evaluateJavascript("""
                (function() {
                    var s = document.getElementById('savean-fullscreen-hide');
                    if (s) s.remove();
                    
                    function forceClick(el) {
                        if (!el) return;
                        try {
                            if (typeof el.click === 'function') {
                                el.click();
                            } else {
                                var opts = { bubbles: true, cancelable: true, view: window };
                                el.dispatchEvent(new MouseEvent('click', opts));
                            }
                        } catch(e) {}
                    }
                    
                    $jwHelpersJs
                    // REDESIGN: JW Player's own next button (next to the 10s skip buttons), or its playlist
                    var jpN = saveanGetJw();
                    try {
                        if (jpN && jpN.getPlaylist && jpN.getPlaylistIndex && jpN.getPlaylist().length > jpN.getPlaylistIndex() + 1) { jpN.next(); return; }
                    } catch(e) {}
                    var jwNext = document.querySelector('.jw-icon-next, .jw-controlbar [aria-label*="next" i], .jw-controlbar [aria-label*="Next"]');
                    if (jwNext) {
                        var urlBeforeNext = window.location.href;
                        saveanJwPress(jwNext, false);
                        setTimeout(function() { if (window.location.href === urlBeforeNext) { try { jwNext.click(); } catch(e) {} } }, 600);
                        return;
                    }
                    var nextBtn = document.querySelector('.art-control-next, .art-icon-next, .vjs-next-button, .jw-next, [title*="Next" i], [aria-label*="Next" i], [hint*="Next" i]');
                    if (nextBtn) {
                        forceClick(nextBtn.closest('.art-control-next') || nextBtn);
                        return;
                    }
                    
                    // REDESIGN fallback: any visible link/button that says 'next episode' or is marked as next
                    var nextGeneric = Array.prototype.slice.call(document.querySelectorAll('a, button, [role="button"], [data-action*="next" i], [class*="next-episode" i], [class*="nextEpisode"]')).filter(function(el) {
                        if (el.offsetParent === null) return false;
                        var t = (el.innerText || el.getAttribute('aria-label') || el.getAttribute('title') || '').toLowerCase();
                        var c = (el.className && el.className.toString ? el.className.toString() : '').toLowerCase();
                        return t.indexOf('next episode') !== -1 || t.indexOf('next ep') !== -1 || c.indexOf('next-episode') !== -1 || c.indexOf('nextepisode') !== -1 || (el.getAttribute('data-action') || '').toLowerCase().indexOf('next') !== -1;
                    })[0];
                    if (nextGeneric && document.querySelectorAll('.episodes-switcher').length < 2) { forceClick(nextGeneric); return; }
                    var switchers = document.querySelectorAll('.episodes-switcher');
                    if (switchers.length >= 2) {
                        var epSwitcher = switchers[1];
                        forceClick(epSwitcher);
                        setTimeout(function() {
                            var activeLi = document.querySelector('.episodes-switcher .episodes li.active');
                            if (activeLi && activeLi.nextElementSibling) {
                                forceClick(activeLi.nextElementSibling);
                            } else {
                                var items = document.querySelectorAll('.episodes-switcher .episodes li');
                                for (var i = 0; i < items.length; i++) {
                                    if (items[i].classList.contains('active') && i + 1 < items.length) {
                                        forceClick(items[i + 1]);
                                        break;
                                    }
                                }
                            }
                            forceClick(epSwitcher);
                        }, 120);
                    }
                })();
            """.trimIndent(), null)
        }

        val captionOptions = mutableListOf("CC: Off")
        val captionsAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, captionOptions)
        spinnerCaptions.adapter = captionsAdapter
        spinnerCaptions.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                if (isUpdatingSpinners) return
                val js = """
                    (function(index) {
                        var targetIndex = index > 0 ? index - 1 : -1;
                        $jwHelpersJs
                        // REDESIGN: JW Player first. Its list starts with "Off" at position 0.
                        var jp = saveanGetJw();
                        if (jp && jp.getCaptionsList) {
                            var cl = jp.getCaptionsList() || [];
                            if (cl.length > 1) {
                                if (index === 0) { jp.setCurrentCaptions(0); return; }
                                var enIdx = [];
                                for (var ci = 1; ci < cl.length; ci++) { if (saveanIsEnglish(cl[ci].label) || saveanIsEnglish(cl[ci].language)) enIdx.push(ci); }
                                if (targetIndex < enIdx.length) { jp.setCurrentCaptions(enIdx[targetIndex]); return; }
                            }
                        }
                        var jwItems = saveanJwCaptionItems();
                        if (jwItems.length > 1) {
                            if (index === 0) { saveanJwPress(jwItems[0]); return; }
                            var enEls = [];
                            for (var cj = 1; cj < jwItems.length; cj++) { if (saveanIsEnglish(jwItems[cj].innerText || jwItems[cj].textContent)) enEls.push(jwItems[cj]); }
                            if (targetIndex < enEls.length) { saveanJwPress(enEls[targetIndex]); return; }
                        }
                        
                        function trySetCaptions(doc) {
                            var v = doc.querySelector('video');
                            var success = false;
                            
                            // Nuclear hide for Off
                            var displays = doc.querySelectorAll('.vjs-text-track-display, .art-subtitle-display, .jw-captions, .jw-text-track-container');
                            for (var d = 0; d < displays.length; d++) {
                                if (index === 0) {
                                    displays[d].style.setProperty('display', 'none', 'important');
                                    displays[d].style.setProperty('opacity', '0', 'important');
                                    displays[d].style.setProperty('visibility', 'hidden', 'important');
                                    displays[d].innerHTML = ''; // Force clear text
                                } else {
                                    displays[d].style.removeProperty('display');
                                    displays[d].style.removeProperty('opacity');
                                    displays[d].style.removeProperty('visibility');
                                }
                            }
                            
                            // Try HTML5 TextTracks
                            if (v && v.textTracks) {
                                var tracks = v.textTracks;
                                var enTracks = [];
                                for (var i = 0; i < tracks.length; i++) {
                                    var lang = (tracks[i].language || '').toLowerCase();
                                    var label = (tracks[i].label || '').toLowerCase();
                                    if (lang.indexOf('en') === 0 || label.indexOf('english') !== -1 || label.indexOf('eng') !== -1) {
                                        enTracks.push(tracks[i]);
                                    }
                                    tracks[i].mode = 'disabled';
                                }
                                if (index > 0 && targetIndex < enTracks.length) {
                                    enTracks[targetIndex].mode = 'showing';
                                }
                                success = true;
                            }
                            
                            // Try simulating DOM clicks as a fallback for custom UI players
                            var menuItems = doc.querySelectorAll('.art-subtitle-item, .vjs-menu-item, .jw-reset.jw-settings-submenu-button, .subtitle-item, [class*="subtitle"] li, .art-setting-item, .vjs-menu-item-text, li, div[data-index]');
                            var enItems = [];
                            var offItem = null;
                            
                            for (var j = 0; j < menuItems.length; j++) {
                                var el = menuItems[j];
                                var txt = (el.innerText || el.textContent || '').toLowerCase().trim();
                                if (txt.includes('english') || txt.includes('eng')) {
                                    enItems.push(el);
                                } else if (txt === 'off' || txt === 'none' || txt.includes('disable') || txt === 'no subtitles' || txt === 'close subtitles') {
                                    offItem = el;
                                }
                            }
                            
                            // If we still can't find an explicit "Off", look for any element strictly named "Off"
                            if (index === 0 && !offItem) {
                                var allDivs = doc.querySelectorAll('div, span, li, a');
                                for (var m = 0; m < allDivs.length; m++) {
                                    var elTxt = (allDivs[m].innerText || '').toLowerCase().trim();
                                    if (elTxt === 'off') {
                                        // Ensure it's inside a subtitle or settings menu to avoid clicking random page elements
                                        if (allDivs[m].closest('.art-settings, .vjs-menu, .jw-settings-menu, .vjs-control-bar, .player-external-controls, .art-bottom')) {
                                            offItem = allDivs[m];
                                            break;
                                        }
                                    }
                                }
                            }
                            
                            // Specific fix for VideoJS CC button toggle
                            if (index === 0 && !offItem) {
                                var ccBtn = doc.querySelector('.vjs-subs-caps-button, .vjs-captions-button, .vjs-subtitles-button');
                                if (ccBtn && ccBtn.classList.contains('vjs-control-active')) {
                                    // Sometimes you just have to click the main CC button again to turn it off
                                    ccBtn.click();
                                    success = true;
                                }
                            }
                            
                            // LookMovie specific fallback for nested English lists
                            if (index > 0 && targetIndex < enItems.length) {
                                var target = enItems[targetIndex];
                                // If the item is collapsed (e.g. "English +"), try to expand it first
                                var txt = (target.innerText || '').toLowerCase();
                                if (txt.includes('+')) {
                                    target.click();
                                    // Give it a tiny moment to expand, then grab the newly visible children
                                    setTimeout(function() {
                                        trySetCaptions(doc); // Re-run the selection logic
                                    }, 100);
                                    return true;
                                }
                            }

                            if (index === 0 && offItem) {
                                // ArtPlayer nested menus sometimes require the parent to be open or explicitly clicked
                                offItem.click();
                                success = true;
                            } else if (index > 0 && targetIndex < enItems.length) {
                                enItems[targetIndex].click();
                                success = true;
                            }
                            
                            return success;
                        }
                        
                        if(!trySetCaptions(document)) {
                            var frames = document.querySelectorAll('iframe');
                            for(var k=0; k<frames.length; k++) {
                                try {
                                    var d = frames[k].contentDocument || frames[k].contentWindow.document;
                                    if(d && trySetCaptions(d)) return;
                                } catch(e) {}
                            }
                        }
                    })($pos);
                """.trimIndent()
                browserView.evaluateJavascript(js, null)
                resetControlsTimer()
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        btnExitFullscreen.setOnClickListener {
            if (controlsOverlay.isVisible) {
                controlsOverlay.isVisible = false
                controlsOverlay.removeCallbacks(controlsHideRunnable)
            }
            nativePlayerCallback?.onCustomViewHidden()
        }
    }

    private fun refreshCaptionTracks() {
        val js = """
            (function() {
                $jwHelpersJs
                // REDESIGN: count English tracks from JW Player first
                var jp = saveanGetJw();
                var jwCount = 0;
                if (jp && jp.getCaptionsList) {
                    var cl = jp.getCaptionsList() || [];
                    for (var ci = 1; ci < cl.length; ci++) { if (saveanIsEnglish(cl[ci].label) || saveanIsEnglish(cl[ci].language)) jwCount++; }
                }
                if (!jwCount) {
                    var jwItems = saveanJwCaptionItems();
                    for (var cj = 1; cj < jwItems.length; cj++) { if (saveanIsEnglish(jwItems[cj].innerText || jwItems[cj].textContent)) jwCount++; }
                }
                if (jwCount > 0) return jwCount;
                function tryGetTracks(doc) {
                    var v = doc.querySelector('video');
                    if (!v || !v.textTracks) return -1;
                    var tracks = v.textTracks;
                    var count = 0;
                    for (var i = 0; i < tracks.length; i++) {
                        var lang = (tracks[i].language || '').toLowerCase();
                        var label = (tracks[i].label || '').toLowerCase();
                        if (lang.indexOf('en') === 0 || label.indexOf('english') !== -1 || label.indexOf('eng') !== -1) {
                            count++;
                        }
                    }
                    if (count > 0) return count;
                    
                    // Fallback to searching the DOM for subtitle menu items
                    var menuItems = doc.querySelectorAll('.art-subtitle-item, .vjs-menu-item, .jw-reset.jw-settings-submenu-button, .subtitle-item, [class*="subtitle"] li');
                    var domCount = 0;
                    for (var j = 0; j < menuItems.length; j++) {
                        var txt = (menuItems[j].innerText || '').toLowerCase();
                        if (txt.includes('english') || txt.includes('eng')) {
                            domCount++;
                        }
                    }
                    return domCount > 0 ? domCount : -1;
                }
                
                var c = tryGetTracks(document);
                if (c > 0) return c;
                
                var frames = document.querySelectorAll('iframe');
                for(var k=0; k<frames.length; k++) {
                    try {
                        var d = frames[k].contentDocument || frames[k].contentWindow.document;
                        if(d) {
                            var fc = tryGetTracks(d);
                            if (fc > 0) return fc;
                        }
                    } catch(e) {}
                }
                return 0;
            })();
        """.trimIndent()
        
        browserView.evaluateJavascript(js) { result ->
            val count = result?.toIntOrNull() ?: 0
            if (count == lastCaptionCount) return@evaluateJavascript
            lastCaptionCount = count
            
            val options = mutableListOf("CC: Off")
            if (count > 0) {
                for (i in 1..count) {
                    options.add("English $i")
                }
            }
            
            runOnUiThread {
                val currentSelection = spinnerCaptions.selectedItemPosition
                val adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, options)
                spinnerCaptions.adapter = adapter
                if (currentSelection in 0 until options.size) {
                    spinnerCaptions.setSelection(currentSelection, false)
                }
            }
        }
    }

    private fun injectAutofillScript(view: WebView, manualUser: String? = null, manualPass: String? = null) {
        val credsSource = if (manualUser != null && manualPass != null) {
            "var creds = { user: '${manualUser.replace("'", "\\'")}', pass: '${manualPass.replace("'", "\\'")}' };"
        } else {
            """
                var credsStr = AndroidBridge.getCredentials();
                var allCredsStr = AndroidBridge.getAllCredentialsJson();
                var creds = (credsStr !== "null" && credsStr) ? JSON.parse(credsStr) : null;
                var allCreds = (allCredsStr && allCredsStr !== "{}") ? JSON.parse(allCredsStr) : null;
            """.trimIndent()
        }

        val js = """
            (function() {
                $credsSource
                
                if (typeof window.autofillIdx === 'undefined') window.autofillIdx = 0;

                var getFields = function() {
                    // Try to find the login form fields specifically
                    var user = document.querySelector('#login-form input[name*="email"], #loginform-email, input[name*="LoginForm[email]"], form input[autocomplete="username"], form input[autocomplete="email"], form input[name="email"], form input[name="username"]');
                    var pass = document.querySelector('#login-form input[name*="password"], #loginform-password, input[name*="LoginForm[password]"], form input[autocomplete="current-password"]');
                    
                    if (!user || !pass) {
                        var allPass = document.querySelectorAll('input[type="password"]');
                        for (var i = 0; i < allPass.length; i++) {
                            var p = allPass[i];
                            var f = p.closest('form');
                            if (f && f.id !== 'search-form' && f.className.indexOf('search') === -1) {
                                var u = f.querySelector('input[type="text"], input[type="email"]');
                                if (u && u.id !== 'search_input') { user = u; pass = p; break; }
                            }
                        }
                    }
                    return { user: user, pass: pass };
                };

                var fillAndSubmit = function(u, p) {
                    var f = getFields();
                    if (!f.pass) return false;
                    
                    if (f.user) {
                        f.user.value = u;
                        f.user.dispatchEvent(new Event('input', { bubbles: true }));
                        f.user.dispatchEvent(new Event('change', { bubbles: true }));
                    }
                    f.pass.value = p;
                    f.pass.dispatchEvent(new Event('input', { bubbles: true }));
                    f.pass.dispatchEvent(new Event('change', { bubbles: true }));
                    
                    // Auto-click the login button
                    var submitBtn = document.querySelector('#login-form button[type="submit"], button[name="login-button"], .redBtnSquare') || (f.pass.closest('form') ? f.pass.closest('form').querySelector('button[type="submit"], input[type="submit"], button:not([type="button"])') : null);
                    if (submitBtn) {
                        setTimeout(function() {
                            submitBtn.click();
                        }, 500);
                    } else {
                        var form = f.pass.closest('form');
                        if (form) setTimeout(function() { form.submit(); }, 500);
                    }
                    return true;
                };
                
                var cycleAutofill = function() {
                    var credsList = [];
                    if (creds) credsList.push(creds);
                    if (allCreds) {
                        for (var key in allCreds) {
                            try {
                                var c = JSON.parse(allCreds[key]);
                                if (c && c.user && c.pass) {
                                    if (!credsList.some(function(item){ return item.user === c.user; })) {
                                        credsList.push(c);
                                    }
                                }
                            } catch(e) {}
                        }
                    }

                    if (credsList.length === 0) return;
                    
                    var target = credsList[window.autofillIdx % credsList.length];
                    fillAndSubmit(target.user, target.pass);
                    window.autofillIdx++;
                };
                
                var injectWebButton = function() {
                    if (!/\/(account\/)?(login|signin|sign-in)\b/i.test(window.location.pathname)) return; // REDESIGN: was hardcoded to lookmovie2.to/account/login
                    
                    var f = getFields();
                    var userField = f.user;
                    if (userField && userField.id !== 'search_input' && !document.getElementById('web-autofill-btn')) {
                        var btn = document.createElement('button');
                        btn.id = 'web-autofill-btn';
                        btn.innerHTML = '🔑 FILL';
                        btn.type = 'button';
                        btn.style.cssText = 'margin-right: 15px; padding: 12px 20px; background-color: #009CFF; color: white; border: none; border-radius: 8px; cursor: pointer; font-weight: bold; font-size: 14px; z-index: 99999; min-width: 90px; box-shadow: 0 4px 8px rgba(0,0,0,0.5);';
                        
                        btn.onclick = function(e) {
                            e.preventDefault();
                            e.stopPropagation();
                            cycleAutofill();
                            return false;
                        };
                        
                        btn.onmouseover = function() { btn.style.backgroundColor = '#007acc'; };
                        btn.onmouseout = function() { btn.style.backgroundColor = '#009CFF'; };

                        var parent = userField.parentNode;
                        if (parent) {
                            parent.style.display = 'flex';
                            parent.style.flexDirection = 'row';
                            parent.style.alignItems = 'center';
                            parent.insertBefore(btn, userField);
                            userField.style.flex = '1';
                        }
                    }
                };
                
                if ('${manualUser ?: ""}' !== "") {
                    fillAndSubmit('${manualUser ?: ""}', '${manualPass ?: ""}');
                } else {
                    cycleAutofill();
                    injectWebButton();
                    setTimeout(injectWebButton, 1000);
                    setTimeout(injectWebButton, 3500);
                }
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    private fun resetControlsTimer() {
        controlsOverlay.isVisible = true
        fadeView(playerControlsContent, true)
        if (isVideoPaused) {
            fadeView(videoTitleContainer, true)
        }
        
        // Always force focus onto the Play/Pause button when controls appear
        // unless they are already actively interacting with another button (like the spinners)
        val focusedView = window.currentFocus
        if (focusedView == null || !controlsOverlay.hasFocus()) {
            btnPlayPause.requestFocus()
        }
        
        controlsOverlay.removeCallbacks(controlsHideRunnable)
        if (!isVideoPaused) {
            controlsOverlay.postDelayed(controlsHideRunnable, 5000)
        }
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            handledLongPress = true
            toggleScrollMode(!isScrollMode)
            return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSimulatingScroll) return super.dispatchGenericMotionEvent(event)

        if (event.source and InputDevice.SOURCE_CLASS_POINTER != 0) {
            when (event.action) {
                MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_MOVE -> {
                    val dx = event.getX(0) - cursorX
                    val dy = event.getY(0) - cursorY
                    moveCursor(dx, dy)
                    return true
                }
                MotionEvent.ACTION_SCROLL -> {
                    if (!isKeyboardVisible && !isOverlayOpen()) {
                        val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                        val hScroll = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                        if (vScroll != 0f) {
                            scrollAtCursor(-(vScroll * mouseSpeed * 4).toInt(), false)
                        }
                        if (hScroll != 0f) {
                            scrollAtCursor(-(hScroll * mouseSpeed * 4).toInt(), true)
                        }
                        return true
                    }
                }
            }
        } else if (event.source and InputDevice.SOURCE_CLASS_JOYSTICK != 0) {
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val y = event.getAxisValue(MotionEvent.AXIS_Y)
            if (abs(x) > 0.1f || abs(y) > 0.1f) {
                moveCursor(x * mouseSpeed, y * mouseSpeed)
                return true
            } else {
                isEdgeScrolling = false
                edgeScrollHandler.removeCallbacks(edgeScrollRunnable)
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!isTv) return super.dispatchKeyEvent(event)

        if (event.keyCode in listOf(
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                KeyEvent.KEYCODE_MEDIA_REWIND
            )) {

            if (event.action == KeyEvent.ACTION_DOWN) {
                val playPauseJs = """
                    javascript:(function() {
                        var v = document.querySelector('video');
                        if (!v) {
                            var iframes = document.querySelectorAll('iframe');
                            for (var i = 0; i < iframes.length; i++) {
                                try {
                                    var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                                    if (doc) { var iv = doc.querySelector('video'); if (iv) { v = iv; break; } }
                                } catch(e) {}
                            }
                        }
                        if (v) { if (v.paused) v.play(); else v.pause(); }
                    })();
                """.trimIndent()

                when (event.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        browserView.evaluateJavascript(playPauseJs, null)
                        if (structuralVideoView != null) resetControlsTimer()
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        triggerInstantSkipUI(configurableSkipSeconds)
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        browserView.evaluateJavascript("""
                            javascript:(function() {
                                var s = document.getElementById('savean-fullscreen-hide');
                                if (s) s.remove();
                                
                                function forceClick(el) {
                                    if (!el) return;
                                    try {
                                        if (typeof el.click === 'function') {
                                            el.click();
                                        } else {
                                            var opts = { bubbles: true, cancelable: true, view: window };
                                            el.dispatchEvent(new MouseEvent('click', opts));
                                        }
                                    } catch(e) {}
                                }
                                
                                $jwHelpersJs
                                // REDESIGN: JW Player's own next button (next to the 10s skip buttons), or its playlist
                                var jpN = saveanGetJw();
                                try {
                                    if (jpN && jpN.getPlaylist && jpN.getPlaylistIndex && jpN.getPlaylist().length > jpN.getPlaylistIndex() + 1) { jpN.next(); return; }
                                } catch(e) {}
                                var jwNext = document.querySelector('.jw-icon-next, .jw-controlbar [aria-label*="next" i], .jw-controlbar [aria-label*="Next"]');
                                if (jwNext) {
                                    var urlBeforeNext = window.location.href;
                                    saveanJwPress(jwNext, false);
                                    setTimeout(function() { if (window.location.href === urlBeforeNext) { try { jwNext.click(); } catch(e) {} } }, 600);
                                    return;
                                }
                                var nextBtn = document.querySelector('.art-control-next, .art-icon-next, .vjs-next-button, .jw-next, [title*="Next" i], [aria-label*="Next" i], [hint*="Next" i]');
                                if (nextBtn) {
                                    forceClick(nextBtn.closest('.art-control-next') || nextBtn);
                                    return;
                                }
                                
                                // REDESIGN fallback: any visible link/button that says 'next episode' or is marked as next
                                var nextGeneric = Array.prototype.slice.call(document.querySelectorAll('a, button, [role="button"], [data-action*="next" i], [class*="next-episode" i], [class*="nextEpisode"]')).filter(function(el) {
                                    if (el.offsetParent === null) return false;
                                    var t = (el.innerText || el.getAttribute('aria-label') || el.getAttribute('title') || '').toLowerCase();
                                    var c = (el.className && el.className.toString ? el.className.toString() : '').toLowerCase();
                                    return t.indexOf('next episode') !== -1 || t.indexOf('next ep') !== -1 || c.indexOf('next-episode') !== -1 || c.indexOf('nextepisode') !== -1 || (el.getAttribute('data-action') || '').toLowerCase().indexOf('next') !== -1;
                                })[0];
                                if (nextGeneric && document.querySelectorAll('.episodes-switcher').length < 2) { forceClick(nextGeneric); return; }
                                var switchers = document.querySelectorAll('.episodes-switcher');
                                if (switchers.length >= 2) {
                                    var epSwitcher = switchers[1];
                                    forceClick(epSwitcher);
                                    setTimeout(function() {
                                        var activeLi = document.querySelector('.episodes-switcher .episodes li.active');
                                        if (activeLi && activeLi.nextElementSibling) {
                                            forceClick(activeLi.nextElementSibling);
                                        } else {
                                            var items = document.querySelectorAll('.episodes-switcher .episodes li');
                                            for (var i = 0; i < items.length; i++) {
                                                if (items[i].classList.contains('active') && i + 1 < items.length) {
                                                    forceClick(items[i + 1]);
                                                    break;
                                                }
                                            }
                                        }
                                        forceClick(epSwitcher);
                                    }, 120);
                                }
                            })();
                        """.trimIndent(), null)
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        triggerInstantSkipUI(-configurableSkipSeconds)
                    }
                }
            }
            return true
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP) {
            btnHome.performClick()
            closeAllOverlays()
            return true
        }
        
        if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val currentHome = prefs.getString("homeUrl", "${getBaseDomain()}/account/watch-history?type=show") ?: "${getBaseDomain()}/account/watch-history?type=show"
                val cleanHome = currentHome.trimEnd('/')
                val baseDomain = getBaseDomain()
                
                val targetUrl = if (cleanHome == baseDomain || cleanHome == baseDomain.replace("https://www.", "https://")) {
                    "$baseDomain/account/watch-history?type=show"
                } else {
                    "$baseDomain/"
                }
                val toastMessage = if (targetUrl.contains("watch-history")) "Going to Watch History" else "Going to Home"

                if (event.repeatCount == 0) {
                    channelDownPressTime = SystemClock.uptimeMillis()
                    channelDownLongPressTriggered = false
                    browserView.postDelayed({
                        if (!channelDownLongPressTriggered && SystemClock.uptimeMillis() - channelDownPressTime >= 1200) {
                            channelDownLongPressTriggered = true
                            browserView.loadUrl(targetUrl)
                            closeAllOverlays()
                            android.widget.Toast.makeText(this@MainActivity, toastMessage, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }, 1500)
                } else if (!channelDownLongPressTriggered && SystemClock.uptimeMillis() - channelDownPressTime >= 1500) {
                    channelDownLongPressTriggered = true
                    browserView.loadUrl(targetUrl)
                    closeAllOverlays()
                    android.widget.Toast.makeText(this, toastMessage, android.widget.Toast.LENGTH_SHORT).show()
                }
                return true
            } else if (event.action == KeyEvent.ACTION_UP) {
                if (!channelDownLongPressTriggered) {
                    channelDownLongPressTriggered = true // Prevent delayed runnable from firing
                    btnRefresh.performClick()
                }
                return true
            }
        }

        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) {
            if (isKeyboardVisible) {
                if (urlInput.hasFocus()) {
                    urlInput.clearFocus()
                    browserView.requestFocus()
                }
                return super.dispatchKeyEvent(event)
            }
            if (isOverlayOpen()) { closeAllOverlays(); return true }
            if (structuralVideoView != null) {
                // Always exit fullscreen on back button
                nativePlayerCallback?.onCustomViewHidden()
                return true
            }

            if (browserView.canGoBack()) {
                browserView.goBack()
                return true
            } else if (tabList.size > 1) {
                closeTab(currentTabIdx)
                return true
            }

            return super.dispatchKeyEvent(event)
        }

        if (isKeyboardVisible) {
            // If keyboard is up, allow cursor movement/clicks but don't hide it
            if (event.keyCode != KeyEvent.KEYCODE_BACK && event.keyCode != KeyEvent.KEYCODE_DPAD_CENTER && event.keyCode != KeyEvent.KEYCODE_ENTER) {
                return super.dispatchKeyEvent(event)
            }
        }

        if (isOverlayOpen()) {
            mouseCursor.removeCallbacks(cursorHideRunnable)
            mouseCursor.isVisible = false
            return super.dispatchKeyEvent(event)
        }

        if (structuralVideoView != null) {
            mouseCursor.removeCallbacks(cursorHideRunnable)
            mouseCursor.isVisible = false

            val controlsActive = playerControlsContent.isVisible && playerControlsContent.alpha > 0.1f

            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!controlsActive) {
                            triggerInstantSkipUI(-configurableSkipSeconds)
                            return true
                        } else {
                            resetControlsTimer()
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!controlsActive) {
                            triggerInstantSkipUI(configurableSkipSeconds)
                            return true
                        } else {
                            resetControlsTimer()
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!controlsActive) {
                            resetControlsTimer()
                            controlsOverlay.post { btnPlayPause.requestFocus() }
                            return true
                        } else {
                            resetControlsTimer()
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!controlsActive) {
                            resetControlsTimer()
                            controlsOverlay.post { btnPlayPause.requestFocus() }
                            return true
                        } else {
                            resetControlsTimer()
                        }
                    }
                }
            } else if (event.action == KeyEvent.ACTION_UP) {
                if (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (!controlsActive) return true
                }
            }
            return if (controlsOverlay.isVisible && controlsActive) {
                super.dispatchKeyEvent(event)
            } else {
                true
            }
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) {
                pressedKeys.add(event.keyCode)
            }
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (isScrollMode) {
                        if (historyOverlay.isVisible) {
                            val scroll = historyOverlay.getChildAt(0) as? ScrollView
                            scroll?.scrollBy(0, -holdScrollSpeed)
                        } else {
                            scrollAtCursor(-holdScrollSpeed, false)
                        }
                    } else moveCursor(0f, -getDynamicSpeed(event))
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (isScrollMode) {
                        if (historyOverlay.isVisible) {
                            val scroll = historyOverlay.getChildAt(0) as? ScrollView
                            scroll?.scrollBy(0, holdScrollSpeed)
                        } else {
                            scrollAtCursor(holdScrollSpeed, false)
                        }
                    } else moveCursor(0f, getDynamicSpeed(event))
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (isScrollMode) scrollAtCursor(-holdScrollSpeed, true)
                    else moveCursor(-getDynamicSpeed(event), 0f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (isScrollMode) scrollAtCursor(holdScrollSpeed, true)
                    else moveCursor(getDynamicSpeed(event), 0f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    if (currentFocus is EditText && isKeyboardVisible) {
                        return super.dispatchKeyEvent(event)
                    }
                    if (event.repeatCount == 0) {
                        okDownTime = SystemClock.uptimeMillis()
                        updateCursorColor(Color.parseColor("#009CFF")) // Blue outline
                    } else if (SystemClock.uptimeMillis() - okDownTime > 400 && !isScrollMode) {
                        // Enter Scroll Mode after holding OK for > 400ms
                        toggleScrollMode(true) // Green outline
                    }
                    return true
                }
            }
        } else if (event.action == KeyEvent.ACTION_UP) {

            if (event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) {
                pressedKeys.remove(event.keyCode)
                if (pressedKeys.isEmpty()) {
                    isEdgeScrolling = false
                    edgeScrollHandler.removeCallbacks(edgeScrollRunnable)
                }
                return true
            }

            if (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) {
                val duration = SystemClock.uptimeMillis() - okDownTime
                if (duration <= 400) {
                    if (isScrollMode) {
                        // Quick tap while in scroll mode turns it off
                        toggleScrollMode(false)
                    } else {
                        updateCursorColor(Color.WHITE)
                        val now = SystemClock.uptimeMillis()
                        if (now - lastDpadCenterTime < 400) {
                            // Double tap fullscreen trigger
                            browserView.evaluateJavascript("""
                                (function(){
                                    var v = document.querySelector('video'); 
                                    if(v) { 
                                        var wrapper = document.querySelector('.plyr, .video-js, .jwplayer') || v.parentElement;
                                        if(wrapper && wrapper.requestFullscreen) wrapper.requestFullscreen(); 
                                        else if(wrapper && wrapper.webkitRequestFullscreen) wrapper.webkitRequestFullscreen(); 
                                        else if(v.requestFullscreen) v.requestFullscreen(); 
                                        else if(v.webkitRequestFullscreen) v.webkitRequestFullscreen(); 
                                    }
                                })();
                            """.trimIndent(), null)
                        } else {
                            clickAtCursor()
                        }
                        lastDpadCenterTime = now
                    }
                } else {
                    // Just activated scroll mode via long press. 
                    // Keep it green and active. 
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun updateCursorColor(color: Int) {
        val bg = mouseCursor.background as? GradientDrawable ?: return
        bg.setStroke(2.dpToPx(), color)
    }

    private fun toggleScrollMode(enable: Boolean) {
        isScrollMode = enable
        // Change cursor color to green when scroll mode is active
        updateCursorColor(if (enable) Color.GREEN else Color.WHITE)
        wakeUpCursor()
    }

    private fun moveCursor(dx: Float, dy: Float) {
        if (isScrollMode) return // Freeze cursor movement in scroll mode
        wakeUpCursor()

        val rootView = findViewById<View>(android.R.id.content)
        val maxX = rootView.width.toFloat()
        val maxY = rootView.height.toFloat()

        if (maxX > 0f && maxY > 0f) {
            cursorX = (cursorX + dx).coerceIn(0f, maxX)
            cursorY = (cursorY + dy).coerceIn(0f, maxY)

            mouseCursor.x = cursorX - (mouseCursor.width / 2f)
            mouseCursor.y = cursorY - (mouseCursor.height / 2f)
        }

        if (controlsOverlay.isVisible) {
            val rect = android.graphics.Rect()
            val loc = IntArray(2)
            val videoControls = listOf(btnRewind, btnPlayPause, btnFastForward, nextEpisodeButton, btnExitFullscreen, spinnerVideoQuality, spinnerVolumeBoost, spinnerCaptions, spinnerVideoSpeed)

            for (v in videoControls) {
                v.getLocationOnScreen(loc)
                rect.set(loc[0], loc[1], loc[0] + v.width, loc[1] + v.height)

                if (rect.contains(cursorX.toInt(), cursorY.toInt())) {
                    resetControlsTimer() // Keep controls visible while moving mouse over them
                    if (v.scaleX == 1.0f) {
                        v.animate().scaleX(1.02f).scaleY(1.02f).translationZ(30f).setDuration(150).start()
                        if (v is Button) v.backgroundTintList = ColorStateList.valueOf("#E50914".toColorInt())
                    }
                } else {
                    if (v.scaleX > 1.0f) {
                        v.animate().scaleX(1.0f).scaleY(1.0f).translationZ(0f).setDuration(150).start()
                        if (v is Button) v.backgroundTintList = ColorStateList.valueOf("#444444".toColorInt())
                    }
                }
            }
        }

        if (skipHUD.isVisible || videoTitleContainer.alpha > 0f) {
            if (!isVideoPaused) {
                controlsOverlay.removeCallbacks(controlsHideRunnable)
                controlsOverlay.postDelayed(controlsHideRunnable, 5000)
            }
        }

        if (!isOverlayOpen() && topBar.isVisible) {
            val rect = android.graphics.Rect()
            val loc = IntArray(2)
            val topBarControls = listOf(
                btnSettings, btnBack, btnForward,
                btnRefresh, btnHome, btnShowBookmarks, btnShowPasswords
            )

            for (v in topBarControls) {
                if (!v.isShown || v.id == R.id.urlInput) continue

                v.getLocationOnScreen(loc)
                rect.set(loc[0], loc[1], loc[0] + v.width, loc[1] + v.height)

                if (rect.contains(cursorX.toInt(), cursorY.toInt())) {
                    if (v.scaleX == 1.0f && !v.hasFocus()) {
                        v.animate().scaleX(1.12f).scaleY(1.12f).translationZ(30f).setDuration(150).start()
                    }
                } else {
                    if (v.scaleX > 1.0f && !v.hasFocus()) {
                        v.animate().scaleX(1.0f).scaleY(1.0f).translationZ(0f).setDuration(150).start()
                    }
                }
            }
        }

        if (cursorY <= topBar.height.toFloat() && dy < 0f) {
            edgeScrollAmount = -edgeScrollSpeed
            if (!isEdgeScrolling) {
                isEdgeScrolling = true
                edgeScrollHandler.post(edgeScrollRunnable)
            }
        } else if (cursorY >= maxY && dy > 0f) {
            edgeScrollAmount = edgeScrollSpeed
            if (!isEdgeScrolling) {
                isEdgeScrolling = true
                edgeScrollHandler.post(edgeScrollRunnable)
            }
        } else {
            // Stop scrolling if we are not actively pushing against an edge in the correct direction
            isEdgeScrolling = false
            edgeScrollHandler.removeCallbacks(edgeScrollRunnable)
        }
    }

    private fun scrollAtCursor(delta: Int, horizontal: Boolean = false) {
        val targetView = structuralVideoView ?: browserView
        val loc = IntArray(2)
        targetView.getLocationInWindow(loc)
        // Inset coordinates to ensure they hit the web content area reliably
        val relX = (cursorX - loc[0]).coerceIn(20f, targetView.width.toFloat() - 20f)
        val relY = (cursorY - loc[1]).coerceIn(20f, targetView.height.toFloat() - 20f)

        val eventTime = SystemClock.uptimeMillis()
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0 })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            x = relX
            y = relY
            val tickAmount = (delta.toFloat() / 50f) * -1f
            if (horizontal) {
                setAxisValue(MotionEvent.AXIS_HSCROLL, tickAmount)
            } else {
                setAxisValue(MotionEvent.AXIS_VSCROLL, tickAmount)
            }
        })

        val event = MotionEvent.obtain(
            eventTime, eventTime, MotionEvent.ACTION_SCROLL, 1, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_CLASS_POINTER, 0
        )

        isSimulatingScroll = true
        if (historyOverlay.isVisible) {
            historyOverlay.getChildAt(0)?.dispatchGenericMotionEvent(event)
        } else {
            targetView.dispatchGenericMotionEvent(event)
        }
        isSimulatingScroll = false
        event.recycle()

        // In-page deep scrolling fallback for overflow elements and menus
        if (!historyOverlay.isVisible) {
            val js = """
                (function() {
                    var x = ($cursorX / ${browserView.width.coerceAtLeast(1)}) * window.innerWidth;
                    var y = ($cursorY / ${browserView.height.coerceAtLeast(1)}) * window.innerHeight;
                    var el = document.elementFromPoint(x, y);
                    while(el && el !== document.body && el !== document.documentElement) {
                        var style = window.getComputedStyle(el);
                        var overflow = "${if (horizontal) "overflowX" else "overflowY"}";
                        if (style[overflow] === 'auto' || style[overflow] === 'scroll' || style[overflow] === 'overlay' ||
                            el.classList.contains('seasons') || el.classList.contains('episodes') || 
                            el.classList.contains('dropdown-menu') || el.classList.contains('vjs-menu-content')) {
                            if (${if (horizontal) "el.scrollWidth > el.clientWidth" else "el.scrollHeight > el.clientHeight"}) {
                                ${if (horizontal) "el.scrollLeft += $delta;" else "el.scrollTop += $delta;"}
                                return;
                            }
                        }
                        el = el.parentElement;
                    }
                })();
            """.trimIndent()
            browserView.evaluateJavascript(js, null)
        }
    }

    private fun clickAtCursor() {
        wakeUpCursor()

        val physicalX = cursorX
        val physicalY = cursorY

        val views = listOf(
            btnSettings, btnBack, btnForward, btnRefresh, btnHome, urlInput, btnShowBookmarks, btnShowPasswords, tabsContainer
        )
        val viewLoc = IntArray(2)
        
        var clickedView: View? = null
        for (v in views) {
            if (!v.isShown) continue
            v.getLocationInWindow(viewLoc)
            val rect = android.graphics.Rect(viewLoc[0], viewLoc[1], viewLoc[0]+v.width, viewLoc[1]+v.height)
            if (rect.contains(physicalX.toInt(), physicalY.toInt())) {
                clickedView = v
                break
            }
        }

        // Handle URL focus clearing if we clicked outside of it
        if (clickedView != urlInput && urlInput.hasFocus()) {
            urlInput.handler?.removeCallbacksAndMessages(null) // Cancel pending keyboard shows
            urlInput.clearFocus()
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(urlInput.windowToken, 0)
            
            // Force focus away to a non-text container
            val target = structuralVideoView ?: browserView
            target.isFocusable = true
            target.isFocusableInTouchMode = true
            target.requestFocus()
        }

        if (clickedView != null) {
            val v = clickedView
            if (v == tabsContainer) {
                for (i in 0 until tabsContainer.childCount) {
                    val child = tabsContainer.getChildAt(i)
                    child.getLocationInWindow(viewLoc)
                    if (android.graphics.Rect(viewLoc[0], viewLoc[1], viewLoc[0]+child.width, viewLoc[1]+child.height).contains(physicalX.toInt(), physicalY.toInt())) {
                        if (child is LinearLayout) {
                            for (j in 0 until child.childCount) {
                                val inner = child.getChildAt(j)
                                inner.getLocationInWindow(viewLoc)
                                if (android.graphics.Rect(viewLoc[0], viewLoc[1], viewLoc[0]+inner.width, viewLoc[1]+inner.height).contains(physicalX.toInt(), physicalY.toInt())) {
                                    inner.performClick(); return
                                }
                            }
                            child.performClick()
                        } else { child.performClick() }
                        return
                    }
                }
            } else {
                if (v is EditText) {
                    v.requestFocus()
                    v.requestFocusFromTouch()
                    if (v == urlInput) {
                        urlInput.postDelayed({
                            urlInput.requestFocus()
                            urlInput.requestFocusFromTouch()
                            urlInput.selectAll()
                            showKeyboard(urlInput)
                        }, 100)
                    } else {
                        showKeyboard(v)
                    }
                } else {
                    v.performClick()
                }
            }
            return
        }

        val targetView = structuralVideoView ?: browserView
        targetView.getLocationInWindow(viewLoc)
        val targetX = physicalX - viewLoc[0]
        val targetY = physicalY - viewLoc[1]

        if (targetX >= 0 && targetY >= 0 && targetX <= targetView.width && targetY <= targetView.height && targetView.width > 0 && targetView.height > 0) {
            val downTime = SystemClock.uptimeMillis()
            val eventTime = SystemClock.uptimeMillis()

            val downEvent = MotionEvent.obtain(downTime, eventTime, MotionEvent.ACTION_DOWN, targetX, targetY, 0)
            val upEvent = MotionEvent.obtain(downTime, eventTime + 15, MotionEvent.ACTION_UP, targetX, targetY, 0)

            targetView.dispatchTouchEvent(downEvent)
            targetView.dispatchTouchEvent(upEvent)

            downEvent.recycle()
            upEvent.recycle()

            if (targetView == browserView) {
                val js = """
                    (function() {
                        var vw = window.visualViewport ? window.visualViewport.width : window.innerWidth;
                        var vh = window.visualViewport ? window.visualViewport.height : window.innerHeight;
                        var x = ($targetX / ${browserView.width}) * vw;
                        var y = ($targetY / ${browserView.height}) * vh;
                        var el = document.elementFromPoint(x, y);
                        if(el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.contentEditable === 'true')) { 
                            el.focus(); 
                            return true;
                        }
                        return false;
                    })();
                """.trimIndent()
                browserView.evaluateJavascript(js) { isInput ->
                    if (isInput == "true" && !isKeyboardVisible) {
                        runOnUiThread {
                            showKeyboard(browserView)
                        }
                    }
                }
            }
        }
    }

    private fun showKeyboard(view: View) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.windowInsetsController?.show(WindowInsets.Type.ime())
        } else {
            @Suppress("DEPRECATION")
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard(view: View) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.windowInsetsController?.hide(WindowInsets.Type.ime())
        } else {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun saveBrowserHistory(url: String, title: String) {
        if (url.isEmpty() || url.startsWith("chrome://")) return
        val historyStr = prefs.getString("BrowserHistoryList", "[]") ?: "[]"
        val arr = try { JSONArray(historyStr) } catch (_: Exception) { JSONArray() }
        val newArr = JSONArray()

        val obj = JSONObject().apply {
            put("url", url)
            put("title", title.ifEmpty { url })
            put("time", System.currentTimeMillis())
        }
        newArr.put(obj)

        for (i in 0 until arr.length()) {
            val existing = arr.optJSONObject(i) ?: continue
            if (existing.optString("url") != url && newArr.length() < 100) {
                newArr.put(existing)
            }
        }
        prefs.edit { putString("BrowserHistoryList", newArr.toString()) }
    }

    private fun loadBrowserHistoryList() {
        updateHistoryTitle(historyOverlay, "Browser History")
        historyListContainer.removeAllViews()
        val historyStr = prefs.getString("BrowserHistoryList", "[]") ?: "[]"
        val arr = try {
            JSONArray(historyStr)
        } catch (_: Exception) {
            JSONArray()
        }

        if (arr.length() == 0) {
            btnCloseHistory.nextFocusDownId = btnCloseHistory.id
            historyListContainer.addView(TextView(this).apply {
                text = "Browser History is empty."
                setTextColor(Color.GRAY)
                gravity = android.view.Gravity.CENTER
                setPadding(0, 48.dpToPx(), 0, 0)
                textSize = 18f
            })
            btnCloseHistory.requestFocus()
        } else {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val url = item.optString("url")
                val title = item.optString("title", url)

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#1E1E1E"))
                        cornerRadius = 16f
                        setStroke(2, Color.parseColor("#333333"))
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = 12.dpToPx()
                        leftMargin = 16.dpToPx()
                        rightMargin = 16.dpToPx()
                    }
                    setPadding(16.dpToPx(), 16.dpToPx(), 16.dpToPx(), 16.dpToPx())
                    isFocusable = true
                    isClickable = true
                    setOnClickListener {
                        browserView.loadUrl(url)
                        closeAllOverlays()
                    }
                    setOnFocusChangeListener { _, has ->
                        background = GradientDrawable().apply {
                            setColor(if (has) Color.parseColor("#2A2A2A") else Color.parseColor("#1E1E1E"))
                            cornerRadius = 16f
                            setStroke(4, if (has) Color.parseColor("#009CFF") else Color.parseColor("#333333"))
                        }
                        animate().scaleX(if(has) 1.02f else 1f).scaleY(if(has) 1.02f else 1f).setDuration(100).start()
                        translationZ = if(has) 10f else 0f
                    }
                }

                val textContainer = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = 16.dpToPx()
                    }
                }

                val titleText = TextView(this).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = 4.dpToPx()
                    }
                }
                textContainer.addView(titleText)

                val urlText = TextView(this).apply {
                    text = url
                    setTextColor(Color.parseColor("#AAAAAA"))
                    textSize = 12f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
                textContainer.addView(urlText)

                val deleteBtn = Button(this).apply {
                    text = "✕"
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    backgroundTintList = ColorStateList.valueOf(Color.parseColor("#8B0000"))
                    layoutParams = LinearLayout.LayoutParams(42.dpToPx(), 42.dpToPx()).apply {
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }
                    setOnClickListener {
                        val currentArr = JSONArray(prefs.getString("BrowserHistoryList", "[]"))
                        val updatedArr = JSONArray()
                        for (j in 0 until currentArr.length()) {
                            val obj = currentArr.optJSONObject(j) ?: continue
                            if (obj.optString("url") != url) {
                                updatedArr.put(obj)
                            }
                        }
                        prefs.edit { putString("BrowserHistoryList", updatedArr.toString()) }
                        loadBrowserHistoryList()
                        Toast.makeText(this@MainActivity, "History Item Removed", Toast.LENGTH_SHORT).show()
                    }
                }
                applyTVFocusBehavior(deleteBtn)

                card.addView(textContainer)
                card.addView(deleteBtn)

                historyListContainer.addView(card)
            }
        }
    }

    private fun fadeView(view: View, show: Boolean) {
        view.animate().cancel()
        if (show) {
            if (view == skipHUD) {
                browserView.evaluateJavascript("window._is_skipping = true;", null)
            }
            if (view == skipHUD || view == videoTitleContainer) {
                timeUpdateHandler.removeCallbacks(timeUpdateRunnable)
                timeUpdateHandler.post(timeUpdateRunnable)
            }
            if (view.visibility != View.VISIBLE) {
                view.alpha = 0f
                view.visibility = View.VISIBLE
            }
            view.animate()
                .alpha(1f)
                .setDuration(600)
                .withEndAction(null)
                .setListener(null)
                .start()
        } else {
            if (view == skipHUD) {
                browserView.evaluateJavascript("window._is_skipping = false;", null)
            }
            view.animate()
                .alpha(0f)
                .setDuration(600)
                .withEndAction {
                    view.visibility = View.GONE
                }
                .start()
        }
    }

    private fun formatTime(seconds: Double): String {
        val s = seconds.toInt()
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        } else {
            String.format(Locale.US, "%02d:%02d", m, sec)
        }
    }

    private fun triggerInstantSkipUI(seconds: Int, fromControls: Boolean = false) {
        val js = """
            (function() {
                var v = document.querySelector('video');
                if (!v) {
                    var iframes = document.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        try {
                            var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                            if (doc) { var iv = doc.querySelector('video'); if (iv) { v = iv; break; } }
                        } catch(e) {}
                    }
                }
                if(v) {
                    v.currentTime += $seconds;
                    return JSON.stringify({
                        current: v.currentTime,
                        duration: v.duration
                    });
                }
                return null;
            })();
        """.trimIndent()
        
        browserView.evaluateJavascript(js) { result ->
            if (result != null && result != "null") {
                try {
                    val data = JSONObject(result.removeSurrounding("\"").replace("\\", ""))
                    val current = data.optDouble("current", 0.0)
                    val duration = data.optDouble("duration", 0.0)
                    
                    runOnUiThread {
                        val currentStr = formatTime(current)
                        val durationStr = formatTime(duration)
                        tvCurrentTime.text = currentStr
                        tvTotalTime.text = durationStr
                        
                        if (duration > 0) {
                            tvTopRightTime.text = "$currentStr / $durationStr"
                            tvTopRightTime.isVisible = true
                            pbVideoProgress.max = duration.toInt()
                            pbVideoProgress.progress = current.toInt()
                            pbVideoProgress.isVisible = true
                        } else {
                            pbVideoProgress.isVisible = false
                            tvTopRightTime.isVisible = false
                        }
                        
                        if (fromControls) {
                            // The user is actively clicking the fast forward/rewind buttons inside the open controls.
                            // Simply reset the sleep timer so the controls stay awake.
                            resetControlsTimer()
                        } else {
                            // The user is using the D-PAD outside of the controls, so show the quick HUD layout
                            controlsOverlay.isVisible = true
                            fadeView(playerControlsContent, false)
                            fadeView(skipHUD, true)
                            fadeView(videoTitleContainer, false)
                            
                            controlsOverlay.removeCallbacks(controlsHideRunnable)
                            if (!isVideoPaused) {
                                controlsOverlay.postDelayed(controlsHideRunnable, 5000)
                            }
                        }
                        
                        // Force a fresh time update cycle immediately
                        timeUpdateHandler.removeCallbacks(timeUpdateRunnable)
                        timeUpdateHandler.post(timeUpdateRunnable)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun setupMouseSettings() {
        val speeds = arrayOf(5, 10, 15, 20, 25, 30, 32)
        val maxSpeeds = arrayOf(20, 32, 40, 50, 60, 80, 100)

        spinnerMouseSpeed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, speeds.map { "$it px" })
        mouseSpeed = prefs.getInt("mouseSpeed", 20).coerceAtMost(32)
        spinnerMouseSpeed.setSelection(speeds.indexOf(mouseSpeed).coerceAtLeast(0))
        spinnerMouseSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                mouseSpeed = speeds[pos]
                prefs.edit { putInt("mouseSpeed", mouseSpeed) }
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        spinnerMaxMouseSpeed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, maxSpeeds.map { "$it px" })
        maxMouseSpeed = prefs.getInt("maxMouseSpeed", 32)
        spinnerMaxMouseSpeed.setSelection(maxSpeeds.indexOf(maxMouseSpeed).coerceAtLeast(0))
        spinnerMaxMouseSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                maxMouseSpeed = maxSpeeds[pos]
                prefs.edit { putInt("maxMouseSpeed", maxMouseSpeed) }
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        val scrollSpeeds = arrayOf(5, 10, 15, 20, 25, 30, 40, 50, 60, 80, 100)
        spinnerEdgeScrollSpeed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, scrollSpeeds.map { "$it px" })
        edgeScrollSpeed = prefs.getInt("edgeScrollSpeed", 10)
        spinnerEdgeScrollSpeed.setSelection(scrollSpeeds.indexOf(edgeScrollSpeed).coerceAtLeast(0))
        spinnerEdgeScrollSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                edgeScrollSpeed = scrollSpeeds[pos]
                prefs.edit { putInt("edgeScrollSpeed", edgeScrollSpeed) }
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        spinnerHoldScrollSpeed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, scrollSpeeds.map { "$it px" })
        holdScrollSpeed = prefs.getInt("holdScrollSpeed", 30)
        spinnerHoldScrollSpeed.setSelection(scrollSpeeds.indexOf(holdScrollSpeed).coerceAtLeast(0))
        spinnerHoldScrollSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                holdScrollSpeed = scrollSpeeds[pos]
                prefs.edit { putInt("holdScrollSpeed", holdScrollSpeed) }
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }
    }

    private fun getDynamicSpeed(event: KeyEvent): Float {
        if (event.repeatCount == 0) return mouseSpeed.toFloat()
        val acceleration = (event.repeatCount * 1.5f)
        return (mouseSpeed.toFloat() + acceleration).coerceAtMost(maxMouseSpeed.toFloat())
    }

    inner class FullscreenBridge {
        @Suppress("unused")
        @JavascriptInterface
        fun forceFullscreen() {
            runOnUiThread {
                if (structuralVideoView != null) return@runOnUiThread

                val tapX = browserView.width / 2f
                val tapY = browserView.height / 2f
                val downTime = SystemClock.uptimeMillis()
                val eventTime = SystemClock.uptimeMillis()

                val downEvent = MotionEvent.obtain(downTime, eventTime, MotionEvent.ACTION_DOWN, tapX, tapY, 0)
                val upEvent = MotionEvent.obtain(downTime, eventTime + 15, MotionEvent.ACTION_UP, tapX, tapY, 0)

                browserView.dispatchTouchEvent(downEvent)
                browserView.dispatchTouchEvent(upEvent)

                downEvent.recycle()
                upEvent.recycle()

                browserView.evaluateJavascript("""
                    (function(){
                        var v = document.querySelector('video');
                        if (v) {
                            var wrapper = document.querySelector('.plyr, .video-js, .jwplayer') || v.parentElement;
                            if (wrapper && wrapper.requestFullscreen) { wrapper.requestFullscreen(); }
                            else if (wrapper && wrapper.webkitRequestFullscreen) { wrapper.webkitRequestFullscreen(); }
                            else if (v.requestFullscreen) { v.requestFullscreen(); }
                            else if (v.webkitRequestFullscreen) { v.webkitRequestFullscreen(); }
                        }
                    })();
                """.trimIndent(), null)
            }
        }

        @Suppress("unused")
        @JavascriptInterface
        fun showKeyboard() {
            runOnUiThread {
                this@MainActivity.showKeyboard(browserView)
            }
        }

        @Suppress("unused")
        @JavascriptInterface
        fun exitFullscreen() {
            runOnUiThread {
                if (structuralVideoView != null) {
                    nativePlayerCallback?.onCustomViewHidden()
                }
            }
        }

        @Suppress("unused")
        @JavascriptInterface
        fun onStateChanged(paused: Boolean) {
            runOnUiThread {
                videoLoadingSpinner.isVisible = false
                isVideoPaused = paused
                
                if (paused) {
                    btnPlayPause.setImageResource(R.drawable.ic_play)
                } else {
                    btnPlayPause.setImageResource(R.drawable.ic_pause)
                }
                
                if (!paused) {
                    // RESUMED
                    // If they were already hidden, ensure they stay hidden during initial play
                    if (playerControlsContent.alpha < 0.1f) {
                        playerControlsContent.visibility = View.INVISIBLE
                        playerControlsContent.alpha = 0f
                    }
                    
                    controlsOverlay.removeCallbacks(controlsHideRunnable)
                    controlsOverlay.postDelayed(controlsHideRunnable, 5000)
                    refreshCaptionTracks()
                } else {
                    // PAUSED
                    controlsOverlay.removeCallbacks(controlsHideRunnable)
                    
                    if (structuralVideoView != null) {
                        controlsOverlay.isVisible = true
                        fadeView(videoTitleContainer, true)
                        fadeView(playerControlsContent, true)
                        fadeView(skipHUD, false) // Ensure time display hides when paused
                        controlsOverlay.post { btnPlayPause.requestFocus() }
                        refreshCaptionTracks()
                    }
                }
            }
        }

        @Suppress("unused")
        @JavascriptInterface
        fun updateTitle(title: String) {
            runOnUiThread {
                videoLoadingSpinner.isVisible = false
                if (title.isNotEmpty() && title != "null" && title != "Just a moment...") {
                    tvVideoTitle.text = title
                    
                    if (structuralVideoView != null) {
                        applyCurrentAudioMode()
                        controlsOverlay.isVisible = true
                        fadeView(videoTitleContainer, true)
                        
                        // Ensure playback buttons stay hidden on initial load
                        // They will ONLY show if the user presses OK (triggering resetControlsTimer)
                        if (playerControlsContent.alpha < 0.5f) {
                            playerControlsContent.alpha = 0f
                            playerControlsContent.visibility = View.INVISIBLE
                        }
                        
                        // Give the video container focus initially so the remote knows where to send clicks
                        if (playerControlsContent.visibility != View.VISIBLE) {
                            videoContainer.requestFocus()
                        }
                        
                        controlsOverlay.removeCallbacks(controlsHideRunnable)
                        if (!isVideoPaused) {
                            controlsOverlay.postDelayed(controlsHideRunnable, 5000)
                        }
                        refreshCaptionTracks()
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createWebView(): WebView {
        val wv = WebView(this)
        // Register before the first navigation so every tab starts with the TV layout.
        if (androidx.webkit.WebViewFeature.isFeatureSupported(
                androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT
            )
        ) {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                wv,
                """
                (() => {
                    if (window !== window.top) return;
                    const viewport = 'width=1440, initial-scale=1.0';
                    let watchedHead;
                    function applyViewport() {
                        const head = document.head;
                        if (!head) return;
                        if (head !== watchedHead) {
                            observer.disconnect();
                            observer.observe(document.documentElement, { childList: true });
                            observer.observe(head, {
                                childList: true, subtree: true, attributes: true,
                                attributeFilter: ['content', 'name']
                            });
                            watchedHead = head;
                        }
                        let tags = head.querySelectorAll('meta[name="viewport" i]');
                        if (!tags.length) {
                            const tag = document.createElement('meta');
                            tag.name = 'viewport';
                            tag.content = viewport;
                            head.appendChild(tag);
                            return;
                        }
                        for (const tag of tags) {
                            if (tag.content !== viewport) tag.content = viewport;
                        }
                    }
                    const observer = new MutationObserver(applyViewport);
                    observer.observe(document, {childList: true, subtree: true});
                    applyViewport();
                })();
                """.trimIndent(),
                setOf("*")
            )
        }
        wv.id = R.id.tvWebView
        wv.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        wv.setBackgroundColor(Color.BLACK)
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(false)
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
            saveFormData = false
            savePassword = false
            allowFileAccess = true
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

        wv.setInitialScale(75)
        
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        wv.setDownloadListener { _, _, _, _, _ ->
            wv.post {
                android.widget.Toast.makeText(
                    wv.context,
                    "File downloads are not supported on this TV browser.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

        wv.webViewClient = object : TvWebClient(::getBaseDomain, { newUrl ->
            if (wv == browserView) urlInput.setText(newUrl)
            updateTabsUI()
        }) {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.contains("/account/premium", ignoreCase = true) && url.startsWith(getBaseDomain())) {
                    val home = prefs.getString("homeUrl", "${getBaseDomain()}/account/watch-history?type=show") ?: "${getBaseDomain()}/account/watch-history?type=show"
                    closeAllOverlays()
                    view.loadUrl(home)
                    return true
                }
                return super.shouldOverrideUrlLoading(view, request)
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                if (url.contains("/account/premium", ignoreCase = true) && url.startsWith(getBaseDomain())) {
                    val home = prefs.getString("homeUrl", "${getBaseDomain()}/account/watch-history?type=show") ?: "${getBaseDomain()}/account/watch-history?type=show"
                    closeAllOverlays()
                    view.loadUrl(home)
                    return true
                }
                return super.shouldOverrideUrlLoading(view, url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                
                if (view == browserView) {
                    // Force exit fullscreen if we're in it
                    if (structuralVideoView != null) {
                        nativePlayerCallback?.onCustomViewHidden()
                    }
                    
                    // Immediately hide any video-related overlays and clear title
                    controlsOverlay.isVisible = false
                    controlsOverlay.removeCallbacks(controlsHideRunnable)
                    playerControlsContent.alpha = 0f
                    skipHUD.alpha = 0f
                    videoTitleContainer.alpha = 0f
                    tvVideoTitle.text = ""
                    // removed hideTitleRunnable reference

                    // If navigating away from the login page, ensure passwords overlay is closed
                    if (url != null && !url.contains("account/login", ignoreCase = true)) {
                        if (passwordManagerOverlay.isVisible) {
                            closeAllOverlays()
                        }
                    }

                    // Ensure any leftovers from stealth/hiding are removed
                    view.evaluateJavascript("""
                        (function() {
                            var s = document.getElementById('savean-fullscreen-hide');
                            if (s) s.remove();
                        })();
                    """.trimIndent(), null)
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                val domain = getBaseDomain()
                if (url.contains("/account/premium", ignoreCase = true) && url.startsWith(domain)) {
                    val home = prefs.getString("homeUrl", "$domain/account/watch-history?type=show") ?: "$domain/account/watch-history?type=show"
                    closeAllOverlays()
                    view.loadUrl(home)
                    return
                }
                
                // If we land on the actual home page, make sure overlays close
                val homeUrl = prefs.getString("homeUrl", "$domain/account/watch-history?type=show") ?: "$domain/account/watch-history?type=show"
                val cleanHomeUrl = homeUrl.trimEnd('/')
                val cleanCurrent = url.trimEnd('/')
                if (cleanCurrent == cleanHomeUrl || url.contains("/watch-history", ignoreCase = true) || cleanCurrent == domain || cleanCurrent == domain.replace("https://www.", "https://")) {
                    closeAllOverlays()
                }
                
                super.onPageFinished(view, url)

                // Reset video state when a new page loads
                if (view == browserView) {
                    controlsOverlay.isVisible = false
                    controlsOverlay.removeCallbacks(controlsHideRunnable)
                    playerControlsContent.alpha = 0f
                    skipHUD.alpha = 0f
                    videoTitleContainer.alpha = 0f
                    tvVideoTitle.text = ""
                    // removed hideTitleRunnable reference
                    isVideoPaused = false
                }

                // If we land on the actual home page or navigate away, make sure overlays close
                if (cleanCurrent == cleanHomeUrl || cleanCurrent == domain || cleanCurrent == domain.replace("https://www.", "https://") || url.contains("/watch-history", ignoreCase = true) || url.contains("/shows", ignoreCase = true) || url.contains("/movies", ignoreCase = true)) {
                    closeAllOverlays()
                    // Re-try closing after a short delay in case of SPA weirdness
                    view.postDelayed({ closeAllOverlays() }, 500)
                    view.postDelayed({ closeAllOverlays() }, 1500)
                }

                saveBrowserHistory(url, view.title ?: "")
                injectAutofillScript(view)

                if (url.contains("/account/login", ignoreCase = true) && url.startsWith(domain)) {
                    // Make sure we are still on the login page before opening the passwords overlay
                    btnShowPasswords.postDelayed({
                        if (browserView.url?.contains("/account/login", ignoreCase = true) == true) {
                            if (!passwordManagerOverlay.isVisible) {
                                btnShowPasswords.performClick()
                            }
                        }
                    }, 1000)
                }
            }
        }

        wv.webChromeClient = object : FullscreenVideoEngine() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                updateTabsUI()
            }
            override fun getDefaultVideoPoster(): Bitmap {
                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            }
        }

        wv.addJavascriptInterface(passwordBridge, "AndroidBridge")
        wv.addJavascriptInterface(FullscreenBridge(), "FullscreenBridge")
        return wv
    }

    private fun createNewTab(url: String? = null) {
        val wv = createWebView()
        tabList.add(wv)
        webViewContainer.addView(wv)

        currentTabIdx = tabList.size - 1
        browserView = wv

        var target = url ?: prefs.getString("homeUrl", "https://www.google.com") ?: "https://www.google.com"
        if (!target.startsWith("http")) target = "https://$target"

        wv.post {
            wv.loadUrl(target)
            updateTabsUI()
            wv.requestFocus()
        }
    }

    private fun switchTab(index: Int) {
        // If we're in fullscreen, exit it before switching tabs
        if (structuralVideoView != null) {
            nativePlayerCallback?.onCustomViewHidden()
        }

        for (wv in tabList) {
            wv.isVisible = false
            wv.isFocusable = false
            wv.onPause()
        }
        currentTabIdx = index
        browserView = tabList[currentTabIdx]
        browserView.isVisible = true
        browserView.isFocusable = true
        browserView.onResume()
        browserView.requestFocus()
        urlInput.setText(browserView.url ?: "")
        updateTabsUI()
    }

    private fun closeTab(index: Int) {
        if (tabList.size <= 1) return
        val removed = tabList[index]

        if (removed == browserView && structuralVideoView != null) {
            nativePlayerCallback?.onCustomViewHidden()
        }

        tabList.removeAt(index)
        webViewContainer.removeView(removed)
        removed.destroy()

        if (tabList.isEmpty()) {
            createNewTab()
        } else {
            if (index < currentTabIdx) {
                currentTabIdx--
            }
            if (currentTabIdx >= tabList.size) currentTabIdx = tabList.size - 1
            switchTab(currentTabIdx)
        }
    }

    private fun updateTabsUI() {
        tabsContainer.removeAllViews()
        for (i in tabList.indices) {
            val tab = tabList[i]
            val isActive = (i == currentTabIdx)
            val tabLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(16.dpToPx(), 0, 12.dpToPx(), 0)
                gravity = android.view.Gravity.CENTER_VERTICAL
                isFocusable = true
                background = GradientDrawable().apply {
                    cornerRadius = 16.dpToPx().toFloat()
                    setColor(if (isActive) Color.parseColor("#009CFF") else Color.parseColor("#2A2A2A"))
                    if (!isActive) setStroke(1.dpToPx(), Color.parseColor("#4DFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 28.dpToPx()).apply {
                    marginEnd = 8.dpToPx()
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }

                setOnFocusChangeListener { _, hasFocus ->
                    animate().scaleX(if (hasFocus) 1.1f else 1f).scaleY(if (hasFocus) 1.1f else 1f).setDuration(150).start()
                    if (hasFocus) elevation = 10f else elevation = 0f
                }
                setOnClickListener { switchTab(i) }
            }
            val titleText = TextView(this).apply {
                text = tab.title ?: "Loading..."
                setTextColor(Color.WHITE)
                textSize = 11f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    maxWidth = 150.dpToPx()
                }
            }
            val closeBtn = TextView(this).apply {
                text = "✕"
                setTextColor(if (isActive) Color.WHITE else Color.GRAY)
                textSize = 10f
                setPadding(8.dpToPx(), 4.dpToPx(), 8.dpToPx(), 4.dpToPx())
                isFocusable = true
                isClickable = true
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT) }
                setOnFocusChangeListener { _, hasFocus ->
                    setTextColor(if (hasFocus) Color.WHITE else (if (isActive) Color.WHITE else Color.GRAY))
                    (background as? GradientDrawable)?.setColor(if (hasFocus) Color.parseColor("#E50914") else Color.TRANSPARENT)
                }
                setOnClickListener { closeTab(i) }
            }
            tabLayout.addView(titleText)
            tabLayout.addView(closeBtn)
            tabsContainer.addView(tabLayout)
        }

        if (tabList.size < 5) {
            val addBtn = Button(this).apply {
                text = "+"
                setTextColor(Color.WHITE)
                textSize = 18f
                setPadding(0, 0, 0, 0)
                background = GradientDrawable().apply {
                    cornerRadius = 16.dpToPx().toFloat()
                    setColor(Color.parseColor("#333333"))
                    setStroke(1.dpToPx(), Color.parseColor("#4DFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(32.dpToPx(), 32.dpToPx()).apply {
                    marginStart = 4.dpToPx()
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                applyTVFocusBehavior(this)
                setOnClickListener { createNewTab() }
            }
            tabsContainer.addView(addBtn)
        }
    }

    open inner class FullscreenVideoEngine : WebChromeClient() {
        override fun onShowCustomView(v: View?, c: CustomViewCallback?) {
            if (structuralVideoView != null) {
                c?.onCustomViewHidden()
                return
            }

            structuralVideoView = v
            nativePlayerCallback = c

            mouseCursor.removeCallbacks(cursorHideRunnable)
            mouseCursor.isVisible = false

            topBar.isVisible = false
            // Keep webViewContainer visible for a seamless transition
            webViewContainer.isVisible = true

            videoContainer.isVisible = true
            videoLoadingSpinner.isVisible = true
            v?.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            videoContainer.addView(v)
            v?.requestFocus()

            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            browserView.evaluateJavascript("""
                (function() {
                    var hide = function(doc) {
                        var s = doc.getElementById('savean-fullscreen-hide');
                        if (!s) {
                            s = doc.createElement('style');
                            s.id = 'savean-fullscreen-hide';
                            s.innerHTML = 'video::-webkit-media-controls { display: none !important; } .vjs-control-bar, .vjs-hud, .vjs-big-play-button, .plyr__controls, .jw-controls, .art-controls, .art-bottom, .art-state, .art-layer, .art-mask, .vjs-title-bar, .vjs-poster, .vjs-loading-spinner { display: none !important; opacity: 0 !important; visibility: hidden !important; pointer-events: none !important; }';
                            doc.head.appendChild(s);
                        }
                    };
                    hide(document);
                    var iframes = document.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        try {
                            var d = iframes[i].contentDocument || iframes[i].contentWindow.document;
                            if (d) hide(d);
                        } catch(e) {}
                    }
                })();
            """.trimIndent(), null)

            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    )

            controlsOverlay.isVisible = false
            controlsOverlay.removeCallbacks(controlsHideRunnable)
            playerControlsContent.alpha = 0f
            skipHUD.alpha = 0f
            videoTitleContainer.alpha = 0f
            
            // Critical for TV remotes: Explicitly set focus to the video container
            // so background WebViews don't steal D-PAD events
            videoContainer.isFocusable = true
            videoContainer.isFocusableInTouchMode = true
            videoContainer.requestFocus()
        }

        override fun onHideCustomView() {
            videoContainer.removeView(structuralVideoView)
            videoContainer.isVisible = false
            videoLoadingSpinner.isVisible = false

            controlsOverlay.isVisible = false
            controlsOverlay.removeCallbacks(controlsHideRunnable)
            playerControlsContent.alpha = 0f
            skipHUD.alpha = 0f
            videoTitleContainer.alpha = 0f

            topBar.isVisible = true
            webViewContainer.isVisible = true

            browserView.evaluateJavascript("""
                (function() {
                    var restore = function(doc) {
                        var s = doc.getElementById('savean-fullscreen-hide');
                        if (s) s.remove();
                        var v = doc.querySelector('video');
                        if (v) {
                            v.dispatchEvent(new MouseEvent('mousemove', { bubbles: true, cancelable: true, view: window }));
                        }
                    };
                    restore(document);
                    var iframes = document.querySelectorAll('iframe');
                    for (var i = 0; i < iframes.length; i++) {
                        try {
                            var d = iframes[i].contentDocument || iframes[i].contentWindow.document;
                            if (d) restore(d);
                        } catch(e) {}
                    }
                })();
            """.trimIndent(), null)

            wakeUpCursor()

            structuralVideoView = null
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        }

        override fun onProgressChanged(v: WebView?, p: Int) {
            loadingProgressBar.isVisible = p < 100
            loadingProgressBar.progress = p
        }

        override fun getDefaultVideoPoster(): Bitmap? {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
    }
}
