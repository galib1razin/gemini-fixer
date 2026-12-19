(function (global) {
  const GF_DEFAULTS = {
    enabled: true,
    theme: "default", // "default" | "sepia" | "midnight"
    englishFont: "Times New Roman",
    englishFontAvailable: true,
    englishSize: 16,
    banglaFont: "Kona",
    banglaFontAvailable: true,
    banglaSize: 18,
    lineHeight: 1.65
  };

  global.GF_DEFAULTS = GF_DEFAULTS;
})(typeof window !== "undefined" ? window : self);
