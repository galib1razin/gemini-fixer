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

            // 3. Install sidebar settings trigger, Get App removal & scroll auto-hide once per page
            if (!window.__GF_UI_ENHANCEMENTS_INIT__) {
              window.__GF_UI_ENHANCEMENTS_INIT__ = true;

              const BTN_ID = 'gf-sidebar-settings-btn';

              function createTuneSvg() {
                const ns = 'http://www.w3.org/2000/svg';
                const svg = document.createElementNS(ns, 'svg');
                svg.setAttribute('viewBox', '0 0 24 24');
                svg.setAttribute('aria-hidden', 'true');
                const path = document.createElementNS(ns, 'path');
                path.setAttribute(
                  'd',
                  'M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z'
                );
                svg.appendChild(path);
                return svg;
              }

              function findSidebarSettingsButton() {
                const sidenav = document.querySelector(
                  'bard-sidenav, side-navigation-v2, .sidenav-with-history-container, mat-sidenav, .mat-drawer, nav'
                );
                const scope = sidenav || document;
                const candidates = Array.from(scope.querySelectorAll('button, a, [role="button"]'));
                for (const el of candidates) {
                  if (el.id === BTN_ID) continue;
                  const rect = el.getBoundingClientRect();
                  if (rect.width === 0 || rect.height === 0) continue;

                  const testId = (el.getAttribute('data-test-id') || '').toLowerCase();
                  const aria = (el.getAttribute('aria-label') || el.getAttribute('title') || '').toLowerCase();
                  const href = (el.getAttribute('href') || '').toLowerCase();
                  const text = (el.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                  const icon = el.querySelector('mat-icon, .google-symbols, .material-symbols-outlined, .material-icons');
                  const iconName = icon
                    ? ((icon.getAttribute('fonticon') || icon.getAttribute('data-mat-icon-name') || icon.textContent || '').trim().toLowerCase())
                    : '';

                  const matchesSettings =
                    testId.includes('settings') ||
                    aria.includes('settings') ||
                    aria.includes('setting') ||
                    href.includes('/settings') ||
                    iconName === 'settings' ||
                    iconName === 'settings_outlined' ||
                    /^settings(\s*&|\s*and|\b)/.test(text);

                  if (matchesSettings) {
                    // Prefer buttons inside the sidebar/drawer or bottom half of screen
                    if (sidenav && sidenav.contains(el)) return el;
                    if (rect.top > window.innerHeight * 0.4) return el;
                  }
                }
                return null;
              }

              function ensureSidebarButton() {
                try {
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
                  btn.appendChild(createTuneSvg());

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
                } catch (_) {}
              }

              function hideGetAppPromos() {
                try {
                  const nodes = document.querySelectorAll('a, button, [role="button"]');
                  for (const el of nodes) {
                    if (el.id === BTN_ID || el.getAttribute('data-gf-hidden-promo') === 'true') continue;
                    const txt = (el.textContent || '').replace(/\s+/g, ' ').trim();
                    const href = (el.getAttribute('href') || '').toLowerCase();
                    const isGetApp =
                      /^get(\s+the)?(\s+gemini)?\s+app$/i.test(txt) ||
                      /^open\s+in\s+app$/i.test(txt) ||
                      href.includes('play.google.com/store/apps/details?id=com.google.android.apps.bard') ||
                      href.includes('onelink.me');
                    if (isGetApp) {
                      el.setAttribute('data-gf-hidden-promo', 'true');
                      const parent = el.parentElement;
                      if (parent && parent.children.length === 1 && parent.tagName !== 'BODY') {
                        const pTxt = (parent.textContent || '').replace(/\s+/g, ' ').trim();
                        if (pTxt === txt) {
                          parent.setAttribute('data-gf-hidden-promo', 'true');
                        }
                      }
                    }
                  }
                } catch (_) {}
              }

              function tagScrollBars() {
                try {
                  const vh = window.innerHeight || 800;
                  const vw = window.innerWidth || 360;

                  // 1. Geometry-based bottom chatbox detection
                  const composer = document.querySelector(
                    'rich-textarea, .ql-editor, input-area-v2, textarea, [contenteditable="true"]'
                  );
                  if (composer) {
                    let cur = composer;
                    let bestTextbar = null;
                    for (let depth = 0; depth < 8 && cur && cur !== document.body; depth++, cur = cur.parentElement) {
                      const r = cur.getBoundingClientRect();
                      if (r.height >= 40 && r.height < vh * 0.45 && r.bottom >= vh - 60 && r.width >= vw * 0.65) {
                        bestTextbar = cur;
                      }
                    }
                    if (bestTextbar) {
                      bestTextbar.setAttribute('data-gf-role', 'textbar');
                    }
                  }

                  // 2. Geometry-based top bar detection (full-width OR floating top-strip elements outside sidebar & chat scroller)
                  const sidebarSel = 'bard-sidenav, side-navigation-v2, mat-sidenav, .mat-drawer';
                  const chatBodySel = 'infinite-scroller, message-content, user-query, model-response, .chat-history, .conversation-container';
                  const topCandidates = Array.from(document.querySelectorAll(
                    'header, top-bar-actions, mobile-top-bar, desktop-top-bar, bard-mode-switcher, ' +
                    'side-nav-menu-button, [data-test-id="bard-mode-menu-button"], [data-test-id="side-nav-menu-button"], ' +
                    'button, a, [role="button"], mat-icon, .google-symbols'
                  ));
                  const taggedTopbars = new Set();
                  for (const el of topCandidates) {
                    if (el.closest && (el.closest(sidebarSel) || el.closest(chatBodySel))) continue;
                    const er = el.getBoundingClientRect();
                    if (er.width <= 0 || er.height <= 0 || er.top < -8 || er.top > 76 || er.bottom > 120) continue;

                    let cur = el;
                    let bestTopbar = el;
                    for (let depth = 0; depth < 8 && cur && cur !== document.body && cur !== document.documentElement; depth++, cur = cur.parentElement) {
                      if (cur.closest && cur.closest(sidebarSel)) break;
                      const tag = cur.tagName || '';
                      if (
                        tag === 'MAIN' ||
                        tag === 'CHAT-WINDOW' ||
                        tag === 'CHAT-APP' ||
                        tag === 'BARD-SIDENAV-CONTENT' ||
                        tag === 'BARD-SIDENAV-CONTAINER' ||
                        (cur.querySelector && cur.querySelector('message-content, user-query, model-response, rich-textarea, infinite-scroller'))
                      ) {
                        break;
                      }
                      const r = cur.getBoundingClientRect();
                      if (r.top <= 28 && r.height >= 28 && r.height <= 120) {
                        bestTopbar = cur;
                      }
                    }
                    if (bestTopbar && !taggedTopbars.has(bestTopbar)) {
                      taggedTopbars.add(bestTopbar);
                      bestTopbar.setAttribute('data-gf-role', 'topbar');
                    }
                  }

                  // 3. Also tag any top fade/gradient scrim overlay divs (even with no buttons/text)
                  const allDivs = document.querySelectorAll('div, section');
                  for (const el of allDivs) {
                    if (el.hasAttribute('data-gf-role')) continue;
                    if (el.closest && el.closest(sidebarSel)) continue;
                    const r = el.getBoundingClientRect();
                    if (r.top > 20 || r.height < 12 || r.height > 150 || r.width < vw * 0.65) continue;
                    if (el.querySelector && el.querySelector('message-content, user-query, model-response, rich-textarea, infinite-scroller')) continue;
                    const cs = window.getComputedStyle(el);
                    const hasGrad = (cs.backgroundImage && cs.backgroundImage.includes('gradient')) ||
                      (cs.maskImage && cs.maskImage !== 'none') ||
                      (cs.webkitMaskImage && cs.webkitMaskImage !== 'none');
                    if (hasGrad && (cs.position === 'fixed' || cs.position === 'absolute' || cs.position === 'sticky' || cs.pointerEvents === 'none')) {
                      el.setAttribute('data-gf-role', 'topbar');
                    }
                  }

                  // 4. Eliminate any plain spacer sibling or top-offset pushing the chat scroller down
                  const scroller = document.querySelector(
                    'infinite-scroller, .chat-history-scroll-container, chat-window-content, .chat-history'
                  );
                  if (scroller) {
                    const sr = scroller.getBoundingClientRect();
                    if (sr.top > 12) {
                      let cur = scroller;
                      for (let depth = 0; depth < 8 && cur && cur !== document.body && cur !== document.documentElement; depth++, cur = cur.parentElement) {
                        const cs = window.getComputedStyle(cur);
                        const pt = parseFloat(cs.paddingTop) || 0;
                        const mt = parseFloat(cs.marginTop) || 0;
                        const topVal = parseFloat(cs.top) || 0;
                        if (pt > 8 || mt > 8 || (cs.position !== 'static' && topVal > 8)) {
                          cur.setAttribute('data-gf-role', 'chat-offset');
                        }
                        // Tag any previous sibling sitting right above this container (e.g. plain header box / spacer)
                        let prev = cur.previousElementSibling;
                        while (prev) {
                          if (!prev.closest || !prev.closest(sidebarSel)) {
                            const pr = prev.getBoundingClientRect();
                            if (pr.height >= 16 && pr.height <= 130 && pr.top <= 24 && pr.bottom <= sr.top + 8) {
                              if (!prev.querySelector || !prev.querySelector('message-content, user-query, model-response, rich-textarea, infinite-scroller')) {
                                prev.setAttribute('data-gf-role', 'topbar');
                              }
                            }
                          }
                          prev = prev.previousElementSibling;
                        }
                      }
                    }
                  }
                } catch (_) {}
              }

              function runDomTasks() {
                ensureSidebarButton();
                hideGetAppPromos();
                tagScrollBars();
              }

              runDomTasks();
              const domObserver = new MutationObserver(() => runDomTasks());
              if (document.body || root) {
                domObserver.observe(document.body || root, { childList: true, subtree: true });
              }

              // Auto-hide topbar and bottom textbar on scroll down, reveal on scroll up
              try {
                const lastScrollMap = new WeakMap();
                let barsHidden = false;
                let lastToggleAt = 0;

                function isComposerFocused() {
                  const active = document.activeElement;
                  if (!active) return false;
                  return Boolean(
                    active.closest('input-container, .input-area-container, rich-textarea, .ql-editor, [data-gf-role="textbar"]') ||
                    active.tagName === 'TEXTAREA' ||
                    active.tagName === 'INPUT' ||
                    active.isContentEditable
                  );
                }

                function isIgnoredArea(node) {
                  if (!node || !node.closest) return false;
                  return Boolean(
                    node.closest('bard-sidenav, side-navigation-v2, mat-sidenav, .mat-drawer, .cdk-overlay-container, pre, code-block')
                  );
                }

                function isSidebarOpen() {
                  const drawer = document.querySelector('bard-sidenav, side-navigation-v2, mat-sidenav, .mat-drawer');
                  if (!drawer) return false;
                  const r = drawer.getBoundingClientRect();
                  return r.width > 120 && r.right > 60 && r.left >= -20;
                }

                function setBarsHidden(hidden) {
                  if (hidden && (!root.hasAttribute('data-gf-enabled') || isComposerFocused() || isSidebarOpen())) {
                    return;
                  }
                  if (barsHidden === hidden) return;
                  barsHidden = hidden;
                  lastToggleAt = Date.now();
                  if (hidden) {
                    tagScrollBars();
                    root.setAttribute('data-gf-bars-hidden', 'true');
                  } else {
                    root.removeAttribute('data-gf-bars-hidden');
                  }
                }

                // Expose for native Android WebView touch-swipe hook
                window.__gfSetBarsHidden = (hidden) => {
                  if (Date.now() - lastToggleAt < 200) return;
                  setBarsHidden(Boolean(hidden));
                };

                document.addEventListener('focusin', () => {
                  if (isComposerFocused()) setBarsHidden(false);
                }, true);

                // 1. Capture-phase scroll listener
                document.addEventListener('scroll', (ev) => {
                  if (!root.hasAttribute('data-gf-enabled')) return;
                  const target = ev.target === document ? (document.scrollingElement || document.documentElement) : ev.target;
                  if (!target || typeof target.scrollTop !== 'number') return;
                  if (isIgnoredArea(target)) return;
                  if ((target.scrollHeight || 0) - (target.clientHeight || 0) < 60) return;

                  const currentTop = target.scrollTop;
                  const prevTop = lastScrollMap.has(target) ? lastScrollMap.get(target) : currentTop;
                  lastScrollMap.set(target, currentTop);

                  if (Date.now() - lastToggleAt < 240) return;

                  const delta = currentTop - prevTop;
                  if (currentTop <= 20) {
                    setBarsHidden(false);
                  } else if (delta > 6 && currentTop > 30 && !isComposerFocused()) {
                    setBarsHidden(true);
                  } else if (delta < -6) {
                    setBarsHidden(false);
                  }
                }, { capture: true, passive: true });

                // 2. Touch swipe backup for mobile WebView nested scrollers
                let touchStartY = null;
                let touchInIgnored = false;
                document.addEventListener('touchstart', (ev) => {
                  if (!ev.touches || ev.touches.length !== 1) return;
                  const t = ev.target;
                  touchInIgnored = isIgnoredArea(t) || Boolean(t && t.closest && t.closest('input-container, .input-area-container, .bottom-container'));
                  touchStartY = ev.touches[0].clientY;
                }, { capture: true, passive: true });

                document.addEventListener('touchmove', (ev) => {
                  if (touchInIgnored || touchStartY === null || !ev.touches || ev.touches.length !== 1) return;
                  if (!root.hasAttribute('data-gf-enabled') || isComposerFocused()) return;
                  if (Date.now() - lastToggleAt < 240) return;

                  const curY = ev.touches[0].clientY;
                  const diff = touchStartY - curY; // positive = finger moving up (scrolling down)
                  if (diff > 28) {
                    setBarsHidden(true);
                    touchStartY = curY;
                  } else if (diff < -24) {
                    setBarsHidden(false);
                    touchStartY = curY;
                  }
                }, { capture: true, passive: true });

                document.addEventListener('touchend', () => {
                  touchStartY = null;
                  touchInIgnored = false;
                }, { capture: true, passive: true });
              } catch (_) {}
            }
          } catch (_) {}
        })();
        """.trimIndent()
    }
}
