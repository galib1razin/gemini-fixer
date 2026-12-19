package com.geminifixer.app

import android.net.Uri
import org.json.JSONObject
import java.util.Locale

object GeminiInjector {

    private const val BANGLA_UNICODE_RANGE = "U+0980-09FF, U+200C-200D, U+25CC"

    private val SYSTEM_BANGLA_FALLBACKS = listOf(
        "Noto Sans Bengali",
        "Noto Serif Bengali",
        "Kohinoor Bangla",
        "Bangla Sangam MN",
        "Kalpurush",
        "SolaimanLipi"
    )

    private fun escapeCss(str: String): String =
        str.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun fontFormat(filename: String): String = when {
        filename.endsWith(".otf", true) -> "opentype"
        filename.endsWith(".woff2", true) -> "woff2"
        else -> "truetype"
    }

    private fun customFontUrl(filename: String): String =
        "https://gemini.google.com${FixerSettings.VIRTUAL_FONT_PATH}${Uri.encode(filename)}"

    private fun builtinFontUrl(filename: String): String =
        "https://gemini.google.com${FixerSettings.VIRTUAL_BUILTIN_FONT_PATH}${Uri.encode(filename)}"

    private fun buildBuiltinTimesNewRomanFontFace(): String = """
@font-face {
  font-family: "GeminiFixerEnglish";
  font-style: normal;
  font-weight: 100 599;
  src: url("${builtinFontUrl("TimesNewRoman-Regular.ttf")}") format("truetype");
  font-display: swap;
}
@font-face {
  font-family: "GeminiFixerEnglish";
  font-style: normal;
  font-weight: 600 900;
  src: url("${builtinFontUrl("TimesNewRoman-Bold.ttf")}") format("truetype");
  font-display: swap;
}
@font-face {
  font-family: "GeminiFixerEnglish";
  font-style: italic;
  font-weight: 100 599;
  src: url("${builtinFontUrl("TimesNewRoman-Italic.ttf")}") format("truetype");
  font-display: swap;
}
@font-face {
  font-family: "GeminiFixerEnglish";
  font-style: italic;
  font-weight: 600 900;
  src: url("${builtinFontUrl("TimesNewRoman-BoldItalic.ttf")}") format("truetype");
  font-display: swap;
}
""".trimIndent()

    private fun buildEnglishCustomFontFace(filename: String): String {
        val url = customFontUrl(filename)
        val fmt = fontFormat(filename)
        return """
@font-face {
  font-family: "GeminiFixerEnglish";
  font-style: normal;
  font-weight: 100 900;
  src: url("$url") format("$fmt");
  font-display: swap;
}
""".trimIndent()
    }

    private fun buildBanglaFontFaceRules(banglaFont: String, sizeAdjustPercent: String): String {
        val sizeAdjustRule = "size-adjust: $sizeAdjustPercent%;"

        if (banglaFont == FixerSettings.BUILTIN_BN_KONA) {
            return """
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 599;
  src: url("${builtinFontUrl("Kona-Regular.otf")}") format("opentype");
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
  font-display: swap;
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 600 900;
  src: url("${builtinFontUrl("Kona-Bold.otf")}") format("opentype");
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
  font-display: swap;
}
""".trimIndent()
        }

        if (banglaFont.startsWith(FixerSettings.CUSTOM_PREFIX)) {
            val filename = banglaFont.removePrefix(FixerSettings.CUSTOM_PREFIX)
            val url = customFontUrl(filename)
            val fmt = fontFormat(filename)
            return """
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 900;
  src: url("$url") format("$fmt");
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
  font-display: swap;
}
""".trimIndent()
        }

        if (banglaFont.isNotBlank()) {
            val f = escapeCss(banglaFont)
            return """
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 599;
  src: local("$f Regular"), local("$f");
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 600 900;
  src: local("$f Bold"), local("$f SemiBold"), local("$f Medium"), local("$f");
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
}
""".trimIndent()
        }

        val regularSrc = SYSTEM_BANGLA_FALLBACKS.joinToString(", ") { """local("${escapeCss(it)}")""" }
        val boldSrc = SYSTEM_BANGLA_FALLBACKS.flatMap {
            listOf("""local("${escapeCss(it)} Bold")""", """local("${escapeCss(it)}")""")
        }.joinToString(", ")

        return """
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 599;
  src: $regularSrc;
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 600 900;
  src: $boldSrc;
  unicode-range: $BANGLA_UNICODE_RANGE;
  $sizeAdjustRule
}
""".trimIndent()
    }

