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
    val lineHeight: Float = 1.65f
) {
    companion object {
        private const val PREFS_NAME = "gemini_fixer_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_THEME = "theme"
        private const val KEY_EN_FONT = "english_font"
        private const val KEY_EN_SIZE = "english_size"
        private const val KEY_BN_FONT = "bangla_font"
        private const val KEY_BN_SIZE = "bangla_size"
        private const val KEY_LINE_HEIGHT = "line_height"
        const val CUSTOM_PREFIX = "custom:"
        const val BUILTIN_EN_TIMES = "builtin:times_new_roman"
        const val BUILTIN_BN_KONA = "builtin:kona"
        const val VIRTUAL_FONT_PATH = "/__gf_fonts__/"
        const val VIRTUAL_BUILTIN_FONT_PATH = "/__gf_builtin_fonts__/"

        val ENGLISH_PRESETS = listOf(
            BUILTIN_EN_TIMES to "Times New Roman (Built-in)",
            "" to "Gemini Default (Google Sans)",
            "Roboto" to "Roboto",
            "Noto Serif" to "Noto Serif",
            "Droid Sans Mono" to "Monospace"
        )

        val BANGLA_PRESETS = listOf(
            BUILTIN_BN_KONA to "Kona (Built-in)",
            "" to "System Default (Noto Sans Bengali)",
            "Noto Serif Bengali" to "Noto Serif Bengali"
        )

        fun load(context: Context): FixerSettings {
            val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return FixerSettings(
                enabled = p.getBoolean(KEY_ENABLED, true),
                theme = p.getString(KEY_THEME, "default") ?: "default",
                englishFont = p.getString(KEY_EN_FONT, BUILTIN_EN_TIMES) ?: BUILTIN_EN_TIMES,
                englishSize = p.getInt(KEY_EN_SIZE, 16).coerceIn(12, 28),
                banglaFont = p.getString(KEY_BN_FONT, BUILTIN_BN_KONA) ?: BUILTIN_BN_KONA,
                banglaSize = p.getInt(KEY_BN_SIZE, 18).coerceIn(12, 32),
                lineHeight = p.getFloat(KEY_LINE_HEIGHT, 1.65f).coerceIn(1.30f, 2.20f)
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
