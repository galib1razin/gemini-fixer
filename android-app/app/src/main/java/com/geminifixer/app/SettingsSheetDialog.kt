package com.geminifixer.app

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import java.io.File
import java.util.Locale

class SettingsSheetDialog(
    context: Context,
    initialSettings: FixerSettings,
    private val hasDeviceBiometrics: Boolean,
    private val appVersionName: String,
    private val onSettingsUpdated: (FixerSettings) -> Unit,
    private val onRequestFontImport: (target: String) -> Unit,
    private val onReloadGemini: () -> Unit,
    private val onNewChat: () -> Unit,
    private val onCheckForUpdates: () -> Unit
) : Dialog(context, R.style.Theme_GeminiFixer_SheetDialog) {

    private var state: FixerSettings = initialSettings

    private lateinit var switchEnabled: SwitchCompat
    private lateinit var controlsContainer: LinearLayout
    private lateinit var btnThemeDefault: TextView
    private lateinit var btnThemeSepia: TextView
    private lateinit var btnThemeMidnight: TextView

    private lateinit var btnPickEnFont: TextView
    private lateinit var btnImportEnFont: TextView
    private lateinit var seekEnSize: SeekBar
    private lateinit var txtEnSize: TextView

    private lateinit var btnPickBnFont: TextView
    private lateinit var btnImportBnFont: TextView
    private lateinit var seekBnSize: SeekBar
    private lateinit var txtBnSize: TextView

    private lateinit var seekLineHeight: SeekBar
    private lateinit var txtLineHeight: TextView

    private lateinit var seekLockTimeout: SeekBar
    private lateinit var txtLockTimeout: TextView
    private lateinit var txtLockHint: TextView

    private lateinit var previewBox: LinearLayout
    private lateinit var txtPreviewLabel: TextView
    private lateinit var txtPreviewSample: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_settings)

        window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
        }
        setCancelable(true)
        setCanceledOnTouchOutside(true)

        switchEnabled = findViewById(R.id.switch_enabled)
        controlsContainer = findViewById(R.id.controls_container)
        btnThemeDefault = findViewById(R.id.btn_theme_default)
        btnThemeSepia = findViewById(R.id.btn_theme_sepia)
        btnThemeMidnight = findViewById(R.id.btn_theme_midnight)

        btnPickEnFont = findViewById(R.id.btn_pick_en_font)
        btnImportEnFont = findViewById(R.id.btn_import_en_font)
        seekEnSize = findViewById(R.id.seek_en_size)
        txtEnSize = findViewById(R.id.txt_en_size)

        btnPickBnFont = findViewById(R.id.btn_pick_bn_font)
        btnImportBnFont = findViewById(R.id.btn_import_bn_font)
        seekBnSize = findViewById(R.id.seek_bn_size)
        txtBnSize = findViewById(R.id.txt_bn_size)

        seekLineHeight = findViewById(R.id.seek_line_height)
        txtLineHeight = findViewById(R.id.txt_line_height)

        seekLockTimeout = findViewById(R.id.seek_lock_timeout)
        txtLockTimeout = findViewById(R.id.txt_lock_timeout)
        txtLockHint = findViewById(R.id.txt_lock_hint)
        seekLockTimeout.max = FixerSettings.LOCK_TIMEOUT_OPTIONS.lastIndex

        previewBox = findViewById(R.id.preview_box)
        txtPreviewLabel = findViewById(R.id.txt_preview_label)
        txtPreviewSample = findViewById(R.id.txt_preview_sample)

        bindListeners()
        renderUI()
    }

    fun syncFromSettings(updated: FixerSettings) {
        state = updated
        if (isShowing) {
            renderUI()
        }
    }

    private fun updateState(newState: FixerSettings) {
        state = newState
        renderUI()
        onSettingsUpdated(state)
    }

    private fun bindListeners() {
        findViewById<TextView>(R.id.btn_close_sheet).setOnClickListener {
            dismiss()
        }

        switchEnabled.setOnCheckedChangeListener { _, isChecked ->
            if (state.enabled != isChecked) {
                updateState(state.copy(enabled = isChecked))
            }
        }

        btnThemeDefault.setOnClickListener { updateState(state.copy(theme = "default")) }
        btnThemeSepia.setOnClickListener { updateState(state.copy(theme = "sepia")) }
        btnThemeMidnight.setOnClickListener { updateState(state.copy(theme = "midnight")) }

        btnPickEnFont.setOnClickListener { showFontPicker(isBangla = false) }
        btnPickBnFont.setOnClickListener { showFontPicker(isBangla = true) }

        btnImportEnFont.setOnClickListener { onRequestFontImport("en") }
        btnImportBnFont.setOnClickListener { onRequestFontImport("bn") }

        findViewById<TextView>(R.id.btn_en_dec).setOnClickListener {
            updateState(state.copy(englishSize = (state.englishSize - 1).coerceIn(12, 28)))
        }
        findViewById<TextView>(R.id.btn_en_inc).setOnClickListener {
            updateState(state.copy(englishSize = (state.englishSize + 1).coerceIn(12, 28)))
        }
        seekEnSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) updateState(state.copy(englishSize = (12 + progress).coerceIn(12, 28)))
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<TextView>(R.id.btn_bn_dec).setOnClickListener {
            updateState(state.copy(banglaSize = (state.banglaSize - 1).coerceIn(12, 32)))
        }
        findViewById<TextView>(R.id.btn_bn_inc).setOnClickListener {
            updateState(state.copy(banglaSize = (state.banglaSize + 1).coerceIn(12, 32)))
        }
        seekBnSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) updateState(state.copy(banglaSize = (12 + progress).coerceIn(12, 32)))
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekLineHeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val lh = (1.30f + progress * 0.05f).coerceIn(1.30f, 2.20f)
                    updateState(state.copy(lineHeight = lh))
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<TextView>(R.id.btn_lock_dec).setOnClickListener {
            if (!hasDeviceBiometrics) return@setOnClickListener
            val next = (state.lockTimeoutIndex - 1).coerceIn(0, FixerSettings.LOCK_TIMEOUT_OPTIONS.lastIndex)
            updateState(state.copy(lockTimeoutIndex = next))
        }
        findViewById<TextView>(R.id.btn_lock_inc).setOnClickListener {
            if (!hasDeviceBiometrics) return@setOnClickListener
            val next = (state.lockTimeoutIndex + 1).coerceIn(0, FixerSettings.LOCK_TIMEOUT_OPTIONS.lastIndex)
            updateState(state.copy(lockTimeoutIndex = next))
        }
        seekLockTimeout.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && hasDeviceBiometrics) {
                    val idx = progress.coerceIn(0, FixerSettings.LOCK_TIMEOUT_OPTIONS.lastIndex)
                    updateState(state.copy(lockTimeoutIndex = idx))
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<TextView>(R.id.btn_new_chat).setOnClickListener {
            dismiss()
            onNewChat()
        }
        findViewById<TextView>(R.id.btn_reload_gemini).setOnClickListener {
            dismiss()
            onReloadGemini()
        }
        findViewById<TextView>(R.id.btn_reset).setOnClickListener {
            updateState(FixerSettings(lockTimeoutIndex = state.lockTimeoutIndex))
        }
        findViewById<TextView>(R.id.btn_check_update).apply {
            text = "v$appVersionName · Check for updates"
            setOnClickListener {
                dismiss()
                onCheckForUpdates()
            }
        }
    }

    private fun showFontPicker(isBangla: Boolean) {
        val presets = if (isBangla) FixerSettings.BANGLA_PRESETS else FixerSettings.ENGLISH_PRESETS
        val imported = FixerSettings.listImportedFonts(context)

        val labels = mutableListOf<String>()
        val values = mutableListOf<String>()

        for ((value, label) in presets) {
            labels.add(label)
            values.add(value)
        }
        for (file in imported) {
            val spec = "${FixerSettings.CUSTOM_PREFIX}${file.name}"
            labels.add("${FixerSettings.displayNameForFont(spec)} (Imported)")
            values.add(spec)
        }

        val currentVal = if (isBangla) state.banglaFont else state.englishFont
        val checkedIdx = values.indexOf(currentVal).coerceAtLeast(0)

        AlertDialog.Builder(context)
            .setTitle(if (isBangla) "Select Bangla Font" else "Select English Font")
            .setSingleChoiceItems(labels.toTypedArray(), checkedIdx) { dlg, which ->
                val chosen = values[which]
                if (isBangla) {
                    updateState(state.copy(banglaFont = chosen))
                } else {
                    updateState(state.copy(englishFont = chosen))
                }
                dlg.dismiss()
            }
            .setNeutralButton("Import .ttf / .otf") { _, _ ->
                onRequestFontImport(if (isBangla) "bn" else "en")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderUI() {
        switchEnabled.isChecked = state.enabled
        controlsContainer.alpha = if (state.enabled) 1.0f else 0.45f

        setChipActive(btnThemeDefault, state.theme == "default")
        setChipActive(btnThemeSepia, state.theme == "sepia")
        setChipActive(btnThemeMidnight, state.theme == "midnight")

        val enLabel = FixerSettings.ENGLISH_PRESETS.firstOrNull { it.first == state.englishFont }?.second
            ?: "${FixerSettings.displayNameForFont(state.englishFont)} (Imported)"
        btnPickEnFont.text = "$enLabel ▾"

        val bnLabel = FixerSettings.BANGLA_PRESETS.firstOrNull { it.first == state.banglaFont }?.second
            ?: "${FixerSettings.displayNameForFont(state.banglaFont)} (Imported)"
        btnPickBnFont.text = "$bnLabel ▾"

        seekEnSize.progress = (state.englishSize - 12).coerceIn(0, 16)
        txtEnSize.text = "${state.englishSize}px"

        seekBnSize.progress = (state.banglaSize - 12).coerceIn(0, 20)
        txtBnSize.text = "${state.banglaSize}px"

        val lhProgress = ((state.lineHeight - 1.30f) / 0.05f + 0.5f).toInt().coerceIn(0, 18)
        seekLineHeight.progress = lhProgress
        txtLineHeight.text = String.format(Locale.US, "%.2f", state.lineHeight)

        seekLockTimeout.isEnabled = hasDeviceBiometrics
        seekLockTimeout.progress = state.lockTimeoutIndex.coerceIn(0, FixerSettings.LOCK_TIMEOUT_OPTIONS.lastIndex)
        txtLockTimeout.text = if (hasDeviceBiometrics) state.lockTimeoutLabel else "Unavailable"
        txtLockHint.text = if (hasDeviceBiometrics) {
            if (state.isLockEnabled) {
                "Locks with fingerprint, face, or PIN (${state.lockTimeoutLabel})"
            } else {
                "No lock · Instantly · 5 sec to 6 hr"
            }
        } else {
            "Set a fingerprint, face unlock, or screen PIN in Android Settings first"
        }

        renderPreview()
    }

    private fun renderPreview() {
        val currentTheme = state.theme
        val bg = GradientDrawable().apply {
            cornerRadius = 14f * context.resources.displayMetrics.density
            when (currentTheme) {
                "sepia" -> {
                    setColor(Color.parseColor("#F4ECD8"))
                    setStroke((1 * context.resources.displayMetrics.density).toInt(), Color.parseColor("#D7C9A8"))
                }
                "midnight" -> {
                    setColor(Color.parseColor("#0A0E17"))
                    setStroke((1 * context.resources.displayMetrics.density).toInt(), Color.parseColor("#1E293B"))
                }
                else -> {
                    setColor(Color.parseColor("#192235"))
                    setStroke((1 * context.resources.displayMetrics.density).toInt(), Color.parseColor("#26334D"))
                }
            }
        }
        previewBox.background = bg

        val textColor = when (state.theme) {
            "sepia" -> Color.parseColor("#382C1E")
            else -> Color.parseColor("#E5ECF6")
        }
        val labelColor = when (state.theme) {
            "sepia" -> Color.parseColor("#6C5A44")
            else -> Color.parseColor("#94A3B8")
        }
        txtPreviewSample.setTextColor(textColor)
        txtPreviewLabel.setTextColor(labelColor)
        txtPreviewSample.textSize = state.englishSize.toFloat()
        txtPreviewSample.setLineSpacing(0f, state.lineHeight / 1.25f)

        val tf = resolvePreviewTypeface(state.englishFont)
        txtPreviewSample.typeface = tf
    }

    private fun resolvePreviewTypeface(fontSpec: String): Typeface {
        if (fontSpec == FixerSettings.BUILTIN_EN_TIMES) {
            return try {
                Typeface.createFromAsset(context.assets, "fonts/TimesNewRoman-Regular.ttf")
            } catch (_: Exception) {
                Typeface.SERIF
            }
        }
        if (fontSpec.startsWith(FixerSettings.CUSTOM_PREFIX)) {
            val filename = fontSpec.removePrefix(FixerSettings.CUSTOM_PREFIX)
            val f = File(FixerSettings.fontsDir(context), filename)
            if (f.exists()) {
                return try {
                    Typeface.createFromFile(f)
                } catch (_: Exception) {
                    Typeface.DEFAULT
                }
            }
        }
        return when (fontSpec) {
            "Noto Serif" -> Typeface.SERIF
            "Droid Sans Mono" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP &&
            (event.keyCode == KeyEvent.KEYCODE_BACK ||
                event.keyCode == KeyEvent.KEYCODE_DEL ||
                event.keyCode == KeyEvent.KEYCODE_ESCAPE)
        ) {
            dismiss()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun setChipActive(view: TextView, active: Boolean) {
        view.setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip)
    }
}
