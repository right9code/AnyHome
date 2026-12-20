package com.right9code.anyhome

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.right9code.anyhome.data.PreferencesManager
import com.right9code.anyhome.engine.FontManager
import com.right9code.anyhome.engine.FrontlightController
import com.right9code.anyhome.engine.IconProcessor
import com.right9code.anyhome.engine.Page
import com.right9code.anyhome.engine.PagedAppViewManager
import com.right9code.anyhome.ui.SettingsActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var screenRoot: FrameLayout
    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var time: TextView
    private lateinit var date: TextView
    private lateinit var battery: TextView
    private lateinit var wifiIcon: ImageView
    private var wifiNetworkCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private lateinit var batteryIcon: ImageView
    private lateinit var settingsBtn: ImageButton
    private lateinit var pinnedScroll: ScrollView
    private lateinit var pinnedContainer: LinearLayout
    private lateinit var pinnedHeadingRow: LinearLayout
    private lateinit var pinnedHeading: TextView
    private lateinit var pinnedHeadingLine: View
    private lateinit var appsHeadingRow: LinearLayout
    private lateinit var appsHeading: TextView
    private lateinit var appsHeadingLine: View
    private lateinit var searchContainer: LinearLayout
    private lateinit var searchEdit: EditText
    private lateinit var searchIcon: ImageView
    private lateinit var searchClear: ImageButton
    private lateinit var gridContainer: LinearLayout
    private lateinit var navBar: LinearLayout
    private lateinit var navRow: LinearLayout
    private lateinit var prevBtn: ImageButton
    private lateinit var nextBtn: ImageButton
    private lateinit var pageLabel: TextView

    private var allApps: List<ResolveInfo> = emptyList()
    private var pages: List<Page> = emptyList()
    private var currentPage = 1
    private var lastKioskLaunch = 0L
    private var consecutiveQuickReturns = 0
    private var lastHomeTapTime = 0L
    private var homeTapCount = 0
    private val handler = Handler(Looper.getMainLooper())
    private val pinnedApps = mutableSetOf<String>()
    private var appOptionsOverlay: View? = null
    private var toastView: TextView? = null
    private var lightHudView: LinearLayout? = null
    private var lightHudText: TextView? = null
    private var lightHudIcon: ImageView? = null
    private var lightHudBar: View? = null
    private var lightHudBarMaxWidth = 0
    private var sliderDragging = false
    private var sliderDragOccurred = false
    private var sliderSideWarm = false
    private var sliderStartLevel = 0
    private var sliderAnchorY = 0f
    private var sliderLastTarget = -1
    private var warmBoundaryHit = false
    private var coldBoundaryHit = false
    private var tripleTapCooldownUntil = 0L
    private var expectSettingsReturn = false
    private val disabledChevronColor = Color.rgb(158, 158, 158)
    private val hideToastRunnable = Runnable {
        toastView?.let { screenRoot.removeView(it) }
        toastView = null
    }
    private val hideLightHudRunnable = Runnable {
        lightHudView?.visibility = View.GONE
    }

    private lateinit var gestureDetector: GestureDetector
    private lateinit var scaleDetector: ScaleGestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instance = this
        PreferencesManager.init(this)
        PreferencesManager.resetIconModeIfInvalid()
        FrontlightController.init(this)
        setContentView(R.layout.activity_main)

        screenRoot = findViewById(R.id.screen_root)
        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        time = findViewById(R.id.time)
        date = findViewById(R.id.date)
        battery = findViewById(R.id.battery)
        wifiIcon = findViewById(R.id.wifi_icon)
        batteryIcon = findViewById(R.id.battery_icon)
        settingsBtn = findViewById(R.id.settings_btn)
        pinnedScroll = findViewById(R.id.pinned_scroll)
        pinnedContainer = findViewById(R.id.pinned_container)
        pinnedHeadingRow = findViewById(R.id.pinned_heading_row)
        pinnedHeading = findViewById(R.id.pinned_heading)
        pinnedHeadingLine = findViewById(R.id.pinned_heading_line)
        appsHeadingRow = findViewById(R.id.apps_heading_row)
        appsHeading = findViewById(R.id.apps_heading)
        appsHeadingLine = findViewById(R.id.apps_heading_line)
        searchContainer = findViewById(R.id.search_container)
        searchEdit = findViewById(R.id.search_edit)
        searchIcon = findViewById(R.id.search_icon)
        searchClear = findViewById(R.id.search_clear)
        gridContainer = findViewById(R.id.grid_container)
        navBar = findViewById(R.id.nav_bar)
        navRow = findViewById(R.id.nav_row)
        prevBtn = findViewById(R.id.prev_btn)
        nextBtn = findViewById(R.id.next_btn)
        pageLabel = findViewById(R.id.page_label)

        applyPreviewTheme()
        setupFullScreen()

        loadApps()
        setupHeader()
        setupGestures()
        setupControls()
        applySettings()
        recalcPages()
        renderPage()
        screenRoot.post {
            val w = resources.displayMetrics.widthPixels
            val h = resources.displayMetrics.heightPixels
            val activeTop = (h * 0.125f).roundToInt()
            val activeBottom = (h * 0.875f).roundToInt()
            val edge = dpToPx(76).roundToInt()
            val rects = listOf(
                Rect(0, activeTop, edge, activeBottom),
                Rect(w - edge, activeTop, w, activeBottom)
            )
            ViewCompat.setSystemGestureExclusionRects(screenRoot, rects)
        }
        Log.d("AnyHome", "onCreate complete apps=${allApps.size} pages=${pages.size}")
    }

    private val cqwUnit: Float
        get() = resources.displayMetrics.widthPixels / 91.8f

    private fun cqw(value: Float): Float = value * cqwUnit

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun setTextPx(view: TextView, cqwValue: Float) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, cqw(cqwValue))
    }

    private fun weight600(): Typeface {
        return if (Build.VERSION.SDK_INT >= 28) {
            Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), 600, false)
        } else {
            Typeface.create("sans-serif", Typeface.BOLD)
        }
    }

    private fun roundedBg(fill: Int, strokeColor: Int?, strokeWidthDp: Float, radiusCqw: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = cqw(radiusCqw)
            if (strokeColor != null) {
                setStroke(max(1, dp(strokeWidthDp).roundToInt()), strokeColor)
            }
        }
    }

    private fun applyPreviewTheme() {
        screenRoot.setBackgroundColor(Color.WHITE)
        root.setBackgroundColor(Color.WHITE)
        root.setPadding(
            cqw(2.5f).roundToInt(),
            cqw(4.5f).roundToInt(),
            cqw(2.5f).roundToInt(),
            cqw(4.5f).roundToInt()
        )

        val side = cqw(2f).roundToInt()

        // Header: clock + date on the left, status icons + gear on the right
        (header.layoutParams as LinearLayout.LayoutParams).apply {
            setMargins(side, 0, side, 0)
            header.layoutParams = this
        }
        setTextPx(time, 8.4f)
        time.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        time.letterSpacing = -0.45f / 8.4f
        time.setIncludeFontPadding(false)
        time.setTextColor(Color.BLACK)
        setTextPx(date, 2.8f)
        date.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        date.setIncludeFontPadding(false)
        date.setLineSpacing(0f, 1.1f)
        date.setTextColor(Color.BLACK)
        (date.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(1.6f).roundToInt()
            date.layoutParams = this
        }
        val statusIconSize = cqw(4.3f).roundToInt()
        wifiIcon.layoutParams = LinearLayout.LayoutParams(statusIconSize, statusIconSize)
        batteryIcon.layoutParams = LinearLayout.LayoutParams(statusIconSize, statusIconSize)
        setTextPx(battery, 2.8f)
        battery.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        battery.setIncludeFontPadding(false)
        battery.setTextColor(Color.BLACK)
        (battery.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(1.3f).roundToInt()
            battery.layoutParams = this
        }
        (batteryIcon.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(1.3f).roundToInt()
            batteryIcon.layoutParams = this
        }
        settingsBtn.layoutParams = LinearLayout.LayoutParams(cqw(5f).roundToInt(), cqw(6f).roundToInt()).apply {
            marginStart = cqw(2.8f).roundToInt()
        }
        settingsBtn.scaleType = ImageView.ScaleType.FIT_CENTER
        settingsBtn.setPadding(0, 0, 0, 0)

        // Search box
        (searchContainer.layoutParams as LinearLayout.LayoutParams).apply {
            setMargins(side, cqw(4f).roundToInt(), side, 0)
            height = cqw(8.4f).roundToInt()
            searchContainer.layoutParams = this
        }
        searchContainer.setPadding(cqw(2.5f).roundToInt(), 0, cqw(2.5f).roundToInt(), 0)
        searchContainer.gravity = Gravity.CENTER_VERTICAL
        searchContainer.background = roundedBg(Color.WHITE, Color.BLACK, 1.5f, 1.5f)
        val searchIconSize = cqw(4.3f).roundToInt()
        searchIcon.layoutParams = LinearLayout.LayoutParams(searchIconSize, searchIconSize)
        setTextPx(searchEdit, 2.8f)
        searchEdit.setTextColor(Color.BLACK)
        searchEdit.setHintTextColor(Color.BLACK)
        searchEdit.setBackgroundResource(0)
        searchEdit.setPadding(0, 0, 0, 0)
        searchEdit.minHeight = 0
        searchEdit.setIncludeFontPadding(false)
        (searchEdit.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(2f).roundToInt()
            searchEdit.layoutParams = this
        }
        searchClear.layoutParams = LinearLayout.LayoutParams(searchIconSize, searchIconSize).apply {
            marginStart = cqw(2f).roundToInt()
        }
        searchClear.scaleType = ImageView.ScaleType.FIT_CENTER
        searchClear.setPadding(0, 0, 0, 0)

        // Section headings
        setupHeading(pinnedHeading, pinnedHeadingLine, pinnedHeadingRow, side)
        setupHeading(appsHeading, appsHeadingLine, appsHeadingRow, side)

        (pinnedScroll.layoutParams as LinearLayout.LayoutParams).apply {
            setMargins(side, 0, side, 0)
            pinnedScroll.layoutParams = this
        }
        gridContainer.setPadding(0, 0, 0, 0)

        // Navigation bar
        (navBar.layoutParams as LinearLayout.LayoutParams).apply {
            setMargins(side, 0, side, 0)
            height = cqw(9f).roundToInt()
            navBar.layoutParams = this
        }
        val navLine = findViewById<View>(R.id.nav_top_line)
        navLine.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, max(1, dp(1.5f).roundToInt()))
        navRow.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        navRow.setPadding(0, cqw(2.5f).roundToInt(), 0, 0)
        navRow.gravity = Gravity.CENTER_VERTICAL
        val navButtonWidth = cqw(10f).roundToInt()
        prevBtn.layoutParams = LinearLayout.LayoutParams(navButtonWidth, LinearLayout.LayoutParams.MATCH_PARENT)
        nextBtn.layoutParams = LinearLayout.LayoutParams(navButtonWidth, LinearLayout.LayoutParams.MATCH_PARENT)
        prevBtn.scaleType = ImageView.ScaleType.FIT_CENTER
        nextBtn.scaleType = ImageView.ScaleType.FIT_CENTER
        prevBtn.setPadding(0, 0, 0, 0)
        nextBtn.setPadding(0, 0, 0, 0)
        setTextPx(pageLabel, 2.8f)
        pageLabel.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        pageLabel.setIncludeFontPadding(false)
    }

    private fun setupHeading(heading: TextView, line: View, row: LinearLayout, side: Int) {
        (row.layoutParams as LinearLayout.LayoutParams).apply {
            setMargins(side, cqw(4.2f).roundToInt(), side, cqw(2.1f).roundToInt())
            row.layoutParams = this
        }
        setTextPx(heading, 2.35f)
        heading.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        heading.letterSpacing = 0.34f / 2.35f
        heading.isAllCaps = true
        heading.setTextColor(Color.BLACK)
        heading.setIncludeFontPadding(false)
        (line.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(2f).roundToInt()
            height = max(1, dp(1f).roundToInt())
            line.layoutParams = this
        }
        line.setBackgroundColor(Color.BLACK)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
        try {
            unregisterReceiver(headerReceiver)
        } catch (e: Exception) {
            // ignore
        }
        try {
            wifiNetworkCallback?.let {
                (getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).unregisterNetworkCallback(it)
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun loadApps() {
        val pm = packageManager
        val apps = linkedMapOf<String, ResolveInfo>()

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        try {
            val launcherApps = getSystemService(LauncherApps::class.java)
            launcherApps?.getActivityList(null, Process.myUserHandle())?.forEach { info ->
                addResolveInfo(apps, resolveInfoFor(info.componentName))
            }
        } catch (e: Exception) {
            Log.w("AnyHome", "LauncherApps discovery failed", e)
        }

        addResolveInfos(apps, safeQuery(pm, launcherIntent))
        pm.getInstalledApplications(PackageManager.MATCH_ALL).forEach { appInfo ->
            val packageIntent = Intent(launcherIntent).setPackage(appInfo.packageName)
            addResolveInfos(apps, safeQuery(pm, packageIntent))

            if (apps.keys.none { it.startsWith("${appInfo.packageName}/") }) {
                try {
                    addResolveInfo(apps, pm.resolveActivity(packageIntent, PackageManager.MATCH_ALL))
                } catch (_: Exception) {
                    // The package may be visible but not launchable for this user.
                }
            }
        }

        allApps = apps.values.sortedBy { it.loadLabel(pm).toString().lowercase() }
        Log.d("AnyHome", "loadApps final=${allApps.size}")
        allApps.take(30).forEach { Log.d("AnyHome", "app=${it.loadLabel(pm)} pkg=${it.activityInfo.packageName}") }
    }

    private fun safeQuery(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return try {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        } catch (e: Exception) {
            Log.w("AnyHome", "Launcher query failed for ${intent.`package`}", e)
            emptyList()
        }
    }

    private fun addResolveInfos(apps: MutableMap<String, ResolveInfo>, resolved: List<ResolveInfo>) {
        resolved.forEach { addResolveInfo(apps, it) }
    }

    private fun addResolveInfo(apps: MutableMap<String, ResolveInfo>, resolveInfo: ResolveInfo?) {
        val activityInfo = resolveInfo?.activityInfo ?: return
        apps["${activityInfo.packageName}/${activityInfo.name}"] = resolveInfo
    }

    private fun resolveInfoFor(component: ComponentName): ResolveInfo? {
        return try {
            ResolveInfo().apply {
                activityInfo = packageManager.getActivityInfo(component, PackageManager.MATCH_ALL)
                resolvePackageName = component.packageName
            }
        } catch (e: Exception) {
            Log.w("AnyHome", "Unable to read launcher activity $component", e)
            null
        }
    }

    private fun setupHeader() {
        updateTimeAndDate()
        updateBattery()
        updateWifiIcon()
        registerWifiCallback()

        val filter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_TIME_TICK)
            addAction(android.content.Intent.ACTION_TIME_CHANGED)
            addAction(android.content.Intent.ACTION_DATE_CHANGED)
            addAction(android.content.Intent.ACTION_BATTERY_CHANGED)
        }
        registerReceiver(headerReceiver, filter)

        settingsBtn.setOnClickListener {
            openSettings()
        }
        settingsBtn.setOnLongClickListener {
            executeAction(PreferencesManager.actionSettingsLong, PreferencesManager.actionSettingsLongPkg)
            true
        }

        time.setOnClickListener { triggerEInkRefresh() }
        time.setOnLongClickListener {
            executeAction(PreferencesManager.actionTimeLong, PreferencesManager.actionTimeLongPkg)
            true
        }
        date.setOnClickListener { triggerEInkRefresh() }
        date.setOnLongClickListener {
            executeAction(PreferencesManager.actionTimeLong, PreferencesManager.actionTimeLongPkg)
            true
        }
    }

    private fun updateTimeAndDate() {
        val now = Date()
        val timePattern = if (PreferencesManager.time24Hour) "HH:mm" else "h:mm a"
        time.text = SimpleDateFormat(timePattern, Locale.US).format(now)
        val locale = Locale.ENGLISH
        val weekday = SimpleDateFormat("EEEE", locale).format(now)
        val dayMonth = SimpleDateFormat("d MMMM", locale).format(now)
        date.text = "$weekday\n$dayMonth"
    }

    private var lastBatteryPct: Int = 0
    private var lastCharging: Boolean = false

    private fun updateBattery(batteryIntent: Intent? = null) {
        val intent = batteryIntent ?: registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else lastBatteryPct
        val charging = plugged == BatteryManager.BATTERY_PLUGGED_AC || plugged == BatteryManager.BATTERY_PLUGGED_USB || plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS

        lastBatteryPct = batteryPct
        lastCharging = charging

        battery.text = "${batteryPct}%"
    }

    private fun updateWifiIcon() {
        val connected = try {
            val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val network = cm.activeNetwork
            val caps = network?.let { cm.getNetworkCapabilities(it) }
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (e: Exception) {
            false
        }
        wifiIcon.visibility = if (connected) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun registerWifiCallback() {
        try {
            val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val callback = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    runOnUiThread { updateWifiIcon() }
                }

                override fun onLost(network: android.net.Network) {
                    runOnUiThread { updateWifiIcon() }
                }

                override fun onCapabilitiesChanged(network: android.net.Network, networkCapabilities: android.net.NetworkCapabilities) {
                    runOnUiThread { updateWifiIcon() }
                }
            }
            cm.registerDefaultNetworkCallback(callback)
            wifiNetworkCallback = callback
        } catch (e: Exception) {
            // ignore
        }
    }

    private val headerReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            when (intent?.action) {
                android.content.Intent.ACTION_TIME_TICK,
                android.content.Intent.ACTION_TIME_CHANGED,
                android.content.Intent.ACTION_DATE_CHANGED -> updateTimeAndDate()
                android.content.Intent.ACTION_BATTERY_CHANGED -> updateBattery(intent)
            }
        }
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                // Accept the stream so GestureDetector can recognize a later fling.
                sliderDragging = false
                sliderDragOccurred = false
                sliderSideWarm = false
                sliderLastTarget = -1
                warmBoundaryHit = false
                coldBoundaryHit = false
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isTapOnClock(e)) {
                    triggerEInkRefresh()
                    return true
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isTapOnClock(e)) {
                    triggerEInkRefresh()
                    return true
                }
                return false
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                val startX = e1?.rawX ?: return false
                val startY = e1?.rawY ?: return false
                val width = resources.displayMetrics.widthPixels.toFloat()
                val height = resources.displayMetrics.heightPixels.toFloat()
                val insets = ViewCompat.getRootWindowInsets(screenRoot)?.getInsets(WindowInsetsCompat.Type.systemGestures())
                val sysLeft = insets?.left ?: 0
                val sysRight = insets?.right ?: 0
                val leftEdge = max(dpToPx(76), sysLeft + dpToPx(48))
                val rightEdge = max(dpToPx(76), sysRight + dpToPx(48))
                // Keep the active band in the middle 3/4 of the screen so the
                // top/bottom areas (status-bar peek, nav bar) don't trigger it.
                val activeTop = height * 0.125f
                val activeBottom = height * 0.875f
                if (startY < activeTop || startY > activeBottom) return false
                val warm = startX >= width - rightEdge
                if (!warm && startX > leftEdge) return false
                // Ignore tiny initial movement so accidental nudges do nothing.
                val totalTravel = abs(e2.rawY - startY)
                if (totalTravel < dpToPx(10)) return true
                // Axis-lock: only claim vertical drags; let horizontal swipes page.
                val horizontalTravel = abs(e2.rawX - startX)
                if (!sliderDragging && totalTravel <= horizontalTravel * 1.3f) return false
                // Enter drag state and snapshot the starting level once.
                if (!sliderDragging) {
                    sliderDragging = true
                    sliderDragOccurred = true
                    sliderSideWarm = warm
                    sliderAnchorY = startY
                    sliderStartLevel = if (warm) FrontlightController.currentWarm else FrontlightController.currentCold
                    sliderLastTarget = sliderStartLevel
                }
                // Full 0..255 range over ~55% of the screen height (one-handed thumb reach).
                val deltaPx = sliderAnchorY - e2.rawY // positive when finger moves up
                val deltaLevel = (deltaPx / (height * 0.55f) * FrontlightController.MAX_VALUE)
                val target = (sliderStartLevel + deltaLevel).roundToInt().coerceIn(0, FrontlightController.MAX_VALUE)
                if (target == sliderLastTarget) {
                    showLightHud(if (warm) "Warm" else "Cool", pct(target), warm)
                    return true
                }
                sliderLastTarget = target
                if (warm) {
                    FrontlightController.setWarm(this@MainActivity, target)
                    val v = FrontlightController.currentWarm
                    showLightHud("Warm", pct(v), true)
                    handleLightBoundary(v, true)
                } else {
                    FrontlightController.setCold(this@MainActivity, target)
                    val v = FrontlightController.currentCold
                    showLightHud("Cool", pct(v), false)
                    handleLightBoundary(v, false)
                }
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                val startX = e1?.x ?: 0f
                val startY = e1?.y ?: 0f
                val dx = e2.x - startX
                val dy = e2.y - startY
                val dist = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (dist < dpToPx(35)) return false

                val screenWidth = resources.displayMetrics.widthPixels.toFloat()
                val screenHeight = resources.displayMetrics.heightPixels.toFloat()
                val edgeMargin = dpToPx(50)
                val topSafeZone = dpToPx(65)

                if (abs(dy) > abs(dx) * 1.1f) {
                    // If swipe originated from the very top bezel (Y < 40dp) going downwards, let the system show transient status bar peek
                    if (startY < dpToPx(40) && dy > 0) {
                        return false
                    }

                    // Edge vertical drags are handled continuously in onScroll,
                    // so let the stream through instead of stepping again here.
                    if (startX <= edgeMargin || startX >= screenWidth - edgeMargin) return false

                    // Center swipes or swipes starting from middle
                    if (dy < 0) swipeUp() else swipeDown()
                    return true
                }

                if (abs(dx) > abs(dy) * 1.4f) {
                    if (dx < 0) nextPage() else prevPage()
                    return true
                }
                if (dist > dpToPx(80)) {
                    triggerEInkRefresh()
                    return true
                }
                return false
            }
        })

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (detector.scaleFactor < 0.7f) {
                    openSettings()
                    return true
                }
                return false
            }
        })

    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Exclude header and navBar from GestureDetector interception so buttons get direct click/long-click events
        val navLoc = IntArray(2)
        navBar.getLocationOnScreen(navLoc)
        val inNavBar = (navBar.visibility == View.VISIBLE && event.rawY >= navLoc[1])

        val headerLoc = IntArray(2)
        header.getLocationOnScreen(headerLoc)
        val inHeader = (header.visibility == View.VISIBLE && event.rawY <= headerLoc[1] + header.height)

        if (inNavBar || inHeader) {
            return super.dispatchTouchEvent(event)
        }

        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            val consumedDrag = sliderDragOccurred
            if (sliderDragging) {
                sliderDragging = false
                handler.removeCallbacks(hideLightHudRunnable)
                handler.postDelayed(hideLightHudRunnable, 1800L)
            }
            sliderDragOccurred = false
            if (consumedDrag) {
                return true
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun setupFullScreen() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
        }
    }

    private fun executeAction(actionId: Int, appPkg: String? = null) {
        when (actionId) {
            PreferencesManager.ACTION_TOGGLE_FRONTLIGHT -> {
                val isOn = FrontlightController.toggleLight(this)
                showToast(if (isOn) "Frontlight: ON" else "Frontlight: OFF")
            }
            PreferencesManager.ACTION_NOTIFICATION_SHADE -> {
                openNotifications()
            }
            PreferencesManager.ACTION_CONTROL_CENTER -> {
                openQuickSettings()
            }
            PreferencesManager.ACTION_SYSTEM_SETTINGS -> {
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e: Exception) {
                    Log.e("AnyHome", "Failed to open system settings", e)
                }
            }
            PreferencesManager.ACTION_LAUNCH_APP -> {
                if (!appPkg.isNullOrEmpty()) {
                    try {
                        val launchIntent = packageManager.getLaunchIntentForPackage(appPkg)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                            startActivity(launchIntent)
                        } else {
                            showToast("App not found")
                        }
                    } catch (e: Exception) {
                        Log.e("AnyHome", "Failed to launch $appPkg", e)
                    }
                }
            }
            PreferencesManager.ACTION_REFRESH_SCREEN -> {
                triggerEInkRefresh()
            }
            PreferencesManager.ACTION_LAUNCHER_SETTINGS -> {
                openSettings()
            }
        }
    }

    private var pageTapCount = 0
    private var lastPageTapTime = 0L

    private fun setupControls() {
        prevBtn.setOnClickListener { prevPage() }
        prevBtn.setOnLongClickListener {
            executeAction(PreferencesManager.actionPrevLong, PreferencesManager.actionPrevLongPkg)
            true
        }

        nextBtn.setOnClickListener { nextPage() }
        nextBtn.setOnLongClickListener {
            executeAction(PreferencesManager.actionNextLong, PreferencesManager.actionNextLongPkg)
            true
        }

        pageLabel.setOnClickListener {
            val now = SystemClock.elapsedRealtime()
            if (now < tripleTapCooldownUntil) return@setOnClickListener
            if (now - lastPageTapTime < 700) {
                pageTapCount++
            } else {
                pageTapCount = 1
            }
            lastPageTapTime = now
            Log.d("AnyHome", "pageLabel tapped count=$pageTapCount")

            if (pageTapCount >= 3) {
                pageTapCount = 0
                lastPageTapTime = 0L
                tripleTapCooldownUntil = now + 250
                executeAction(PreferencesManager.actionPageTriple, PreferencesManager.actionPageTriplePkg)
            }
        }

        searchClear.setOnClickListener {
            searchEdit.setText("")
        }

        searchEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable) {
                val q = s.toString()
                if (q.isNotEmpty()) {
                    val filtered = PagedAppViewManager.filterApps(q, allApps, packageManager)
                    pages = PagedAppViewManager.chunkIntoPages(filtered, PreferencesManager.rows, PreferencesManager.cols)
                    currentPage = 1
                } else {
                    recalcPages()
                    currentPage = 1
                }
                renderPage()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun applySettings() {
        searchContainer.visibility = if (PreferencesManager.showSearch) View.VISIBLE else View.GONE
        navBar.visibility = if (PreferencesManager.showNav) View.VISIBLE else View.GONE
        pinnedApps.clear()
        pinnedApps.addAll(PreferencesManager.pinnedApps)
        renderPinnedApps()
    }

    private fun recalcPages() {
        pages = PagedAppViewManager.chunkIntoPages(allApps, PreferencesManager.rows, PreferencesManager.cols)
    }

    private fun launchApp(app: ResolveInfo) {
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.activityInfo.packageName, app.activityInfo.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        startActivity(launchIntent)
    }

    private fun renderPage() {
        val filtering = searchEdit.text.isNotEmpty()
        appsHeading.text = if (filtering) "Search results" else "All apps"
        searchClear.visibility = if (filtering) View.VISIBLE else View.GONE
        renderPinnedApps()

        gridContainer.removeAllViews()
        if (pages.isEmpty()) {
            pageLabel.text = "0 results"
            setChevronDim(prevBtn, true)
            setChevronDim(nextBtn, true)
            return
        }
        val pageIndex = currentPage - 1
        if (pageIndex !in pages.indices) {
            currentPage = 1
            renderPage()
            return
        }
        val page = pages[pageIndex]
        val pageTotal = pages.size
        pageLabel.text = getString(R.string.page, currentPage, pageTotal)
        setChevronDim(prevBtn, currentPage <= 1)
        setChevronDim(nextBtn, currentPage >= pageTotal)

        val pm = packageManager
        val rows = PreferencesManager.rows
        val cols = PreferencesManager.cols
        val mode = PreferencesManager.iconMode
        val sizePref = PreferencesManager.labelSize
        val symbolCqw = min(9f, 22f / rows)
        val gapCqw = min(1.55f, 5f / rows)
        val labelCqw = min(15f / cols, ((if (mode == 0) 3.7f else 2.85f) * sizePref / 100f))
        val symbolPx = cqw(symbolCqw).roundToInt()
        val itemMargin = max(1, dp(1f).roundToInt())
        val customFont = FontManager.loadCustomFont(this)

        for (rowIndex in 0 until rows) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )

            for (colIndex in 0 until cols) {
                val appIndex = rowIndex * cols + colIndex
                if (appIndex >= page.apps.size) {
                    val spacer = View(this)
                    spacer.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    row.addView(spacer)
                    continue
                }

                val app = page.apps[appIndex]
                val item = layoutInflater.inflate(R.layout.item_app, row, false)
                val icon = item.findViewById<ImageView>(R.id.icon)
                val label = item.findViewById<TextView>(R.id.label)

                label.text = app.loadLabel(pm)
                setTextPx(label, labelCqw)
                if (customFont != null) {
                    label.setTypeface(customFont, Typeface.BOLD)
                } else {
                    label.typeface = weight600()
                }
                label.setTextColor(Color.BLACK)
                label.setIncludeFontPadding(false)

                val drawable = if (mode == 0) null else IconProcessor.processIcon(
                    this, app.activityInfo.applicationInfo, mode, symbolPx, Color.BLACK
                )
                if (drawable != null) {
                    icon.setImageDrawable(drawable)
                    icon.visibility = View.VISIBLE
                    icon.layoutParams = LinearLayout.LayoutParams(symbolPx, symbolPx)
                    icon.scaleType = ImageView.ScaleType.FIT_CENTER
                } else {
                    icon.visibility = View.GONE
                }

                val labelLp = label.layoutParams as LinearLayout.LayoutParams
                labelLp.topMargin = if (drawable != null) cqw(gapCqw).roundToInt() else 0
                label.layoutParams = labelLp

                if (PreferencesManager.showBorders) {
                    item.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        setColor(Color.TRANSPARENT)
                        cornerRadius = cqw(0.42f)
                        setStroke(max(1, cqw(0.31f).roundToInt()), Color.BLACK)
                    }
                } else {
                    item.background = null
                }

                val itemParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                itemParams.setMargins(itemMargin, itemMargin, itemMargin, itemMargin)
                item.layoutParams = itemParams

                item.setOnClickListener { launchApp(app) }
                item.setOnLongClickListener {
                    showAppOptions(app)
                    true
                }

                row.addView(item)
            }

            gridContainer.addView(row)
        }
    }

    private fun showAppOptions(app: ResolveInfo) {
        val pm = packageManager
        val label = app.loadLabel(pm).toString()
        val pkgName = app.activityInfo.packageName
        val appInfo = app.activityInfo.applicationInfo
        val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystemApp = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val canUninstall = !isSystemApp || isUpdatedSystemApp

        val options = mutableListOf<Pair<String, () -> Unit>>()
        options.add("Set as Home App" to {
            PreferencesManager.kioskPackage = pkgName
            PreferencesManager.kioskEnabled = true
            showToast("Home App set")
        })
        val currentlyPinned = pinnedApps.contains(pkgName)
        options.add((if (currentlyPinned) "Unpin from Top" else "Pin to Top") to {
            if (currentlyPinned) {
                pinnedApps.remove(pkgName)
                PreferencesManager.pinnedApps = pinnedApps
                renderPinnedApps()
                showToast("Unpinned")
            } else {
                pinnedApps.add(pkgName)
                PreferencesManager.pinnedApps = pinnedApps
                renderPinnedApps()
                val msg = if (PreferencesManager.showPinned) "Pinned to top" else "Pinned · enable Show Pinned Apps in Settings"
                showToast(msg)
            }
        })
        if (canUninstall) {
            options.add("Uninstall" to {
                val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
                    data = Uri.parse("package:$pkgName")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(uninstallIntent)
            })
        }
        options.add("App Info" to {
            val infoIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkgName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(infoIntent)
        })
        options.add("Cancel" to {})

        val view = layoutInflater.inflate(R.layout.dialog_app_options, screenRoot, false)
        val sheet = view.findViewById<FrameLayout>(R.id.app_options_sheet)
        sheet.setBackgroundColor(Color.argb(102, 0, 0, 0))
        sheet.setOnClickListener { dismissAppOptions() }
        val rootLayout = view.findViewById<LinearLayout>(R.id.app_options_root)
        rootLayout.background = roundedBg(Color.WHITE, Color.BLACK, 2f, 2f)
        rootLayout.isClickable = true
        val pad = cqw(4f).roundToInt()
        rootLayout.setPadding(pad, pad, pad, pad)
        rootLayout.layoutParams = FrameLayout.LayoutParams(
            cqw(77.1f).roundToInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )

        val title = view.findViewById<TextView>(R.id.app_options_title)
        title.text = label
        setTextPx(title, 3.5f)
        title.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        title.setIncludeFontPadding(false)
        (title.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = cqw(1f).roundToInt()
            bottomMargin = cqw(3f).roundToInt()
            title.layoutParams = this
        }

        val buttonContainer = view.findViewById<LinearLayout>(R.id.app_options_buttons)
        for ((text, action) in options) {
            val button = Button(this)
            button.text = text
            button.isAllCaps = false
            button.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            button.setIncludeFontPadding(false)
            button.setTextColor(Color.BLACK)
            setTextPx(button, 3f)
            button.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            button.stateListAnimator = null
            button.background = null
            button.minWidth = 0
            button.minHeight = cqw(9f).roundToInt()
            button.setPadding(cqw(1f).roundToInt(), 0, cqw(1f).roundToInt(), 0)
            button.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            button.setOnClickListener {
                dismissAppOptions(refresh = false)
                action()
            }
            buttonContainer.addView(button)
        }

        dismissAppOptions(refresh = false)
        screenRoot.addView(view)
        appOptionsOverlay = view
    }

    private fun dismissAppOptions(refresh: Boolean = true) {
        val overlay = appOptionsOverlay ?: return
        screenRoot.removeView(overlay)
        appOptionsOverlay = null
        if (refresh) triggerEInkRefresh()
    }

    override fun onBackPressed() {
        if (appOptionsOverlay != null) {
            dismissAppOptions()
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    private fun renderPinnedApps() {
        pinnedContainer.removeAllViews()
        val filtering = ::searchEdit.isInitialized && searchEdit.text.isNotEmpty()
        val pinnedList = pinnedApps.mapNotNull { pkg -> allApps.find { it.activityInfo.packageName == pkg } }
        val showPinnedSection = PreferencesManager.showPinned && pinnedList.isNotEmpty() && !filtering
        pinnedScroll.visibility = if (showPinnedSection) View.VISIBLE else View.GONE
        pinnedHeadingRow.visibility = if (showPinnedSection) View.VISIBLE else View.GONE
        if (!showPinnedSection) return
        pinnedScroll.scrollTo(0, 0)

        val pm = packageManager
        val gap = cqw(1.6f).roundToInt()
        val contentWidth = resources.displayMetrics.widthPixels - cqw(2.5f) * 2f - cqw(2f) * 2f
        val chipWidth = (contentWidth * 0.32f).roundToInt()
        val chipHeight = cqw(10f).roundToInt()
        val iconSize = cqw(4.7f).roundToInt()
        val mode = PreferencesManager.iconMode
        val customFont = FontManager.loadCustomFont(this)

        var rowIndex = 0
        for (chunk in pinnedList.chunked(3)) {
            val rowView = LinearLayout(this)
            rowView.orientation = LinearLayout.HORIZONTAL
            rowView.gravity = Gravity.CENTER
            rowView.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (rowIndex > 0) topMargin = gap
            }
            rowIndex++
            chunk.forEachIndexed { idx, app ->
                val chip = layoutInflater.inflate(R.layout.item_pinned, rowView, false)
                val lp = LinearLayout.LayoutParams(chipWidth, chipHeight)
                if (idx > 0) lp.marginStart = gap
                chip.layoutParams = lp
                chip.background = roundedBg(Color.WHITE, Color.BLACK, 1.6f, 1.6f)
                chip.setPadding(cqw(1f).roundToInt(), 0, cqw(1f).roundToInt(), 0)

                val icon = chip.findViewById<ImageView>(R.id.icon)
                val label = chip.findViewById<TextView>(R.id.label)
                val inkColor = Color.BLACK
                label.text = app.loadLabel(pm)
                setTextPx(label, 2.7f)
                if (customFont != null) {
                    label.setTypeface(customFont, Typeface.BOLD)
                } else {
                    label.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                label.setTextColor(inkColor)
                label.setIncludeFontPadding(false)

                val drawable = if (mode == 0) null else IconProcessor.processIcon(
                    this, app.activityInfo.applicationInfo, mode, iconSize, inkColor
                )
                if (drawable != null) {
                    icon.setImageDrawable(drawable)
                    icon.visibility = View.VISIBLE
                    icon.layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                    icon.scaleType = ImageView.ScaleType.FIT_CENTER
                } else {
                    icon.visibility = View.GONE
                }
                (label.layoutParams as LinearLayout.LayoutParams).apply {
                    marginStart = if (drawable != null) cqw(1.3f).roundToInt() else 0
                    label.layoutParams = this
                }

                chip.setOnClickListener { launchApp(app) }
                chip.setOnLongClickListener {
                    showAppOptions(app)
                    true
                }
                rowView.addView(chip)
            }
            pinnedContainer.addView(rowView)
        }
        capPinnedHeight()
    }

    private fun capPinnedHeight() {
        pinnedScroll.post {
            val maxH = cqw(22f).roundToInt()
            val contentH = pinnedContainer.height
            val lp = pinnedScroll.layoutParams
            val target = if (contentH > maxH) maxH else ViewGroup.LayoutParams.WRAP_CONTENT
            if (lp.height != target) {
                lp.height = target
                pinnedScroll.layoutParams = lp
            }
        }
    }

    private fun prevPage() {
        if (currentPage > 1) {
            currentPage--
            renderPage()
        }
    }

    private fun nextPage() {
        if (currentPage < pages.size) {
            currentPage++
            renderPage()
        }
    }

    private fun swipeDown() {
        openNotifications()
    }

    private fun openNotifications() {
        Log.d("AnyHome", "openNotifications invoked")
        val a11y = com.right9code.anyhome.services.EInkAccessibilityService.instance
        if (a11y != null && a11y.openNotifications()) return
        try {
            val statusBarService = getSystemService("statusbar") ?: getSystemService(STATUS_BAR_SERVICE)
            val method = statusBarService.javaClass.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
        } catch (e: Exception) {
            Log.e("AnyHome", "expandNotificationsPanel failed, fallback to root", e)
            Executors.newSingleThreadExecutor().execute {
                try {
                    Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd statusbar expand-notifications 2>/dev/null || input swipe 250 5 250 700 200 2>/dev/null")).waitFor()
                } catch (e2: Exception) {
                    Log.e("AnyHome", "openNotifications root shell failed", e2)
                }
            }
        }
    }

    private fun openQuickSettings() {
        Log.d("AnyHome", "openQuickSettings invoked")
        try {
            val res = contentResolver.call(
                Uri.parse("content://com.xrz.sys.control.provider"),
                "showMenuControl",
                null,
                null
            )
            if (res != null) return
        } catch (e: Exception) {
            Log.d("AnyHome", "content call showMenuControl failed", e)
        }

        try {
            val res = contentResolver.call(
                Uri.parse("content://com.xrz.SettingProvider"),
                "setting_einkcenter",
                null,
                null
            )
            if (res != null) return
        } catch (e: Exception) {
            Log.d("AnyHome", "content call setting_einkcenter failed", e)
        }

        val a11y = com.right9code.anyhome.services.EInkAccessibilityService.instance
        if (a11y != null && a11y.openQuickSettings()) return

        Executors.newSingleThreadExecutor().execute {
            try {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "content call --uri content://com.xrz.sys.control.provider --method showMenuControl 2>/dev/null || cmd statusbar expand-settings 2>/dev/null")).waitFor()
            } catch (e2: Exception) {
                Log.e("AnyHome", "openQuickSettings root shell failed", e2)
            }
        }
    }

    private fun pct(value: Int): Int = Math.round(value * 100f / FrontlightController.MAX_VALUE)

    private fun handleLightBoundary(value: Int, warm: Boolean) {
        val atBoundary = value <= 0 || value >= FrontlightController.MAX_VALUE
        if (warm) {
            if (atBoundary && !warmBoundaryHit) {
                pageLabel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                warmBoundaryHit = true
            } else if (!atBoundary) {
                warmBoundaryHit = false
            }
        } else {
            if (atBoundary && !coldBoundaryHit) {
                pageLabel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                coldBoundaryHit = true
            } else if (!atBoundary) {
                coldBoundaryHit = false
            }
        }
    }

    private fun showLightHud(label: String, pct: Int, warmSide: Boolean) {
        val hud = lightHudView ?: createLightHud().also {
            lightHudView = it
            screenRoot.addView(it)
        }
        lightHudText?.text = "$label · $pct%"
        lightHudIcon?.setImageResource(if (warmSide) R.drawable.ic_sun else R.drawable.ic_snowflake)
        val barW = (lightHudBarMaxWidth * pct / 100f).roundToInt()
        lightHudBar?.layoutParams = LinearLayout.LayoutParams(
            barW.coerceAtLeast(0),
            cqw(1.5f).roundToInt()
        ).apply {
            topMargin = cqw(2f).roundToInt()
        }
        val lp = hud.layoutParams as FrameLayout.LayoutParams
        lp.gravity = Gravity.CENTER
        lp.leftMargin = 0
        lp.rightMargin = 0
        lp.topMargin = 0
        lp.bottomMargin = 0
        hud.layoutParams = lp
        hud.visibility = View.VISIBLE
        handler.removeCallbacks(hideLightHudRunnable)
        handler.postDelayed(hideLightHudRunnable, 1800L)
    }

    private fun createLightHud(): LinearLayout {
        val widthPx = resources.displayMetrics.widthPixels
        val heightPx = resources.displayMetrics.heightPixels
        val hudWidth = (widthPx * 0.48f).roundToInt()
        val pad = cqw(3f).roundToInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundedBg(Color.WHITE, Color.BLACK, 2f, 1.4f)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(
                hudWidth,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = LinearLayout.LayoutParams(cqw(5f).roundToInt(), cqw(5f).roundToInt()).apply {
                marginEnd = cqw(1.5f).roundToInt()
            }
        }
        val label = TextView(this).apply {
            setTextColor(Color.BLACK)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            setIncludeFontPadding(false)
        }
        setTextPx(label, 3.6f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        row.addView(icon)
        row.addView(label)
        val bar = View(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = LinearLayout.LayoutParams(0, cqw(1.5f).roundToInt()).apply {
                topMargin = cqw(2f).roundToInt()
            }
        }
        container.addView(row)
        container.addView(bar)
        lightHudIcon = icon
        lightHudText = label
        lightHudBar = bar
        lightHudBarMaxWidth = (hudWidth - 2 * pad).coerceAtLeast(1)
        return container
    }

    private fun showToast(msg: String, durationMs: Long = 1800L) {
        handler.removeCallbacks(hideToastRunnable)
        val tv = toastView ?: TextView(this).apply {
            setTextColor(Color.BLACK)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = roundedBg(Color.WHITE, Color.BLACK, 2f, 1.6f)
            gravity = Gravity.CENTER
            setIncludeFontPadding(false)
            isClickable = false
            isFocusable = false
            setPadding(cqw(3f).roundToInt(), cqw(1.8f).roundToInt(), cqw(3f).roundToInt(), cqw(1.8f).roundToInt())
        }.also {
            setTextPx(it, 3f)
            it.maxWidth = (resources.displayMetrics.widthPixels * 0.8f).roundToInt()
        }
        if (toastView == null) {
            toastView = tv
            val lp0 = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dpToPx(76).roundToInt()
            }
            screenRoot.addView(tv, lp0)
        }
        tv.text = msg
        tv.visibility = View.VISIBLE
        handler.postDelayed(hideToastRunnable, durationMs)
    }

    private fun setChevronDim(btn: ImageButton, dim: Boolean) {
        btn.alpha = 1f
        if (dim) btn.setColorFilter(disabledChevronColor) else btn.clearColorFilter()
    }

    private fun openSettings(extra: String? = null) {
        expectSettingsReturn = true
        val intent = Intent(this, SettingsActivity::class.java)
        if (extra != null) intent.putExtra(extra, true)
        startActivity(intent)
    }

    private fun swipeUp() {
        searchEdit.requestFocus()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.showSoftInput(searchEdit, 0)
    }

    private fun triggerEInkRefresh() {
        val overlay = View(this)
        overlay.setBackgroundColor(Color.BLACK)
        screenRoot.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        handler.postDelayed({
            overlay.setBackgroundColor(Color.WHITE)
            handler.postDelayed({
                screenRoot.removeView(overlay)
            }, 80)
        }, 80)
    }

    private fun isTapOnClock(e: MotionEvent): Boolean {
        val loc = IntArray(2)
        time.getLocationOnScreen(loc)
        val x = loc[0]
        val y = loc[1]
        return e.rawX >= x && e.rawX <= x + time.width && e.rawY >= y && e.rawY <= y + time.height
    }

    override fun onResume() {
        super.onResume()
        FrontlightController.refresh()
        if (PreferencesManager.kioskEnabled) {
            val now = SystemClock.elapsedRealtime()
            val timeSinceLastLaunch = now - lastKioskLaunch
            if (lastKioskLaunch > 0L && timeSinceLastLaunch < 2500L) {
                consecutiveQuickReturns++
                if (consecutiveQuickReturns >= 4) {
                    PreferencesManager.kioskEnabled = false
                    consecutiveQuickReturns = 0
                    showToast("Home App loop detected: Mode OFF", 3000L)
                }
            } else {
                consecutiveQuickReturns = 0
            }
        }

        if (PreferencesManager.kioskEnabled) {
            val pkg = PreferencesManager.kioskPackage
            if (!pkg.isNullOrEmpty()) {
                val pm = packageManager
                val intent = pm.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    lastKioskLaunch = SystemClock.elapsedRealtime()
                    startActivity(intent)
                    return
                }
            }
        }
        updateWifiIcon()
        loadApps()
        recalcPages()
        applySettings()
        renderPage()
        if (expectSettingsReturn) {
            expectSettingsReturn = false
            handler.postDelayed({
                if (!isFinishing && !isDestroyed) triggerEInkRefresh()
            }, 200)
        }
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val now = SystemClock.elapsedRealtime()
        if (now - lastHomeTapTime < 1500L) {
            homeTapCount++
        } else {
            homeTapCount = 1
        }
        lastHomeTapTime = now

        if (PreferencesManager.kioskEnabled) {
            if (homeTapCount >= 5) {
                homeTapCount = 0
                PreferencesManager.kioskEnabled = false
                showToast("Home App mode OFF")
            }
        } else {
            // Launcher mode: pressing Home returns to first page and clears search
            dismissAppOptions()
            if (currentPage != 1) {
                currentPage = 1
                renderPage()
            }
            if (searchEdit.text.isNotEmpty()) {
                searchEdit.setText("")
            }
        }
    }

    private fun toggleKioskMode() {
        if (PreferencesManager.kioskEnabled) {
            PreferencesManager.kioskEnabled = false
            showToast("Home App mode OFF")
        } else {
            val pkg = PreferencesManager.kioskPackage
            if (pkg != null) {
                PreferencesManager.kioskEnabled = true
                val pm = packageManager
                val intent = pm.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    startActivity(intent)
                }
                showToast("Home App mode ON")
            } else {
                openSettings("EXTRA_PICK_KIOSK")
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (PreferencesManager.volumeNav) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                        prevPage()
                        return true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        nextPage()
                        return true
                    }
                }
            } else if (event.action == KeyEvent.ACTION_UP) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_PAGE_UP,
                    KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun dpToPx(dp: Int): Float {
        return dp * resources.displayMetrics.density
    }

    companion object {
        private const val MAX_LIGHT = 255f

        var instance: MainActivity? = null
            private set
    }
}
