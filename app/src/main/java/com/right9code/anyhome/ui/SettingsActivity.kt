package com.right9code.anyhome.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.right9code.anyhome.R
import com.right9code.anyhome.data.PreferencesManager
import com.right9code.anyhome.engine.FontManager
import com.right9code.anyhome.engine.IconProcessor
import kotlin.math.max
import kotlin.math.roundToInt

class SettingsActivity : Activity() {

    private lateinit var settingsRoot: LinearLayout
    private lateinit var settingsBar: LinearLayout
    private lateinit var settingsBarTitle: TextView
    private lateinit var settingsDoneBtn: LinearLayout
    private lateinit var settingsDoneText: TextView
    private lateinit var settingsDoneIcon: ImageView
    private lateinit var settingsBarLine: View
    private lateinit var settingsScroll: ScrollView
    private lateinit var settingsContent: LinearLayout

    private lateinit var layoutHeading: LinearLayout
    private lateinit var rowColumns: LinearLayout
    private lateinit var rowRows: LinearLayout
    private lateinit var rowSize: LinearLayout
    private lateinit var colsStep: LinearLayout
    private lateinit var rowsStep: LinearLayout
    private lateinit var sizeStep: LinearLayout
    private lateinit var colsMinus: ImageButton
    private lateinit var colsValue: TextView
    private lateinit var colsPlus: ImageButton
    private lateinit var rowsMinus: ImageButton
    private lateinit var rowsValue: TextView
    private lateinit var rowsPlus: ImageButton
    private lateinit var sizeMinus: ImageButton
    private lateinit var sizeValue: TextView
    private lateinit var sizePercent: TextView
    private lateinit var sizePlus: ImageButton
    private lateinit var iconModeLabel: TextView

    private lateinit var settingsIconMode: RadioGroup
    private lateinit var iconText: RadioButton
    private lateinit var iconMonogram: RadioButton
    private lateinit var iconSystem: RadioButton
    private lateinit var settingsShape: RadioGroup
    private lateinit var shapeCircle: RadioButton
    private lateinit var shapeSquircle: RadioButton
    private lateinit var shapeSquare: RadioButton

    private lateinit var settingsShowPinned: CheckBox
    private lateinit var settingsShowNav: CheckBox
    private lateinit var settingsShowSearch: CheckBox
    private lateinit var settingsTime24h: CheckBox
    private lateinit var settingsShowBorders: CheckBox
    private lateinit var settingsVolumeNav: CheckBox

    private lateinit var settingsPair: LinearLayout
    private lateinit var pickKioskBtn: Button
    private lateinit var pickFontBtn: Button
    private lateinit var gestureTitle: TextView
    private lateinit var btnGesturePageTriple: Button
    private lateinit var btnGesturePrevLong: Button
    private lateinit var btnGestureNextLong: Button
    private lateinit var btnGestureTimeLong: Button
    private lateinit var btnGestureSettingsLong: Button
    private lateinit var settingsVersion: TextView
    private lateinit var settingsGithubLink: TextView

    private val cqwUnit: Float
        get() = resources.displayMetrics.widthPixels / 91.8f

