package com.geminifixer.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

data class FixerSettings(
    val enabled: Boolean = true,
    val theme: String = "default", // "default" | "sepia" | "midnight"
    val englishFont: String = BUILTIN_EN_TIMES,  // builtin:* | "" | system font | custom:<filename>
    val englishSize: Int = 16,
    val banglaFont: String = BUILTIN_BN_KONA,    // builtin:* | "" | system font | custom:<filename>
    val banglaSize: Int = 18,
    val lineHeight: Float = 1.65f,
    val lockTimeoutIndex: Int = 0 // 0 = No lock, 1 = Instantly, 2..19 = 5s..6h
) {
    val isLockEnabled: Boolean
        get() = lockTimeoutIndex > 0

    val lockTimeoutMs: Long
        get() = LOCK_TIMEOUT_OPTIONS[lockTimeoutIndex.coerceIn(0, LOCK_TIMEOUT_OPTIONS.lastIndex)].second

    val lockTimeoutLabel: String
        get() = LOCK_TIMEOUT_OPTIONS[lockTimeoutIndex.coerceIn(0, LOCK_TIMEOUT_OPTIONS.lastIndex)].first

    companion object {
        private const val PREFS_NAME = "gemini_fixer_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_THEME = "theme"
        private const val KEY_EN_FONT = "english_font"
        private const val KEY_EN_SIZE = "english_size"
        private const val KEY_BN_FONT = "bangla_font"
        private const val KEY_BN_SIZE = "bangla_size"
        private const val KEY_LINE_HEIGHT = "line_height"
        private const val KEY_LOCK_TIMEOUT_INDEX = "lock_timeout_index"
        private const val KEY_LAST_BG_TS = "last_background_ts"
        private const val KEY_DEFAULTS_MIGRATED_V2 = "defaults_migrated_v2"
        const val CUSTOM_PREFIX = "custom:"
        const val BUILTIN_EN_TIMES = "builtin:times_new_roman"
        const val BUILTIN_BN_KONA = "builtin:kona"
        const val BUILTIN_BN_TIRO = "builtin:tiro_bangla"
        const val FONT_INTERCEPT_HOST = "fonts.gstatic.com"
        const val VIRTUAL_FONT_PATH = "/__gf_fonts__/"
        const val VIRTUAL_BUILTIN_FONT_PATH = "/__gf_builtin_fonts__/"

        val LOCK_TIMEOUT_OPTIONS: List<Pair<String, Long>> = listOf(
            "No lock" to -1L,
            "Instantly" to 0L,
            "5 sec" to 5_000L,
            "10 sec" to 10_000L,
            "15 sec" to 15_000L,
            "30 sec" to 30_000L,
            "45 sec" to 45_000L,
            "1 min" to 60_000L,
            "1.5 min" to 90_000L,
            "2 min" to 120_000L,
            "3 min" to 180_000L,
            "5 min" to 300_000L,
            "10 min" to 600_000L,
            "15 min" to 900_000L,
            "20 min" to 1_200_000L,
            "30 min" to 1_800_000L,
            "45 min" to 2_700_000L,
            "1 hr" to 3_600_000L,
            "2 hr" to 7_200_000L,
            "6 hr" to 21_600_000L
        )

        val ENGLISH_PRESETS = listOf(
            BUILTIN_EN_TIMES to "Times New Roman (Built-in)",
            "" to "Gemini Default (Google Sans)",
            "Roboto" to "Roboto",
            "Noto Serif" to "Noto Serif",
            "Droid Sans Mono" to "Monospace"
        )

        val BANGLA_PRESETS = listOf(
            BUILTIN_BN_KONA to "Kona (Built-in)",
            BUILTIN_BN_TIRO to "Tiro Bangla (Built-in)",
            "" to "System Default (Noto Sans Bengali)",
            "Noto Serif Bengali" to "Noto Serif Bengali"
        )

        fun load(context: Context): FixerSettings {
            val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var enFont = p.getString(KEY_EN_FONT, BUILTIN_EN_TIMES) ?: BUILTIN_EN_TIMES
            var bnFont = p.getString(KEY_BN_FONT, BUILTIN_BN_KONA) ?: BUILTIN_BN_KONA

            // One-time migration for installs upgraded from v1.0.0 where "" was saved as default
            if (!p.getBoolean(KEY_DEFAULTS_MIGRATED_V2, false)) {
                if (enFont.isBlank()) enFont = BUILTIN_EN_TIMES
                if (bnFont.isBlank()) bnFont = BUILTIN_BN_KONA
                p.edit()
                    .putString(KEY_EN_FONT, enFont)
                    .putString(KEY_BN_FONT, bnFont)
                    .putBoolean(KEY_DEFAULTS_MIGRATED_V2, true)
                    .apply()
            }

            return FixerSettings(
                enabled = p.getBoolean(KEY_ENABLED, true),
                theme = p.getString(KEY_THEME, "default") ?: "default",
                englishFont = enFont,
                englishSize = p.getInt(KEY_EN_SIZE, 16).coerceIn(12, 28),
                banglaFont = bnFont,
                banglaSize = p.getInt(KEY_BN_SIZE, 18).coerceIn(12, 32),
                lineHeight = p.getFloat(KEY_LINE_HEIGHT, 1.65f).coerceIn(1.30f, 2.20f),
                lockTimeoutIndex = p.getInt(KEY_LOCK_TIMEOUT_INDEX, 0).coerceIn(0, LOCK_TIMEOUT_OPTIONS.lastIndex)
            )
        }

        fun save(context: Context, settings: FixerSettings) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, settings.enabled)
                .putString(KEY_THEME, settings.theme)
                .putString(KEY_EN_FONT, settings.englishFont)
                .putInt(KEY_EN_SIZE, settings.englishSize.coerceIn(12, 28))
                .putString(KEY_BN_FONT, settings.banglaFont)
                .putInt(KEY_BN_SIZE, settings.banglaSize.coerceIn(12, 32))
                .putFloat(KEY_LINE_HEIGHT, settings.lineHeight.coerceIn(1.30f, 2.20f))
                .putInt(KEY_LOCK_TIMEOUT_INDEX, settings.lockTimeoutIndex.coerceIn(0, LOCK_TIMEOUT_OPTIONS.lastIndex))
                .apply()
        }

        fun getLastBackgroundTs(context: Context): Long =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_BG_TS, 0L)

        fun setLastBackgroundTs(context: Context, ts: Long) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_BG_TS, ts)
                .apply()
        }

        fun fontsDir(context: Context): File {
            val dir = File(context.filesDir, "gf_fonts")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        fun listImportedFonts(context: Context): List<File> {
            val dir = fontsDir(context)
            return (dir.listFiles() ?: emptyArray())
                .filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true) || it.name.endsWith(".woff2", true)) }
                .sortedBy { it.name.lowercase() }
        }

        fun importFont(context: Context, uri: Uri): String? {
            val rawName = resolveDisplayName(context, uri) ?: "custom_${System.currentTimeMillis()}.ttf"
            val ext = when {
                rawName.endsWith(".otf", true) -> ".otf"
                rawName.endsWith(".woff2", true) -> ".woff2"
                else -> ".ttf"
            }
            val baseName = rawName
                .substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(48)
                .ifBlank { "font_${System.currentTimeMillis()}" }
            val safeName = "$baseName$ext"
            val dest = File(fontsDir(context), safeName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            return if (dest.length() > 0) safeName else {
                dest.delete()
                null
            }
        }

        fun displayNameForFont(fontSpec: String): String {
            if (fontSpec.isBlank()) return "Default"
            if (fontSpec.startsWith(CUSTOM_PREFIX)) {
                return fontSpec.removePrefix(CUSTOM_PREFIX)
                    .substringBeforeLast('.')
                    .replace('_', ' ')
            }
            return fontSpec
        }

        private fun resolveDisplayName(context: Context, uri: Uri): String? {
            return try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            } catch (_: Exception) {
                uri.lastPathSegment
            }
        }
    }
}
