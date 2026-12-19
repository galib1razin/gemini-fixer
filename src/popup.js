(function () {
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

  // DOM elements
  const enabledToggle = document.getElementById("enabledToggle");
  const controlsContainer = document.getElementById("controlsContainer");
  const themeButtons = Array.from(document.querySelectorAll(".theme-btn"));

  const enFontInput = document.getElementById("enFontInput");
  const enFontClear = document.getElementById("enFontClear");
  const enFontStatus = document.getElementById("enFontStatus");
  const enSizeRange = document.getElementById("enSizeRange");
  const enSizeValue = document.getElementById("enSizeValue");
  const enSizeDec = document.getElementById("enSizeDec");
  const enSizeInc = document.getElementById("enSizeInc");

  const bnFontInput = document.getElementById("bnFontInput");
  const bnFontClear = document.getElementById("bnFontClear");
  const bnFontStatus = document.getElementById("bnFontStatus");
  const bnSizeRange = document.getElementById("bnSizeRange");
  const bnSizeValue = document.getElementById("bnSizeValue");
  const bnSizeDec = document.getElementById("bnSizeDec");
  const bnSizeInc = document.getElementById("bnSizeInc");

  const lineHeightRange = document.getElementById("lineHeightRange");
  const lineHeightValue = document.getElementById("lineHeightValue");

  const previewCard = document.getElementById("previewCard");
  const previewText = document.getElementById("previewText");
  const fontCountEl = document.getElementById("fontCount");
  const resetBtn = document.getElementById("resetBtn");
  const fontDataList = document.getElementById("gfFontList");

  let state = Object.assign({}, window.GF_DEFAULTS);
  // Map of lowercase name -> canonical installed font name
  const installedFontsMap = new Map();
  let fontListLoaded = false;

  // Dynamic <style> for popup live preview @font-face
  const previewStyleEl = document.createElement("style");
  document.head.appendChild(previewStyleEl);

  function escapeCssString(str) {
    return String(str).replace(/\\/g, "\\\\").replace(/"/g, '\\"');
  }

  // Fallback check via Canvas text measurement if chrome.fontSettings is unavailable
  const canvas = document.createElement("canvas");
  const ctx = canvas.getContext("2d");

  function isFontInstalledCanvasFallback(fontName) {
    if (!ctx || !fontName) return false;
    const sample = "mmmmmmmmmmlliবাংলা০১২৩৪৫৬৭৮৯";
    const bases = ["monospace", "sans-serif", "serif"];
    for (const base of bases) {
      ctx.font = `72px ${base}`;
      const baseWidth = ctx.measureText(sample).width;
      ctx.font = `72px "${escapeCssString(fontName)}", ${base}`;
      const testWidth = ctx.measureText(sample).width;
      if (testWidth !== baseWidth) {
        return true;
      }
    }
    return false;
  }

  function resolveInstalledFont(rawName) {
    const trimmed = (rawName || "").trim();
    if (!trimmed) {
      return { name: "", available: false, empty: true };
    }
    if (fontListLoaded) {
      const match = installedFontsMap.get(trimmed.toLowerCase());
      if (match) {
        return { name: match, available: true, empty: false };
      }
      return { name: trimmed, available: false, empty: false };
    }
    const available = isFontInstalledCanvasFallback(trimmed);
    return { name: trimmed, available, empty: false };
  }

  function updateStatusPill(el, result) {
    el.classList.remove("ok", "missing");
    if (result.empty) {
      el.textContent = "Default";
    } else if (result.available) {
      el.textContent = "✓ Installed";
      el.classList.add("ok");
    } else {
      el.textContent = "✕ Not on PC";
      el.classList.add("missing");
    }
  }

  function updatePreview() {
    previewCard.setAttribute("data-preview-theme", state.theme || "default");

    const enFont = state.englishFontAvailable && state.englishFont ? state.englishFont : "";
    const bnFont = state.banglaFontAvailable && state.banglaFont ? state.banglaFont : "";
    const enSize = Number(state.englishSize) || 16;
    const bnSize = Number(state.banglaSize) || 18;
    const lineHeight = Number(state.lineHeight) || 1.65;

    const sizeAdjustPercent = ((bnSize / enSize) * 100).toFixed(2);
    const bnSrc = bnFont
      ? `local("${escapeCssString(bnFont)} Regular"), local("${escapeCssString(bnFont)}")`
      : SYSTEM_BANGLA_FALLBACKS.map((n) => `local("${escapeCssString(n)}")`).join(", ");

    previewStyleEl.textContent = `
@font-face {
  font-family: "GFPreviewBangla";
  src: ${bnSrc};
  unicode-range: ${BANGLA_UNICODE_RANGE};
  size-adjust: ${sizeAdjustPercent}%;
}
`;

    const stack = ['"GFPreviewBangla"'];
    if (enFont) {
      stack.push(`"${escapeCssString(enFont)}"`);
    }
    stack.push("-apple-system", "BlinkMacSystemFont", '"Segoe UI"', "sans-serif");

    previewText.style.fontFamily = stack.join(", ");
    previewText.style.fontSize = `${enSize}px`;
    previewText.style.lineHeight = String(lineHeight);
  }

  function renderUI() {
    enabledToggle.checked = Boolean(state.enabled);
    controlsContainer.classList.toggle("disabled", !state.enabled);

    themeButtons.forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.theme === state.theme);
    });

    enFontInput.value = state.englishFont || "";
    bnFontInput.value = state.banglaFont || "";

    const enRes = resolveInstalledFont(state.englishFont);
    const bnRes = resolveInstalledFont(state.banglaFont);
    state.englishFontAvailable = enRes.available;
    state.banglaFontAvailable = bnRes.available;

    updateStatusPill(enFontStatus, enRes);
    updateStatusPill(bnFontStatus, bnRes);

    enSizeRange.value = String(state.englishSize);
    enSizeValue.textContent = `${state.englishSize}px`;

    bnSizeRange.value = String(state.banglaSize);
    bnSizeValue.textContent = `${state.banglaSize}px`;

    lineHeightRange.value = String(state.lineHeight);
    lineHeightValue.textContent = Number(state.lineHeight).toFixed(2);

    updatePreview();
  }

  let saveTimer = null;
  function persistAndNotify(immediate) {
    updatePreview();

    const save = () => {
      chrome.storage.sync.set(state, () => {
        if (chrome.runtime.lastError) {
          chrome.storage.local.set(state);
        }
      });
    };

    clearTimeout(saveTimer);
    if (immediate) {
      save();
    } else {
      saveTimer = setTimeout(save, 60);
    }
  }

  function loadSystemFonts(callback) {
    if (chrome.fontSettings && chrome.fontSettings.getFontList) {
      chrome.fontSettings.getFontList((fonts) => {
        if (!chrome.runtime.lastError && Array.isArray(fonts) && fonts.length > 0) {
          fontListLoaded = true;
          const uniqueNames = new Set();

          for (const f of fonts) {
            const canonical = f.fontId || f.displayName;
            if (!canonical) continue;
            uniqueNames.add(canonical);
            installedFontsMap.set(canonical.toLowerCase(), canonical);
            if (f.displayName) {
              installedFontsMap.set(f.displayName.toLowerCase(), canonical);
            }
          }

          const sorted = Array.from(uniqueNames).sort((a, b) => a.localeCompare(b));
          const frag = document.createDocumentFragment();
          for (const name of sorted) {
            const opt = document.createElement("option");
            opt.value = name;
            frag.appendChild(opt);
          }
          fontDataList.innerHTML = "";
          fontDataList.appendChild(frag);
          fontCountEl.textContent = `${sorted.length} PC fonts detected`;
        } else {
          fontCountEl.textContent = "Using local font detection";
        }
        callback();
      });
    } else {
      fontCountEl.textContent = "Using local font detection";
      callback();
    }
  }

  // Event listeners
  enabledToggle.addEventListener("change", () => {
    state.enabled = enabledToggle.checked;
    controlsContainer.classList.toggle("disabled", !state.enabled);
    persistAndNotify(true);
  });

  themeButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      state.theme = btn.dataset.theme;
      themeButtons.forEach((b) => b.classList.toggle("active", b === btn));
      persistAndNotify(true);
    });
  });

  function handleFontInput(which, rawVal) {
    const res = resolveInstalledFont(rawVal);
    if (which === "en") {
      state.englishFont = res.available ? res.name : rawVal.trim();
      state.englishFontAvailable = res.available;
      updateStatusPill(enFontStatus, res);
    } else {
      state.banglaFont = res.available ? res.name : rawVal.trim();
      state.banglaFontAvailable = res.available;
      updateStatusPill(bnFontStatus, res);
    }
    persistAndNotify();
  }

  enFontInput.addEventListener("input", () => handleFontInput("en", enFontInput.value));
  bnFontInput.addEventListener("input", () => handleFontInput("bn", bnFontInput.value));

  enFontClear.addEventListener("click", () => {
    enFontInput.value = "";
    handleFontInput("en", "");
    enFontInput.focus();
  });

  bnFontClear.addEventListener("click", () => {
    bnFontInput.value = "";
    handleFontInput("bn", "");
    bnFontInput.focus();
  });

  function setEnSize(val) {
    const clamped = Math.max(12, Math.min(28, Number(val) || 16));
    state.englishSize = clamped;
    enSizeRange.value = String(clamped);
    enSizeValue.textContent = `${clamped}px`;
    persistAndNotify();
  }

  function setBnSize(val) {
    const clamped = Math.max(12, Math.min(32, Number(val) || 18));
    state.banglaSize = clamped;
    bnSizeRange.value = String(clamped);
    bnSizeValue.textContent = `${clamped}px`;
    persistAndNotify();
  }

  enSizeRange.addEventListener("input", () => setEnSize(enSizeRange.value));
  enSizeDec.addEventListener("click", () => setEnSize(state.englishSize - 1));
  enSizeInc.addEventListener("click", () => setEnSize(state.englishSize + 1));

  bnSizeRange.addEventListener("input", () => setBnSize(bnSizeRange.value));
  bnSizeDec.addEventListener("click", () => setBnSize(state.banglaSize - 1));
  bnSizeInc.addEventListener("click", () => setBnSize(state.banglaSize + 1));

  lineHeightRange.addEventListener("input", () => {
    state.lineHeight = Number(lineHeightRange.value);
    lineHeightValue.textContent = state.lineHeight.toFixed(2);
    persistAndNotify();
  });

  resetBtn.addEventListener("click", () => {
    state = Object.assign({}, window.GF_DEFAULTS);
    renderUI();
    persistAndNotify(true);
  });

  // Init: load PC fonts, then load saved settings
  loadSystemFonts(() => {
    chrome.storage.sync.get(window.GF_DEFAULTS, (items) => {
      if (chrome.runtime.lastError) {
        chrome.storage.local.get(window.GF_DEFAULTS, (localItems) => {
          state = Object.assign({}, window.GF_DEFAULTS, localItems);
          renderUI();
        });
        return;
      }
      state = Object.assign({}, window.GF_DEFAULTS, items);
      renderUI();
    });
  });
})();