    private fun cqw(value: Float): Float = value * cqwUnit
    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun setTextPx(view: TextView, cqwValue: Float) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, cqw(cqwValue))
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PreferencesManager.init(this)
        setContentView(R.layout.activity_settings)
        setupFullScreen()

        bindViews()
        applyPreviewTheme()
        setupLauncherTab()
    }

    private fun setupFullScreen() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.decorView.post {
                window.insetsController?.let { controller ->
                controller.hide(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.navigationBars())
                    controller.systemBarsBehavior =
                        android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
        }
    }

    private fun bindViews() {
        settingsRoot = findViewById(R.id.settings_root)
        settingsBar = findViewById(R.id.settings_bar)
        settingsBarTitle = findViewById(R.id.settings_bar_title)
        settingsDoneBtn = findViewById(R.id.settings_done_btn)
        settingsDoneText = findViewById(R.id.settings_done_text)
        settingsDoneIcon = findViewById(R.id.settings_done_icon)
        settingsBarLine = findViewById(R.id.settings_bar_line)
        settingsScroll = findViewById(R.id.settings_scroll)
        settingsContent = findViewById(R.id.settings_content)

        layoutHeading = findViewById(R.id.settings_layout_heading)
        rowColumns = findViewById(R.id.row_columns)
        rowRows = findViewById(R.id.row_rows)
        rowSize = findViewById(R.id.row_size)
        colsStep = findViewById(R.id.cols_step)
        rowsStep = findViewById(R.id.rows_step)
        sizeStep = findViewById(R.id.size_step)
        colsMinus = findViewById(R.id.cols_minus)
        colsValue = findViewById(R.id.cols_value)
        colsPlus = findViewById(R.id.cols_plus)
        rowsMinus = findViewById(R.id.rows_minus)
        rowsValue = findViewById(R.id.rows_value)
        rowsPlus = findViewById(R.id.rows_plus)
        sizeMinus = findViewById(R.id.size_minus)
        sizeValue = findViewById(R.id.size_value)
        sizePercent = findViewById(R.id.size_percent)
        sizePlus = findViewById(R.id.size_plus)
        iconModeLabel = findViewById(R.id.icon_mode_label)

        settingsIconMode = findViewById(R.id.settings_icon_mode)
        iconText = findViewById(R.id.icon_text)
        iconMonogram = findViewById(R.id.icon_monogram)
        iconSystem = findViewById(R.id.icon_system)
        settingsShape = findViewById(R.id.settings_shape)
        shapeCircle = findViewById(R.id.shape_circle)
        shapeSquircle = findViewById(R.id.shape_squircle)
        shapeSquare = findViewById(R.id.shape_square)

        settingsShowPinned = findViewById(R.id.settings_show_pinned)
        settingsShowNav = findViewById(R.id.settings_show_nav)
        settingsShowSearch = findViewById(R.id.settings_show_search)
        settingsTime24h = findViewById(R.id.settings_time_24h)
        settingsShowBorders = findViewById(R.id.settings_show_borders)
        settingsVolumeNav = findViewById(R.id.settings_volume_nav)

        settingsPair = findViewById(R.id.settings_pair)
        pickKioskBtn = findViewById(R.id.pick_kiosk_btn)
        pickFontBtn = findViewById(R.id.pick_font_btn)
        gestureTitle = findViewById(R.id.gesture_title)
        btnGesturePageTriple = findViewById(R.id.btn_gesture_page_triple)
        btnGesturePrevLong = findViewById(R.id.btn_gesture_prev_long)
        btnGestureNextLong = findViewById(R.id.btn_gesture_next_long)
        btnGestureTimeLong = findViewById(R.id.btn_gesture_time_long)
        btnGestureSettingsLong = findViewById(R.id.btn_gesture_settings_long)
        settingsVersion = findViewById(R.id.settings_version)
        settingsGithubLink = findViewById(R.id.settings_github_link)
    }

    private fun applyPreviewTheme() {
        settingsRoot.setBackgroundColor(Color.WHITE)
        val sidePad = cqw(4f).roundToInt()
        settingsRoot.setPadding(sidePad, 0, sidePad, 0)

        // Sticky bar
        settingsBar.setPadding(0, cqw(4.2f).roundToInt(), 0, cqw(4.2f).roundToInt())
        settingsBar.gravity = Gravity.CENTER_VERTICAL
        settingsBarTitle.setTextColor(Color.BLACK)
        settingsBarTitle.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        setTextPx(settingsBarTitle, 5f)
        settingsBarTitle.setIncludeFontPadding(false)
        settingsDoneBtn.minimumHeight = cqw(6f).roundToInt()
        settingsDoneBtn.setPadding(cqw(2f).roundToInt(), 0, cqw(2f).roundToInt(), 0)
        settingsDoneBtn.gravity = Gravity.CENTER_VERTICAL
        settingsDoneText.setTextColor(Color.BLACK)
        settingsDoneText.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextPx(settingsDoneText, 3f)
        settingsDoneText.setIncludeFontPadding(false)
        val checkSize = cqw(4f).roundToInt()
        settingsDoneIcon.layoutParams = LinearLayout.LayoutParams(checkSize, checkSize).apply {
            marginStart = cqw(1.3f).roundToInt()
        }
        settingsDoneIcon.scaleType = ImageView.ScaleType.FIT_CENTER
        settingsBarLine.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            max(1, dp(2f).roundToInt())
        )
        settingsBarLine.setBackgroundColor(Color.BLACK)

        // Scroll content
        settingsContent.setPadding(0, 0, 0, cqw(3f).roundToInt())

        // Layout heading
        (layoutHeading.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = cqw(4.2f).roundToInt()
            bottomMargin = cqw(2.1f).roundToInt()
            layoutHeading.layoutParams = this
        }
        val headingText = layoutHeading.getChildAt(0) as TextView
        val headingLine = layoutHeading.getChildAt(1) as View
        headingText.setTextColor(Color.BLACK)
        headingText.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextPx(headingText, 2.35f)
        headingText.letterSpacing = 0.34f / 2.35f
        headingText.isAllCaps = true
        headingText.setIncludeFontPadding(false)
        (headingLine.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(2f).roundToInt()
            height = max(1, dp(1f).roundToInt())
            headingLine.layoutParams = this
        }
        headingLine.setBackgroundColor(Color.BLACK)

        // Stepper rows
        setupStepperRow(rowColumns, colsStep, colsMinus, colsValue, colsPlus, false)
        setupStepperRow(rowRows, rowsStep, rowsMinus, rowsValue, rowsPlus, false)
        setupStepperRow(rowSize, sizeStep, sizeMinus, sizeValue, sizePlus, true)

        // Icon mode
        setTextPx(iconModeLabel, 3f)
        iconModeLabel.setTextColor(Color.BLACK)
        iconModeLabel.setIncludeFontPadding(false)
        (iconModeLabel.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = cqw(1f).roundToInt()
            iconModeLabel.layoutParams = this
        }
        setupRadioGroup(settingsIconMode, listOf(iconText, iconMonogram, iconSystem))
        setupRadioGroup(settingsShape, listOf(shapeCircle, shapeSquircle, shapeSquare))

        // Toggle checkboxes
        for (cb in listOf(settingsShowPinned, settingsShowNav, settingsShowSearch, settingsShowBorders, settingsVolumeNav)) {
            setTextPx(cb, 3f)
            cb.setTextColor(Color.BLACK)
            cb.minimumHeight = cqw(6f).roundToInt()
            cb.setIncludeFontPadding(false)
            cb.setPadding(0, 0, 0, 0)
            cb.buttonTintList = android.content.res.ColorStateList.valueOf(Color.BLACK)
            (cb.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = cqw(1.3f).roundToInt()
                bottomMargin = cqw(1.3f).roundToInt()
                cb.layoutParams = this
            }
        }

        // Select Home App / Pick Font File pair
        (settingsPair.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = 0
            bottomMargin = 0
            settingsPair.layoutParams = this
        }
        setupPairButton(pickKioskBtn)
        setupPairButton(pickFontBtn)
        (pickFontBtn.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = cqw(1.4f).roundToInt()
            pickFontBtn.layoutParams = this
        }

        // Gesture section
        (gestureTitle.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = cqw(4f).roundToInt()
            bottomMargin = cqw(2f).roundToInt()
            gestureTitle.layoutParams = this
        }
        gestureTitle.setTextColor(Color.BLACK)
        gestureTitle.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextPx(gestureTitle, 3f)
        gestureTitle.setIncludeFontPadding(false)

        for (btn in listOf(
            btnGesturePageTriple, btnGesturePrevLong, btnGestureNextLong, btnGestureTimeLong, btnGestureSettingsLong
        )) {
            setupBindingButton(btn)
        }

        // Footer version + link
        (settingsVersion.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = cqw(4f).roundToInt()
            bottomMargin = cqw(2f).roundToInt()
            settingsVersion.layoutParams = this
        }
        setTextPx(settingsVersion, 2.5f)
        settingsVersion.setTextColor(Color.BLACK)
        settingsVersion.gravity = Gravity.CENTER
        settingsVersion.setIncludeFontPadding(false)

        (settingsGithubLink.layoutParams as LinearLayout.LayoutParams).apply {
            bottomMargin = cqw(1f).roundToInt()
            settingsGithubLink.layoutParams = this
        }
        setTextPx(settingsGithubLink, 2.5f)
        settingsGithubLink.setTextColor(Color.BLACK)
        settingsGithubLink.gravity = Gravity.CENTER
        settingsGithubLink.setIncludeFontPadding(false)
    }

    private fun setupStepperRow(
        row: LinearLayout,
        step: LinearLayout,
        minus: ImageButton,
        value: TextView,
        plus: ImageButton,
        withPercent: Boolean
    ) {
        row.minimumHeight = cqw(9f).roundToInt()
        row.gravity = Gravity.CENTER_VERTICAL
        val label = row.getChildAt(0) as TextView
        setTextPx(label, 3f)
        label.setTextColor(Color.BLACK)
        label.setIncludeFontPadding(false)

        val stepHeight = cqw(7f).roundToInt()
        step.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            stepHeight
        )
        step.setBackground(roundedBg(Color.WHITE, Color.BLACK, 1.5f, 1f))
        step.gravity = Gravity.CENTER_VERTICAL

        val btnWidth = cqw(8f).roundToInt()
        val iconPad = cqw(2f).roundToInt()
        for (btn in listOf(minus, plus)) {
            btn.layoutParams = LinearLayout.LayoutParams(btnWidth, LinearLayout.LayoutParams.MATCH_PARENT)
            btn.scaleType = ImageView.ScaleType.FIT_CENTER
            btn.setPadding(iconPad, iconPad, iconPad, iconPad)
        }
        value.layoutParams = LinearLayout.LayoutParams(cqw(9.9f).roundToInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        value.gravity = Gravity.CENTER
        value.setTextColor(Color.BLACK)
        setTextPx(value, 3f)
        value.setIncludeFontPadding(false)
        if (withPercent) {
            val percent = findViewById<TextView>(R.id.size_percent)
            percent.setTextColor(Color.BLACK)
            setTextPx(percent, 3f)
            percent.setIncludeFontPadding(false)
            percent.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = cqw(0.6f).roundToInt()
            }
        }
    }

    private fun setupRadioGroup(group: RadioGroup, radios: List<RadioButton>) {
        group.setPadding(0, 0, 0, 0)
        for (rb in radios) {
            rb.setTextColor(Color.BLACK)
            setTextPx(rb, 3f)
            rb.setIncludeFontPadding(false)
            rb.buttonTintList = android.content.res.ColorStateList.valueOf(Color.BLACK)
            rb.minimumHeight = cqw(6f).roundToInt()
            rb.setPadding(0, 0, 0, 0)
            (rb.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = cqw(1.8f).roundToInt()
                bottomMargin = cqw(1.8f).roundToInt()
                rb.layoutParams = this
            }
        }
    }

    private fun setupPairButton(btn: Button) {
        btn.isAllCaps = false
        btn.stateListAnimator = null
        btn.gravity = Gravity.CENTER
        btn.setTextColor(Color.BLACK)
        btn.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextPx(btn, 2.7f)
        btn.setIncludeFontPadding(false)
        btn.minWidth = 0
        btn.minHeight = 0
        btn.layoutParams = LinearLayout.LayoutParams(0, cqw(10f).roundToInt(), 1f)
        btn.setPadding(cqw(1.4f).roundToInt(), 0, cqw(1.4f).roundToInt(), 0)
        btn.background = roundedBg(Color.WHITE, Color.BLACK, 1.5f, 1f)
    }

    private fun setupBindingButton(btn: Button) {
        btn.isAllCaps = false
        btn.stateListAnimator = null
        btn.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        btn.setTextColor(Color.BLACK)
        btn.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextPx(btn, 2.7f)
        btn.setIncludeFontPadding(false)
        btn.minWidth = 0
        btn.minHeight = 0
        btn.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            cqw(9.6f).roundToInt()
        ).apply {
            topMargin = cqw(1f).roundToInt()
            bottomMargin = cqw(1f).roundToInt()
        }
        btn.setPadding(cqw(1.4f).roundToInt(), 0, cqw(1.4f).roundToInt(), 0)
        btn.background = roundedBg(Color.WHITE, Color.BLACK, 1.5f, 1f)
    }

    private fun setupLauncherTab() {
        settingsVersion.text = "AnyHome v0.0.4-alpha • by right9code"
        pickKioskBtn.text = getAppLabel(PreferencesManager.kioskPackage)?.let { "Home: $it" } ?: "Select Home App"

        settingsGithubLink.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/right9code/AnyHome/releases"))
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "https://github.com/right9code/AnyHome", Toast.LENGTH_SHORT).show()
            }
        }

        updateStepperValues()

        when (PreferencesManager.monogramShape) {
            1 -> shapeSquircle.isChecked = true
            2 -> shapeSquare.isChecked = true
            else -> shapeCircle.isChecked = true
        }

        when (PreferencesManager.iconMode) {
            0 -> iconText.isChecked = true
            1 -> iconMonogram.isChecked = true
            2 -> iconSystem.isChecked = true
        }
        settingsShape.visibility = if (PreferencesManager.iconMode == 1) View.VISIBLE else View.GONE

        settingsShowPinned.isChecked = PreferencesManager.showPinned
        settingsShowNav.isChecked = PreferencesManager.showNav
        settingsShowSearch.isChecked = PreferencesManager.showSearch
        settingsTime24h.isChecked = PreferencesManager.time24Hour
        settingsShowBorders.isChecked = PreferencesManager.showBorders
        settingsVolumeNav.isChecked = PreferencesManager.volumeNav

        setupGestureButtons()

        settingsDoneBtn.setOnClickListener {
            finish()
        }

        colsMinus.setOnClickListener {
            PreferencesManager.cols = (PreferencesManager.cols - 1).coerceIn(1, 5)
            updateStepperValues()
        }
        colsPlus.setOnClickListener {
            PreferencesManager.cols = (PreferencesManager.cols + 1).coerceIn(1, 5)
            updateStepperValues()
        }
        rowsMinus.setOnClickListener {
            PreferencesManager.rows = (PreferencesManager.rows - 1).coerceIn(1, 8)
            updateStepperValues()
        }
        rowsPlus.setOnClickListener {
            PreferencesManager.rows = (PreferencesManager.rows + 1).coerceIn(1, 8)
            updateStepperValues()
        }
        sizeMinus.setOnClickListener {
            PreferencesManager.labelSize = (PreferencesManager.labelSize - 10).coerceIn(80, 130)
            updateStepperValues()
        }
        sizePlus.setOnClickListener {
            PreferencesManager.labelSize = (PreferencesManager.labelSize + 10).coerceIn(80, 130)
            updateStepperValues()
        }

        settingsShape.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.shape_squircle -> PreferencesManager.monogramShape = 1
                R.id.shape_square -> PreferencesManager.monogramShape = 2
                else -> PreferencesManager.monogramShape = 0
            }
        }

        settingsIconMode.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.icon_text -> PreferencesManager.iconMode = 0
                R.id.icon_monogram -> PreferencesManager.iconMode = 1
                R.id.icon_system -> PreferencesManager.iconMode = 2
            }
            settingsShape.visibility = if (PreferencesManager.iconMode == 1) View.VISIBLE else View.GONE
        }

        settingsShowPinned.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.showPinned = isChecked
        }
        settingsShowNav.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.showNav = isChecked
        }
        settingsShowSearch.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.showSearch = isChecked
        }
        settingsTime24h.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.time24Hour = isChecked
        }
        settingsShowBorders.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.showBorders = isChecked
        }
        settingsVolumeNav.setOnCheckedChangeListener { _, isChecked ->
            PreferencesManager.volumeNav = isChecked
        }

        pickKioskBtn.setOnClickListener {
            showKioskPicker()
        }

        pickFontBtn.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf"))
            }
            startActivityForResult(intent, REQUEST_FONT_PICK)
        }

        if (intent.getBooleanExtra("EXTRA_PICK_KIOSK", false)) {
            showKioskPicker()
        }
    }

    private fun updateStepperValues() {
        colsValue.text = PreferencesManager.cols.toString()
        rowsValue.text = PreferencesManager.rows.toString()
        sizeValue.text = PreferencesManager.labelSize.toString()
    }

    private fun showKioskPicker() {
        val pm = packageManager
        val apps = mutableListOf<ResolveInfo>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }

        try {
            val launcherApps = getSystemService("launcher") as LauncherApps?
            launcherApps?.getActivityList(null, android.os.Process.myUserHandle())?.forEach { info ->
                val resolve = ResolveInfo()
                resolve.activityInfo = pm.getActivityInfo(info.componentName, PackageManager.MATCH_ALL)
                resolve.resolvePackageName = info.componentName.packageName
                apps.add(resolve)
            }
        } catch (e: Exception) {
            Log.w("AnyHome", "LauncherApps discovery failed", e)
        }

        if (apps.isEmpty()) {
            apps.addAll(pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL))
        }

        apps.sortBy { it.loadLabel(pm).toString().lowercase() }
        Log.d("AnyHome", "kioskPicker apps=${apps.size}")

        if (apps.isEmpty()) {
            Toast.makeText(this, "No apps found", Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val scrollContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scrollView = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            addView(scrollContainer)
        }

        container.addView(scrollView)

        for (app in apps) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.HORIZONTAL
            item.setPadding(16, 16, 16, 16)

            val iconView = ImageView(this)
            val iconSize = (48 * resources.displayMetrics.density).toInt()
            iconView.layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
            val icon = IconProcessor.processIcon(this, app.activityInfo.applicationInfo, PreferencesManager.iconMode)
            if (icon != null) {
                iconView.setImageDrawable(icon)
            } else {
                iconView.visibility = View.GONE
            }

            val label = TextView(this).apply {
                text = app.loadLabel(pm)
                setPadding(16, 0, 0, 0)
                textSize = 16f
                setTextColor(resources.getColor(android.R.color.black, null))
            }

            item.addView(iconView)
            item.addView(label)

            item.setOnClickListener {
                PreferencesManager.kioskPackage = app.activityInfo.packageName
                PreferencesManager.kioskEnabled = true
                finish()
            }

            scrollContainer.addView(item)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.pick_kiosk_app)
            .setView(container)
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data == null) return
        when (requestCode) {
            REQUEST_FONT_PICK -> {
                val uri = data.data ?: return
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (FontManager.streamFontToCache(this, uri)) {
                    // success
                }
            }
        }
    }

    private fun getAppLabel(pkg: String?): String? {
        if (pkg.isNullOrEmpty()) return null
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    private fun getActionName(actionId: Int, appPkg: String?): String {
        return when (actionId) {
            PreferencesManager.ACTION_TOGGLE_FRONTLIGHT -> "Toggle Frontlight (On/Off)"
            PreferencesManager.ACTION_NOTIFICATION_SHADE -> "Open Notification Shade"
            PreferencesManager.ACTION_CONTROL_CENTER -> "Open Control Center / Quick Settings"
            PreferencesManager.ACTION_REFRESH_SCREEN -> "Refresh E-Ink Display"
            PreferencesManager.ACTION_LAUNCHER_SETTINGS -> "Open Launcher Settings"
            PreferencesManager.ACTION_SYSTEM_SETTINGS -> "Open Android System Settings"
            PreferencesManager.ACTION_LAUNCH_APP -> "Launch: ${getAppLabel(appPkg) ?: "App"}"
            else -> "None"
        }
    }

    private fun setupGestureButtons() {
        updateGestureLabels()

        val actionOptions = arrayOf(
            "Toggle Frontlight (On/Off)",
            "Open Notification Shade",
            "Open Control Center / Quick Settings",
            "Open Android System Settings",
            "Refresh E-Ink Display",
            "Open Launcher Settings",
            "Launch Installed App…",
            "None"
        )
        val actionIds = intArrayOf(
            PreferencesManager.ACTION_TOGGLE_FRONTLIGHT,
            PreferencesManager.ACTION_NOTIFICATION_SHADE,
            PreferencesManager.ACTION_CONTROL_CENTER,
            PreferencesManager.ACTION_SYSTEM_SETTINGS,
            PreferencesManager.ACTION_REFRESH_SCREEN,
            PreferencesManager.ACTION_LAUNCHER_SETTINGS,
            PreferencesManager.ACTION_LAUNCH_APP,
            PreferencesManager.ACTION_NONE
        )

        btnGesturePageTriple.setOnClickListener {
            showActionSelector("Page Number Triple-Tap", actionOptions, actionIds,
                onActionSelected = { chosenId ->
                    PreferencesManager.actionPageTriple = chosenId
                    PreferencesManager.actionPageTriplePkg = null
                    updateGestureLabels()
                },
                onAppPick = { pkg ->
                    PreferencesManager.actionPageTriple = PreferencesManager.ACTION_LAUNCH_APP
                    PreferencesManager.actionPageTriplePkg = pkg
                    updateGestureLabels()
                }
            )
        }

        btnGesturePrevLong.setOnClickListener {
            showActionSelector("PREV Button Long-Press", actionOptions, actionIds,
                onActionSelected = { chosenId ->
                    PreferencesManager.actionPrevLong = chosenId
                    PreferencesManager.actionPrevLongPkg = null
                    updateGestureLabels()
                },
                onAppPick = { pkg ->
                    PreferencesManager.actionPrevLong = PreferencesManager.ACTION_LAUNCH_APP
                    PreferencesManager.actionPrevLongPkg = pkg
                    updateGestureLabels()
                }
            )
        }

        btnGestureNextLong.setOnClickListener {
            showActionSelector("NEXT Button Long-Press", actionOptions, actionIds,
                onActionSelected = { chosenId ->
                    PreferencesManager.actionNextLong = chosenId
                    PreferencesManager.actionNextLongPkg = null
                    updateGestureLabels()
                },
                onAppPick = { pkg ->
                    PreferencesManager.actionNextLong = PreferencesManager.ACTION_LAUNCH_APP
                    PreferencesManager.actionNextLongPkg = pkg
                    updateGestureLabels()
                }
            )
        }

        btnGestureTimeLong.setOnClickListener {
            showActionSelector("Time Widget Long-Press", actionOptions, actionIds,
                onActionSelected = { chosenId ->
                    PreferencesManager.actionTimeLong = chosenId
                    PreferencesManager.actionTimeLongPkg = null
                    updateGestureLabels()
                },
                onAppPick = { pkg ->
                    PreferencesManager.actionTimeLong = PreferencesManager.ACTION_LAUNCH_APP
                    PreferencesManager.actionTimeLongPkg = pkg
                    updateGestureLabels()
                }
            )
        }

        btnGestureSettingsLong.setOnClickListener {
            showActionSelector("Settings Icon Long-Press", actionOptions, actionIds,
                onActionSelected = { chosenId ->
                    PreferencesManager.actionSettingsLong = chosenId
                    PreferencesManager.actionSettingsLongPkg = null
                    updateGestureLabels()
                },
                onAppPick = { pkg ->
                    PreferencesManager.actionSettingsLong = PreferencesManager.ACTION_LAUNCH_APP
                    PreferencesManager.actionSettingsLongPkg = pkg
                    updateGestureLabels()
                }
            )
        }
    }

    private fun updateGestureLabels() {
        btnGesturePageTriple.text = "Page 3-Tap: ${getActionName(PreferencesManager.actionPageTriple, PreferencesManager.actionPageTriplePkg)}"
        btnGesturePrevLong.text = "PREV Long-Press: ${getActionName(PreferencesManager.actionPrevLong, PreferencesManager.actionPrevLongPkg)}"
        btnGestureNextLong.text = "NEXT Long-Press: ${getActionName(PreferencesManager.actionNextLong, PreferencesManager.actionNextLongPkg)}"
        btnGestureTimeLong.text = "Time Long-Press: ${getActionName(PreferencesManager.actionTimeLong, PreferencesManager.actionTimeLongPkg)}"
        btnGestureSettingsLong.text = "Gear Long-Press: ${getActionName(PreferencesManager.actionSettingsLong, PreferencesManager.actionSettingsLongPkg)}"
    }

    private fun showActionSelector(
        title: String,
        options: Array<String>,
        ids: IntArray,
        onActionSelected: (Int) -> Unit,
        onAppPick: (String) -> Unit
    ) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(options) { dialog, which ->
                val chosenId = ids[which]
                if (chosenId == PreferencesManager.ACTION_LAUNCH_APP) {
                    dialog.dismiss()
                    showAppPickerForGesture(title, onAppPick)
                } else {
                    onActionSelected(chosenId)
                    dialog.dismiss()
                }
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showAppPickerForGesture(title: String, onAppSelected: (String) -> Unit) {
        val pm = packageManager
        val apps = mutableListOf<ResolveInfo>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }

        try {
            val launcherApps = getSystemService("launcher") as LauncherApps?
            launcherApps?.getActivityList(null, android.os.Process.myUserHandle())?.forEach { info ->
                val resolve = ResolveInfo()
                resolve.activityInfo = pm.getActivityInfo(info.componentName, PackageManager.MATCH_ALL)
                resolve.resolvePackageName = info.componentName.packageName
                apps.add(resolve)
            }
        } catch (e: Exception) {
            Log.w("AnyHome", "LauncherApps discovery failed", e)
        }

        if (apps.isEmpty()) {
            apps.addAll(pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL))
        }

        apps.sortBy { it.loadLabel(pm).toString().lowercase() }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val scrollContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scrollView = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            addView(scrollContainer)
        }

        container.addView(scrollView)

        var dialogRef: AlertDialog? = null

        for (app in apps) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(16, 16, 16, 16)
            }

            val iconView = ImageView(this).apply {
                val iconSize = (48 * resources.displayMetrics.density).toInt()
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                val icon = IconProcessor.processIcon(this@SettingsActivity, app.activityInfo.applicationInfo, PreferencesManager.iconMode)
                if (icon != null) {
                    setImageDrawable(icon)
                } else {
                    visibility = View.GONE
                }
            }

            val label = TextView(this).apply {
                text = app.loadLabel(pm)
                setPadding(16, 0, 0, 0)
                textSize = 16f
                setTextColor(resources.getColor(android.R.color.black, null))
            }

            item.addView(iconView)
            item.addView(label)

            item.setOnClickListener {
                onAppSelected(app.activityInfo.packageName)
                dialogRef?.dismiss()
            }

            scrollContainer.addView(item)
        }

        dialogRef = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(container)
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    companion object {
        const val REQUEST_KIOSK_PICK = 1001
        const val REQUEST_FONT_PICK = 1002
    }
}
