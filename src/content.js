(function () {
  const STYLE_ID = "gemini-fixer-dynamic-style";
  const BANGLA_UNICODE_RANGE = "U+0980-09FF, U+200C-200D, U+25CC";
  const SYSTEM_BANGLA_FALLBACKS = [
    "Noto Sans Bengali",
    "Kohinoor Bangla",
    "Bangla Sangam MN",
    "Nirmala UI",
    "Kalpurush",
    "SolaimanLipi",
    "Vrinda",
    "Lohit Bengali"
  ];

  function escapeCssString(str) {
    return String(str).replace(/\\/g, "\\\\").replace(/"/g, '\\"');
  }

  function ensureStyleElement() {
    let style = document.getElementById(STYLE_ID);
    if (!style) {
      style = document.createElement("style");
      style.id = STYLE_ID;
      const target = document.head || document.documentElement;
      if (target) {
        target.appendChild(style);
      }
    }
    return style;
  }

  function buildBanglaFontFaceRules(fontName, sizeAdjustPercent) {
    const hasCustom = Boolean(fontName);
    const sizeAdjustRule = `size-adjust: ${sizeAdjustPercent}%;`;

    if (hasCustom) {
      const f = escapeCssString(fontName);
      return `
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 599;
  src: local("${f} Regular"), local("${f}");
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 600 900;
  src: local("${f} Bold"), local("${f} SemiBold"), local("${f} Medium"), local("${f}");
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: italic;
  font-weight: 100 599;
  src: local("${f} Italic"), local("${f}");
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: italic;
  font-weight: 600 900;
  src: local("${f} Bold Italic"), local("${f} Bold"), local("${f}");
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
`;
    }

    const regularSrc = SYSTEM_BANGLA_FALLBACKS.map((n) => `local("${escapeCssString(n)}")`).join(", ");
    const boldSrc = SYSTEM_BANGLA_FALLBACKS.flatMap((n) => [
      `local("${escapeCssString(n)} Bold")`,
      `local("${escapeCssString(n)}")`
    ]).join(", ");

    return `
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 100 599;
  src: ${regularSrc};
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
@font-face {
  font-family: "GeminiFixerBangla";
  font-style: normal;
  font-weight: 600 900;
  src: ${boldSrc};
  unicode-range: ${BANGLA_UNICODE_RANGE};
  ${sizeAdjustRule}
}
`;
  }

  function applySettings(rawSettings) {
    const settings = Object.assign({}, window.GF_DEFAULTS, rawSettings || {});
    const root = document.documentElement;
    if (!root) return;

    const styleEl = ensureStyleElement();

    if (!settings.enabled) {
      root.removeAttribute("data-gf-enabled");
      root.removeAttribute("data-gf-theme");
      root.removeAttribute("data-gf-custom-font");
      root.removeAttribute("data-gf-custom-size");
      if (styleEl) styleEl.textContent = "";
      return;
    }

    root.setAttribute("data-gf-enabled", "true");

    if (settings.theme && settings.theme !== "default") {
      root.setAttribute("data-gf-theme", settings.theme);
    } else {
      root.removeAttribute("data-gf-theme");
    }

    const enFont = settings.englishFontAvailable && settings.englishFont ? settings.englishFont.trim() : "";
    const bnFont = settings.banglaFontAvailable && settings.banglaFont ? settings.banglaFont.trim() : "";
    const enSize = Math.max(10, Math.min(36, Number(settings.englishSize) || 16));
    const bnSize = Math.max(10, Math.min(40, Number(settings.banglaSize) || 18));
    const lineHeight = Math.max(1.2, Math.min(2.4, Number(settings.lineHeight) || 1.65));

    const needsBanglaFace = Boolean(bnFont) || bnSize !== enSize;
    const sizeAdjustPercent = ((bnSize / enSize) * 100).toFixed(2);

    const fontStack = [];
    if (needsBanglaFace) {
      fontStack.push('"GeminiFixerBangla"');
    }
    if (enFont) {
      fontStack.push(`"${escapeCssString(enFont)}"`);
    }
    fontStack.push('"Google Sans Text"', '"Google Sans"', "Roboto", "-apple-system", "BlinkMacSystemFont", "Segoe UI", "sans-serif");

    const hasCustomFont = Boolean(enFont || needsBanglaFace);
    root.setAttribute("data-gf-custom-font", hasCustomFont ? "true" : "false");
    root.setAttribute("data-gf-custom-size", "true");

    let css = "";
    if (needsBanglaFace) {
      css += buildBanglaFontFaceRules(bnFont, sizeAdjustPercent);
    }

    css += `
:root {
  --gf-font-family: ${fontStack.join(", ")};
  --gf-en-size: ${enSize}px;
  --gf-bn-size: ${bnSize}px;
  --gf-line-height: ${lineHeight};
}
`;

    if (styleEl) {
      styleEl.textContent = css;
    }
  }

  function loadAndApply() {
    chrome.storage.sync.get(window.GF_DEFAULTS, (items) => {
      if (chrome.runtime.lastError) {
        chrome.storage.local.get(window.GF_DEFAULTS, (localItems) => {
          applySettings(localItems);
        });
        return;
      }
      applySettings(items);
    });
  }

  // Apply as early as possible
  loadAndApply();

  // Keep style element attached to <head> once DOM is ready so it wins cascade order
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", () => {
      const styleEl = document.getElementById(STYLE_ID);
      if (styleEl && document.head && styleEl.parentNode !== document.head) {
        document.head.appendChild(styleEl);
      }
    });
  }

  // Live updates when settings change in storage
  chrome.storage.onChanged.addListener((changes, areaName) => {
    if (areaName !== "sync" && areaName !== "local") return;
    loadAndApply();
  });

  // Direct message listener for instant feedback from popup
  chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
    if (message && message.type === "GF_UPDATE_SETTINGS") {
      applySettings(message.settings);
      sendResponse({ ok: true });
    }
  });

  // Auto-hide topbar and bottom textbar on scroll down, reveal on scroll up
  const lastScrollMap = new WeakMap();
  let barsHidden = false;
  let lastToggleAt = 0;

  function isComposerFocused() {
    const active = document.activeElement;
    if (!active) return false;
    return Boolean(
      active.closest("input-container, .input-area-container, rich-textarea, .ql-editor") ||
      active.tagName === "TEXTAREA" ||
      active.tagName === "INPUT" ||
      active.isContentEditable
    );
  }

  function setBarsHidden(hidden) {
    const root = document.documentElement;
    if (!root || barsHidden === hidden) return;
    barsHidden = hidden;
    lastToggleAt = Date.now();
    if (hidden) {
      root.setAttribute("data-gf-bars-hidden", "true");
    } else {
      root.removeAttribute("data-gf-bars-hidden");
    }
  }

  document.addEventListener("focusin", () => {
    if (isComposerFocused()) setBarsHidden(false);
  }, true);

  document.addEventListener("scroll", (ev) => {
    const root = document.documentElement;
    if (!root || !root.hasAttribute("data-gf-enabled")) return;
    const target = ev.target === document ? (document.scrollingElement || root) : ev.target;
    if (!target || typeof target.scrollTop !== "number") return;
    if (target.closest && target.closest("bard-sidenav, side-navigation-v2, mat-sidenav, .mat-drawer, .cdk-overlay-container, pre, code-block")) {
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
})();
