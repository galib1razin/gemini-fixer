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
        "https://${FixerSettings.FONT_INTERCEPT_HOST}${FixerSettings.VIRTUAL_FONT_PATH}${Uri.encode(filename)}"

    private fun builtinFontUrl(filename: String): String =
        "https://${FixerSettings.FONT_INTERCEPT_HOST}${FixerSettings.VIRTUAL_BUILTIN_FONT_PATH}${Uri.encode(filename)}"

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

        if (banglaFont == FixerSettings.BUILTIN_BN_TIRO) {
            return """
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 900;
  src: url("${builtinFontUrl("TiroBangla-Regular.ttf")}") format("truetype");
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
              root.removeAttribute('data-gf-bars-hidden');
              dynStyle.textContent = '';
            } else {
              root.setAttribute('data-gf-enabled', 'true');
              if (theme && theme !== 'default') {
                root.setAttribute('data-gf-theme', theme);
              } else {
                root.removeAttribute('data-gf-theme');
              }
              root.setAttribute('data-gf-custom-font', hasCustomFont ? 'true' : 'false');
              root.setAttribute('data-gf-custom-size', 'true');
              dynStyle.textContent = $dynamicCssLit;
            }

            // 3. Install sidebar settings trigger & scroll auto-hide once per page
            if (!window.__GF_UI_ENHANCEMENTS_INIT__) {
              window.__GF_UI_ENHANCEMENTS_INIT__ = true;

              const BTN_ID = 'gf-sidebar-settings-btn';

              function findSidebarSettingsButton() {
                const sidenav = document.querySelector(
                  'bard-sidenav, side-navigation-v2, .sidenav-with-history-container, mat-sidenav, .mat-drawer'
                );
                if (!sidenav) return null;

                const candidates = Array.from(sidenav.querySelectorAll('button, a, [role="button"]'));
                for (const el of candidates) {
                  if (el.id === BTN_ID) continue;
                  const testId = (el.getAttribute('data-test-id') || '').toLowerCase();
                  const aria = (el.getAttribute('aria-label') || '').toLowerCase();
                  const href = (el.getAttribute('href') || '').toLowerCase();
                  const text = (el.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                  const icon = el.querySelector('mat-icon, .google-symbols, .material-symbols-outlined');
                  const iconName = icon
                    ? ((icon.getAttribute('fonticon') || icon.textContent || '').trim().toLowerCase())
                    : '';

                  if (
                    testId.includes('settings') ||
                    aria.includes('settings') ||
                    href.includes('/settings') ||
                    iconName === 'settings' ||
                    iconName === 'settings_outlined' ||
                    /^settings(\s*&|\s*and|\b)/.test(text)
                  ) {
                    return el;
                  }
                }
                return null;
              }

              function ensureSidebarButton() {
                if (document.getElementById(BTN_ID)) return;
                const settingsBtn = findSidebarSettingsButton();
                if (!settingsBtn || !settingsBtn.parentElement) return;

                const rect = settingsBtn.getBoundingClientRect();
                const btnSize = Math.max(36, Math.min(48, Math.round(rect.height || 40)));

                const btn = document.createElement('button');
                btn.id = BTN_ID;
                btn.type = 'button';
                btn.title = 'Gemini Fixer Settings';
                btn.setAttribute('aria-label', 'Gemini Fixer Settings');
                btn.style.width = btnSize + 'px';
                btn.style.height = btnSize + 'px';
                btn.innerHTML =
                  '<svg viewBox="0 0 24 24" aria-hidden="true">' +
                  '<path d="M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z"/>' +
                  '</svg>';

                btn.addEventListener('click', (ev) => {
                  ev.preventDefault();
                  ev.stopPropagation();
                  if (window.GeminiFixerApp && typeof window.GeminiFixerApp.openSettings === 'function') {
                    window.GeminiFixerApp.openSettings();
                  }
                });

                const parent = settingsBtn.parentElement;
                const parentStyle = window.getComputedStyle(parent);
                if (parentStyle.display === 'flex' && parentStyle.flexDirection.startsWith('row')) {
                  parent.insertBefore(btn, settingsBtn);
                } else {
                  const wrap = document.createElement('div');
                  wrap.className = 'gf-settings-row-wrap';
                  parent.insertBefore(wrap, settingsBtn);
                  wrap.appendChild(btn);
                  wrap.appendChild(settingsBtn);
                }
              }

              ensureSidebarButton();
              const sidebarObserver = new MutationObserver(() => ensureSidebarButton());
              if (document.body || root) {
                sidebarObserver.observe(document.body || root, { childList: true, subtree: true });
              }

              // Auto-hide topbar and bottom textbar on scroll down, reveal on scroll up
              const lastScrollMap = new WeakMap();
              let barsHidden = false;
              let lastToggleAt = 0;

              function isComposerFocused() {
                const active = document.activeElement;
                if (!active) return false;
                return Boolean(
                  active.closest('input-container, .input-area-container, rich-textarea, .ql-editor') ||
                  active.tagName === 'TEXTAREA' ||
                  active.tagName === 'INPUT' ||
                  active.isContentEditable
                );
              }

              function setBarsHidden(hidden) {
                if (barsHidden === hidden) return;
                barsHidden = hidden;
                lastToggleAt = Date.now();
                if (hidden) {
                  root.setAttribute('data-gf-bars-hidden', 'true');
                } else {
                  root.removeAttribute('data-gf-bars-hidden');
                }
              }

              document.addEventListener('focusin', () => {
                if (isComposerFocused()) setBarsHidden(false);
              }, true);

              document.addEventListener('scroll', (ev) => {
                if (!root.hasAttribute('data-gf-enabled')) return;
                const target = ev.target === document ? (document.scrollingElement || document.documentElement) : ev.target;
                if (!target || typeof target.scrollTop !== 'number') return;

                // Ignore scrolls inside sidebar, menus, dialogs, or code blocks
                if (target.closest && target.closest('bard-sidenav, side-navigation-v2, mat-sidenav, .mat-drawer, .cdk-overlay-container, pre, code-block')) {
                  return;
                }
                if ((target.scrollHeight || 0) - (target.clientHeight || 0) < 80) return;

                const currentTop = target.scrollTop;
                const prevTop = lastScrollMap.has(target) ? lastScrollMap.get(target) : currentTop;
                lastScrollMap.set(target, currentTop);

                if (Date.now() - lastToggleAt < 260) return;

                const delta = currentTop - prevTop;
                if (currentTop <= 20) {
                  setBarsHidden(false);
                } else if (delta > 8 && currentTop > 40 && !isComposerFocused()) {
                  setBarsHidden(true);
                } else if (delta < -6) {
                  setBarsHidden(false);
                }
              }, { capture: true, passive: true });
            }
          } catch (_) {}
        })();
        """.trimIndent()
    }
}