    fun buildDynamicCss(settings: FixerSettings): String {
        if (!settings.enabled) return ""

        val enSize = settings.englishSize.coerceIn(12, 28)
        val bnSize = settings.banglaSize.coerceIn(12, 32)
        val lineHeight = String.format(Locale.US, "%.2f", settings.lineHeight.coerceIn(1.30f, 2.20f))

        val enFont = settings.englishFont.trim()
        val bnFont = settings.banglaFont.trim()
        val isEnBuiltinTimes = enFont == FixerSettings.BUILTIN_EN_TIMES
        val isEnCustom = enFont.startsWith(FixerSettings.CUSTOM_PREFIX)
        val needsBanglaFace = bnFont.isNotBlank() || bnSize != enSize
        val sizeAdjustPercent = String.format(Locale.US, "%.2f", (bnSize.toDouble() / enSize.toDouble()) * 100.0)

        val fontStack = mutableListOf<String>()
        if (needsBanglaFace) {
            fontStack.add("\"GeminiFixerBangla\"")
        }
        if (isEnBuiltinTimes || isEnCustom) {
            fontStack.add("\"GeminiFixerEnglish\"")
        } else if (enFont.isNotBlank()) {
            fontStack.add("\"${escapeCss(enFont)}\"")
        }
        fontStack.addAll(
            listOf(
                "\"Google Sans Text\"",
                "\"Google Sans\"",
                "Roboto",
                "sans-serif"
            )
        )

        val sb = StringBuilder()
        if (isEnBuiltinTimes) {
            sb.appendLine(buildBuiltinTimesNewRomanFontFace())
        } else if (isEnCustom) {
            sb.appendLine(buildEnglishCustomFontFace(enFont.removePrefix(FixerSettings.CUSTOM_PREFIX)))
        }
        if (needsBanglaFace) {
            sb.appendLine(buildBanglaFontFaceRules(bnFont, sizeAdjustPercent))
        }
        sb.appendLine(
            """
:root {
  --gf-font-family: ${fontStack.joinToString(", ")};
  --gf-en-size: ${enSize}px;
  --gf-bn-size: ${bnSize}px;
  --gf-line-height: $lineHeight;
}
""".trimIndent()
        )
        return sb.toString()
    }

    fun buildApplyScript(settings: FixerSettings, baseThemesCssBase64: String): String {
        val baseCssLit = JSONObject.quote(baseThemesCssBase64)
        val dynamicCssLit = JSONObject.quote(buildDynamicCss(settings))
        val enabledLit = if (settings.enabled) "true" else "false"
        val themeLit = JSONObject.quote(settings.theme)
        val hasCustomFont = settings.englishFont.isNotBlank() ||
            settings.banglaFont.isNotBlank() ||
            settings.banglaSize != settings.englishSize
        val customFontLit = if (hasCustomFont) "true" else "false"

        return """
        (() => {
          try {
            const root = document.documentElement;
            if (!root) return;

            // 1. Inject base themes.css once
            let baseStyle = document.getElementById('gemini-fixer-base-themes');
            if (!baseStyle) {
              baseStyle = document.createElement('style');
              baseStyle.id = 'gemini-fixer-base-themes';
              const bin = atob($baseCssLit);
              const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
              baseStyle.textContent = new TextDecoder('utf-8').decode(bytes);
              (document.head || root).appendChild(baseStyle);
            }

            // 2. Inject/update dynamic typography & @font-face style
            let dynStyle = document.getElementById('gemini-fixer-dynamic-style');
            if (!dynStyle) {
              dynStyle = document.createElement('style');
              dynStyle.id = 'gemini-fixer-dynamic-style';
              (document.head || root).appendChild(dynStyle);
            } else if (document.head && dynStyle.parentNode !== document.head) {
              document.head.appendChild(dynStyle);
            }

            const enabled = $enabledLit;
            const theme = $themeLit;
            const hasCustomFont = $customFontLit;

            if (!enabled) {
              root.removeAttribute('data-gf-enabled');
              root.removeAttribute('data-gf-theme');
              root.removeAttribute('data-gf-custom-font');
              root.removeAttribute('data-gf-custom-size');
              dynStyle.textContent = '';
              return;
            }

            root.setAttribute('data-gf-enabled', 'true');
            if (theme && theme !== 'default') {
              root.setAttribute('data-gf-theme', theme);
            } else {
              root.removeAttribute('data-gf-theme');
            }
            root.setAttribute('data-gf-custom-font', hasCustomFont ? 'true' : 'false');
            root.setAttribute('data-gf-custom-size', 'true');
            dynStyle.textContent = $dynamicCssLit;
          } catch (_) {}
        })();
        """.trimIndent()
    }
}
