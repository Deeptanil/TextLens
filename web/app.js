(function () {
  const REPO = "Deeptanil/TextLens";
  const RELEASES_API = `https://api.github.com/repos/${REPO}/releases?per_page=8`;

  // Theme initialization & toggle
  const root = document.documentElement;
  const savedTheme = localStorage.getItem("textlens-theme");
  const prefersDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  const initialTheme = savedTheme || (prefersDark ? "dark" : "light");
  root.setAttribute("data-theme", initialTheme);

  const themeBtn = document.getElementById("themeToggle");
  const themeLabel = document.getElementById("themeLabel");
  function syncThemeLabel() {
    if (!themeLabel) return;
    themeLabel.textContent = root.getAttribute("data-theme") === "dark" ? "LIGHT" : "DARK";
  }
  syncThemeLabel();

  if (themeBtn) {
    themeBtn.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
      root.setAttribute("data-theme", next);
      localStorage.setItem("textlens-theme", next);
      syncThemeLabel();
    });
  }

  // Interactive Phone Overlay Demo
  const blocks = Array.from(document.querySelectorAll(".ocr-block"));
  const floatingBar = document.getElementById("demoFloatingBar");
  const floatingText = document.getElementById("demoSelectedText");
  const entityBtn = document.getElementById("demoEntityBtn");
  const copyBtn = document.getElementById("demoCopyBtn");
  const copyAllBtn = document.getElementById("demoCopyAllBtn");
  const clearBtn = document.getElementById("demoClearBtn");
  const toastEl = document.getElementById("demoToast");
  const granularityBtn = document.getElementById("demoGranularity");
  const translateBtn = document.getElementById("demoTranslateBtn");
  const translatePill = document.getElementById("demoTranslatePill");
  const translateClose = document.getElementById("demoTranslateClose");
  const qrBlock = document.getElementById("demoQrBlock");
  let translateOn = false;
  let selectedQr = null;

  function detectEntity(text) {
    if (/https?:\/\/|textlens\.deeptanil\.in/i.test(text)) return "OPEN";
    if (/\+?\d[\d\s\-]{6,}\d/.test(text)) return "CALL";
    if (/\S+@\S+\.\S+/.test(text)) return "MAIL";
    return null;
  }

  function updateDemoSelection() {
    if (!floatingBar || !floatingText || !entityBtn) return;

    if (selectedQr) {
      floatingBar.style.display = "flex";
      floatingText.textContent = selectedQr;
      entityBtn.style.display = "inline-flex";
      entityBtn.textContent = "OPEN";
      return;
    }

    const selected = blocks.filter((b) => b.classList.contains("selected"));
    const joined = selected
      .map((b) => (translateOn ? b.dataset.translated : b.dataset.text) || "")
      .join(" ")
      .trim();

    if (selected.length === 0) {
      floatingBar.style.display = "none";
      return;
    }

    floatingBar.style.display = "flex";
    floatingText.textContent = joined;
    const entity = detectEntity(joined);
    if (entity) {
      entityBtn.style.display = "inline-flex";
      entityBtn.textContent = entity;
    } else {
      entityBtn.style.display = "none";
    }
  }

  blocks.forEach((b) => {
    b.addEventListener("click", () => {
      selectedQr = null;
      if (qrBlock) qrBlock.classList.remove("selected");
      b.classList.toggle("selected");
      updateDemoSelection();
    });
  });

  if (qrBlock) {
    qrBlock.addEventListener("click", () => {
      blocks.forEach((b) => b.classList.remove("selected"));
      const isAlready = qrBlock.classList.toggle("selected");
      selectedQr = isAlready ? qrBlock.dataset.qr : null;
      updateDemoSelection();
    });
  }

  function setTranslateMode(enabled) {
    translateOn = enabled;
    if (translateBtn) translateBtn.classList.toggle("active-translate", enabled);
    if (translatePill) translatePill.style.display = enabled ? "inline-flex" : "none";
    blocks.forEach((b) => {
      b.classList.toggle("translated", enabled);
      b.textContent = (enabled ? b.dataset.translated : b.dataset.text) || "";
    });
    updateDemoSelection();
  }

  if (translateBtn) {
    translateBtn.addEventListener("click", () => setTranslateMode(!translateOn));
  }
  if (translateClose) {
    translateClose.addEventListener("click", () => setTranslateMode(false));
  }

  function showToast(msg) {
    if (!toastEl) return;
    toastEl.textContent = msg;
    toastEl.classList.add("show");
    setTimeout(() => toastEl.classList.remove("show"), 1300);
  }

  if (copyBtn) {
    copyBtn.addEventListener("click", () => showToast("Copied selection"));
  }
  if (copyAllBtn) {
    copyAllBtn.addEventListener("click", () => showToast("Copied all text"));
  }
  if (clearBtn) {
    clearBtn.addEventListener("click", () => {
      selectedQr = null;
      if (qrBlock) qrBlock.classList.remove("selected");
      blocks.forEach((b) => b.classList.remove("selected"));
      updateDemoSelection();
    });
  }
  if (granularityBtn) {
    const modes = ["PARA", "LINE", "WORD"];
    granularityBtn.addEventListener("click", () => {
      const idx = modes.indexOf(granularityBtn.textContent.trim());
      granularityBtn.textContent = modes[(idx + 1) % modes.length];
    });
  }

  // Copy ADB command button in Guides section
  const copyAdbBtn = document.getElementById("copyAdbBtn");
  const adbCommandEl = document.getElementById("adbCommandText");
  if (copyAdbBtn && adbCommandEl) {
    copyAdbBtn.addEventListener("click", () => {
      const cmd = adbCommandEl.textContent.trim();
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(cmd).then(() => {
          copyAdbBtn.textContent = "COPIED";
          setTimeout(() => {
            copyAdbBtn.textContent = "COPY";
          }, 1500);
        });
      }
    });
  }
  updateDemoSelection();

  // Live GitHub Releases Loader
  const heroDownloadBtn = document.getElementById("heroDownloadBtn");
  const heroVersionPill = document.getElementById("heroVersionPill");
  const navVersionPill = document.getElementById("navVersionPill");
  const latestVersionTitle = document.getElementById("latestVersionTitle");
  const latestVersionMeta = document.getElementById("latestVersionMeta");
  const latestDownloadBtn = document.getElementById("latestDownloadBtn");
  const releaseListEl = document.getElementById("releaseList");
  const betaToggle = document.getElementById("includeBetaToggle");

  let cachedReleases = [];

  function formatSize(bytes) {
    if (!bytes) return "";
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function formatDate(iso) {
    if (!iso) return "";
    return new Date(iso).toLocaleDateString("en-US", {
      year: "numeric",
      month: "short",
      day: "numeric"
    });
  }

  function renderReleases() {
    const includeBeta = betaToggle ? betaToggle.checked : false;
    const filtered = cachedReleases.filter((r) => !r.draft && (includeBeta || !r.prerelease));
    const latest = filtered[0];

    if (latest) {
      const apkAsset = (latest.assets || []).find((a) => a.name.endsWith(".apk"));
      const apkUrl = apkAsset ? apkAsset.browser_download_url : latest.html_url;
      const ver = latest.tag_name;

      if (navVersionPill) navVersionPill.textContent = ver;
      if (heroVersionPill) heroVersionPill.textContent = ver;
      if (heroDownloadBtn) {
        heroDownloadBtn.href = apkUrl;
        heroDownloadBtn.textContent = `DOWNLOAD APK (${ver})`;
      }
      if (latestVersionTitle) {
        latestVersionTitle.textContent = `LATEST RELEASE ${ver}`;
      }
      if (latestVersionMeta) {
        const parts = [
          apkAsset ? apkAsset.name : "Signed APK",
          apkAsset ? formatSize(apkAsset.size) : "",
          formatDate(latest.published_at)
        ].filter(Boolean);
        latestVersionMeta.textContent = parts.join(" · ");
      }
      if (latestDownloadBtn) {
        latestDownloadBtn.href = apkUrl;
      }
    }

    if (releaseListEl) {
      if (filtered.length === 0) {
        releaseListEl.innerHTML = `<div class="release-row"><span class="kicker">No releases found.</span></div>`;
        return;
      }
      releaseListEl.innerHTML = filtered
        .slice(0, 5)
        .map((rel) => {
          const apk = (rel.assets || []).find((a) => a.name.endsWith(".apk"));
          const url = apk ? apk.browser_download_url : rel.html_url;
          const badge = rel.prerelease ? "BETA" : "STABLE";
          const size = apk ? formatSize(apk.size) : "";
          return `
            <div class="release-row">
              <div class="release-meta">
                <strong>${rel.tag_name}</strong>
                <span class="version-pill">${badge}</span>
                <span class="kicker">${size} · ${formatDate(rel.published_at)}</span>
              </div>
              <a class="btn btn-outline btn-sm" href="${url}" target="_blank" rel="noopener">
                DOWNLOAD APK
              </a>
            </div>
          `;
        })
        .join("");
    }
  }

  if (betaToggle) {
    betaToggle.addEventListener("change", renderReleases);
  }

  fetch(RELEASES_API, { headers: { Accept: "application/vnd.github+json" } })
    .then((res) => (res.ok ? res.json() : Promise.reject(new Error("GitHub API error"))))
    .then((data) => {
      if (Array.isArray(data)) {
        cachedReleases = data;
        renderReleases();
      }
    })
    .catch(() => {
      if (releaseListEl) {
        releaseListEl.innerHTML = `
          <div class="release-row">
            <span class="kicker">View all signed APK releases directly on GitHub.</span>
            <a class="btn btn-outline btn-sm" href="https://github.com/${REPO}/releases" target="_blank" rel="noopener">OPEN RELEASES</a>
          </div>
        `;
      }
    });
})();
