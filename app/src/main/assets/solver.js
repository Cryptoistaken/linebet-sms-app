(() => {
  if (window.top !== window.self) return;
  if (window.__kiloUiInstalled) return;
  window.__kiloUiInstalled = true;

  const LANG_TZ = { en: "Europe/London", hi: "Asia/Kolkata", fr: "Europe/Paris", ru: "Europe/Moscow" };
  let S = { site: "linebet.com", lang: "en", tz: "auto" };
  try {
    if (window.Android && Android.getSettings) {
      const raw = Android.getSettings();
      if (raw) Object.assign(S, JSON.parse(raw));
    }
  } catch {}
  const activeTz = LANG_TZ[S.lang] || "Europe/London";

  let id = {};
  try {
    if (window.Android && Android.getIdentity) id = JSON.parse(Android.getIdentity() || "{}") || {};
  } catch {}
  try { if (id.platform) Object.defineProperty(Navigator.prototype, "platform", { get: () => String(id.platform), configurable: true }); } catch {}
  try { if (id.hardwareConcurrency) Object.defineProperty(Navigator.prototype, "hardwareConcurrency", { get: () => Number(id.hardwareConcurrency), configurable: true }); } catch {}
  try { if (id.deviceMemory) Object.defineProperty(Navigator.prototype, "deviceMemory", { get: () => Number(id.deviceMemory), configurable: true }); } catch {}

  const OrigDTF = Intl.DateTimeFormat;
  function tzOffsetMinutes(date, tz) {
    try {
      const dtf = new OrigDTF("en-US", { timeZone: tz, hour12: false, year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit", second: "2-digit" });
      const map = {};
      for (const p of dtf.formatToParts(date)) map[p.type] = p.value;
      let h = parseInt(map.hour, 10);
      if (h === 24) h = 0;
      const asUTC = Date.UTC(parseInt(map.year, 10), parseInt(map.month, 10) - 1, parseInt(map.day, 10), h, parseInt(map.minute, 10), parseInt(map.second, 10));
      return Math.round((asUTC - date.getTime()) / 60000);
    } catch { return -date.getTimezoneOffset(); }
  }
  try {
    const origGetOffset = Date.prototype.getTimezoneOffset;
    Date.prototype.getTimezoneOffset = function () {
      try { return -tzOffsetMinutes(this, activeTz); } catch { return origGetOffset.call(this); }
    };
    const WrappedDTF = function (locales, options) {
      const opts = Object.assign({}, options || {});
      if (!opts.timeZone) opts.timeZone = activeTz;
      return new OrigDTF(locales, opts);
    };
    WrappedDTF.prototype = OrigDTF.prototype;
    if (OrigDTF.supportedValuesOf) WrappedDTF.supportedValuesOf = OrigDTF.supportedValuesOf.bind(OrigDTF);
    Object.setPrototypeOf(WrappedDTF, OrigDTF);
    Intl.DateTimeFormat = WrappedDTF;
  } catch {}
})();

(() => {
  if (window.top !== window.self) return;
  if (window.__lbInstalled) return;
  window.__lbInstalled = true;

  const CLIENT = "c5e31d5915661de4393e3f1489b00ebc4497dd48";
  const rawFetch = window.fetch.bind(window);
  const cap = { extra: "", session: "", moduleText: "", k2: "", xhdToken: "", captchaSuccess: null, sms200: false, smsStatus: 0, smsText: "" };
  window.__lbCap = cap; window.__lbLog = [];
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  async function waitFor(fn, timeoutMs, step = 80) {
    const end = Date.now() + timeoutMs;
    for (;;) {
      const v = fn();
      if (v) return v;
      if (Date.now() >= end) return null;
      await sleep(step);
    }
  }
  const say = (m) => { try { if (window.Android && Android.status) Android.status(String(m)); } catch {} };
  const emit = (t, d) => { try { if (window.Android && Android.event) Android.event(String(t), d == null ? "" : String(d)); } catch {} };
  let gen = 0;
  let hideTimer = null;
  try {
    const css = ".s-swal2--captcha,.s-swal2--captcha *,.s-swal2-captcha-popup,.s-swal2-captcha-popup *,#huntCaptcha{visibility:hidden!important;opacity:0!important;pointer-events:none!important}";
    const addHideCss = () => {
      try {
        if (document.getElementById("__lbHideStyle")) return;
        const st = document.createElement("style");
        st.id = "__lbHideStyle";
        st.textContent = css;
        (document.head || document.documentElement).appendChild(st);
      } catch {}
    };
    addHideCss();
    if (!document.getElementById("__lbHideStyle")) {
      document.addEventListener("DOMContentLoaded", addHideCss, { once: true });
    }
  } catch {}
  function hideCaptcha() {
    try {
      for (const el of document.querySelectorAll(".s-swal2--captcha, .s-swal2-captcha-popup, #huntCaptcha")) {
        el.style.setProperty("visibility", "hidden", "important");
        el.style.setProperty("opacity", "0", "important");
        el.style.setProperty("pointer-events", "none", "important");
      }
    } catch {}
  }
  function startHide() { if (!hideTimer) hideTimer = setInterval(hideCaptcha, 500); hideCaptcha(); }
  function stopHide() { if (hideTimer) { clearInterval(hideTimer); hideTimer = null; } }
  function closeCaptchaModal() {
    try {
      const roots = new Set();
      for (const el of document.querySelectorAll(".s-swal2--captcha, .s-swal2-captcha-popup")) {
        roots.add(el.closest(".swal2-container") || el);
      }
      for (const r of roots) {
        const b = r.querySelector(".swal2-close, .swal2-confirm, button");
        if (b) { try { b.click(); } catch {} }
      }
    } catch {}
  }
  function resetState() {
    cap.extra = ""; cap.session = ""; cap.moduleText = ""; cap.k2 = ""; cap.xhdToken = "";
    cap.captchaSuccess = null; cap.sms200 = false; cap.smsStatus = 0; cap.smsText = "";
  }
  window.__lbStop = () => { gen++; stopHide(); say("Stopped."); };
  window.__lbReset = () => { gen++; stopHide(); resetState(); closeCaptchaModal(); };

  function isVisible(el) {
    try {
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      return cs.display !== "none" && cs.visibility !== "hidden" && Number(cs.opacity) > 0 && r.width > 0 && r.height > 0;
    } catch { return false; }
  }
  function closeBtnIn(el) {
    const sels = [".swal2-close", ".ui-popup__close", '[data-test="ui-popup-close"]', ".ui-notification-base__close", ".ui-notification-close", '[aria-label*="close" i]', '[title*="close" i]'];
    for (const s of sels) {
      for (const b of el.querySelectorAll(s)) if (isVisible(b)) return b;
    }
    return [...el.querySelectorAll("button")].find((b) => /^(ok|got it|close|×|x)$/i.test((b.innerText || "").trim()) && isVisible(b)) || null;
  }
  function dismissPopups() {
    try {
      const protect = (el) => !!el.querySelector("#lbPasteBtn, #lbPasteItem, .ui-code-confirm-field-list, input[placeholder='Confirmation code']");
      for (const c of document.querySelectorAll(".swal2-container")) {
        if (c.classList.contains("s-swal2--captcha") || c.querySelector(".s-swal2-captcha-popup")) continue;
        if (!isVisible(c) || protect(c)) continue;
        const b = closeBtnIn(c);
        if (b) { try { b.click(); } catch {} }
      }
      const notifs = new Set();
      for (const n of document.querySelectorAll(".ui-notification-base, .ui-notification-snackbar, .ui-notification-alert, .notifications-list > *")) {
        const root = n.closest(".ui-notification-base, .ui-notification-snackbar, .notifications-list > li, .notifications-list > div") || n;
        if (isVisible(root) && !protect(root) && !root.closest(".swal2-container")) notifs.add(root);
      }
      for (const n of notifs) {
        const b = closeBtnIn(n);
        if (b) { try { b.click(); } catch {} }
      }
      const popupSel = '.ui-popup, [data-test="ui-popup"], [role="dialog"], [class*="modal"], [class*="popup"]';
      for (const p of document.querySelectorAll(popupSel)) {
        if (p.closest(".swal2-container") || p.classList.contains("swal2-container")) continue;
        if (!isVisible(p) || protect(p)) continue;
        const b = [...p.querySelectorAll('.ui-popup__close, [data-test="ui-popup-close"], .swal2-close, [aria-label*="close" i], [title*="close" i]')].find((x) => isVisible(x));
        if (b) { try { b.click(); } catch {} }
      }
    } catch {}
  }
  function findCodeInput() {
    const cells = [...document.querySelectorAll(".ui-code-confirm-field-list__input")].filter((i) => i.offsetParent !== null);
    if (cells.length) return cells[0];
    const inputs = [...document.querySelectorAll("input")].filter((i) => i.offsetParent !== null);
    let codeInput = inputs.find((i) => !/promo/i.test(i.placeholder || "") && /confirm|code|otp/i.test(((i.placeholder || "") + " " + (i.name || "") + " " + (i.id || "") + " " + (i.getAttribute("aria-label") || ""))));
    if (!codeInput) {
      const label = [...document.querySelectorAll("label,span,div,p")].find((el) => /confirmation code/i.test((el.innerText || "").trim()) && (el.innerText || "").length < 80);
      if (label) {
        const box = label.closest("div,label");
        if (box) codeInput = box.querySelector("input");
      }
    }
    return codeInput || null;
  }
  function visibleEnabled(el) {
    return !!el && el.offsetParent !== null && !el.disabled;
  }
  function findSendButton() {
    const sel = 'button[class*="registration-field-phone-mega-confirmation__submit"], button[class*="registration-field-phone-mega-confirmation-submit"], button[class*="registration-field-phone-mega__send"], button[class*="phone-mega-actions__send"]';
    let list = [...document.querySelectorAll(sel)].filter((b) => b.offsetParent !== null);
    let target = list.find((b) => !b.disabled);
    if (target) return target;
    if (list.length) return list[0];
    const re = /send\s*via\s*sms|envoyer.*sms|отправить.*(смс|sms)|sms.*(भेज|भेजें)|एसएमएस/i;
    return [...document.querySelectorAll("button")].find((b) => b.offsetParent !== null && re.test((b.innerText || "").trim())) || null;
  }
  function findConfirmButton() {
    const direct = [...document.querySelectorAll('button.registration-field-phone-confirmation__button, button[class*="registration-field-phone-confirmation__button"]')].find(visibleEnabled);
    if (direct) return direct;
    const re = /^(confirm|confirmer|подтвердить|पुष्टि(\s*करें)?)$/i;
    return [...document.querySelectorAll("button")].find((b) => visibleEnabled(b) && re.test((b.innerText || "").trim())) || null;
  }
  function findRegisterButton() {
    const direct = [...document.querySelectorAll('button.registration-field-submit__button, button[class*="registration-field-submit__button"]')].find(visibleEnabled);
    if (direct) return direct;
    const accent = [...document.querySelectorAll("button.ui-button--theme-accent.ui-button--block, button.ui-button--theme-accent.ui-button--size-m")].find(visibleEnabled);
    if (accent) return accent;
    const re = /^(register|s['’]?inscrire|зарегистрироваться|पंजीकरण|रजिस्टर(\s*करें)?)$/i;
    return [...document.querySelectorAll("button")].find((b) => visibleEnabled(b) && re.test((b.innerText || "").trim())) || null;
  }
  function ensurePasteButton() {
    if (!cap.sms200) return false;
    if (document.getElementById("lbPasteBtn")) return true;
    const codeInput = findCodeInput();
    if (!codeInput) return false;
    const btn = document.createElement("button");
    btn.id = "lbPasteBtn";
    btn.type = "button";
    btn.textContent = "Paste";
    btn.style.cssText = "display:inline-flex;align-items:center;justify-content:center;width:88px;min-width:88px;height:32px;padding:0;margin:0;border:0;border-radius:8px;background:rgb(44,175,77);color:#fff;font-family:Roboto,Arial,sans-serif;font-size:19px;font-weight:400;line-height:1;text-transform:none;letter-spacing:normal;cursor:pointer;box-shadow:none;white-space:nowrap;vertical-align:middle;box-sizing:border-box;overflow:hidden;text-align:center;";
    btn.addEventListener("click", async () => {
      if (btn.dataset.busy === "1") return;
      let raw = "";
      try { raw = window.Android && Android.clipboard ? String(Android.clipboard() || "") : ""; } catch {}
      const m = raw.match(/(?:^|\D)(\d{5})(?!\d)/);
      const otp = m ? m[1] : "";
      if (!otp) {
        btn.textContent = "No code";
        setTimeout(() => { if (btn.dataset.busy !== "1") btn.textContent = "Paste"; }, 1600);
        say("No 5-digit code found in clipboard.");
        return;
      }
      btn.dataset.busy = "1";
      btn.textContent = "....";
      await window.__lbSubmitOtp(otp);
    });
    const list = codeInput.closest(".ui-code-confirm-field-list");
    if (list) {
      const li = document.createElement("li");
      li.id = "lbPasteItem";
      li.style.cssText = "list-style:none;margin:0 0 0 8px;padding:0;display:flex;align-items:center;justify-content:center;background:transparent;border:0;";
      li.appendChild(btn);
      list.appendChild(li);
      return true;
    }
    const anchor = codeInput.closest(".field-base") || codeInput.closest(".registration-field-phone-confirmation") || codeInput.parentElement;
    if (!anchor || !anchor.parentElement) return false;
    const wrap = document.createElement("div");
    wrap.id = "lbPasteItem";
    wrap.style.cssText = "margin-top:8px;display:flex;justify-content:flex-end;";
    wrap.appendChild(btn);
    anchor.insertAdjacentElement("afterend", wrap);
    return true;
  }
  let pasteTimer = null;
  function startPasteWatch() {
    ensurePasteButton();
    if (!pasteTimer) pasteTimer = setInterval(() => { dismissPopups(); ensurePasteButton(); }, 200);
  }
  startPasteWatch();

  function hdrsObj(h) {
    const o = {};
    try {
      if (!h) return o;
      if (typeof Headers !== "undefined" && h instanceof Headers) h.forEach((v, k) => { o[k.toLowerCase()] = v; });
      else if (Array.isArray(h)) h.forEach(([k, v]) => { o[String(k).toLowerCase()] = String(v); });
      else for (const k of Object.keys(h)) o[k.toLowerCase()] = String(h[k]);
    } catch {}
    return o;
  }

  function interesting(url) {
    try {
      const path = new URL(url, location.href).pathname;
      return path.endsWith("/flexreg-api/flex/v1/confirmation/send-code/sms") ||
        path.includes("/captcha-api/api/v4/captcha/config") ||
        /^\/captcha-api\/api\/v4\/.*\.js$/.test(path) ||
        path.includes("/hd-api/external/verify");
    } catch { return false; }
  }

  function handleNet(url, status, headers, text) {
    let path = "";
    try { path = new URL(url, location.href).pathname; } catch { return; }
    try { window.__lbLog.push("H " + status + " " + path + " " + text.length + " " + (/meta/.test(text) ? "meta" : "")); } catch {}
    if (path.endsWith("/flexreg-api/flex/v1/confirmation/send-code/sms")) {
      if (status === 400) {
        try { const j = JSON.parse(text); if (j && j.meta && j.meta.token && !cap.extra) cap.extra = j.meta.token; } catch {}
      } else if (status === 200) {
        cap.sms200 = true; cap.smsStatus = 200; cap.smsText = text;
      } else if (cap.extra) {
        cap.smsStatus = status; cap.smsText = text;
      }
      return;
    }
    if (path.includes("/captcha-api/api/v4/captcha/config")) {
      const s = headers["x-hunt-captcha-session"] || headers["X-Hunt-Captcha-Session"];
      if (s) cap.session = s;
      return;
    }
    if (/^\/captcha-api\/api\/v4\/.*\.js$/.test(path)) {
      if (text && text.length > 1000) {
        cap.moduleText = text;
        cap.k2 = headers["x-captcha-token"] || headers["X-Captcha-Token"] || "";
      }
      return;
    }
    if (path.includes("/hd-api/external/verify")) {
      try { const j = JSON.parse(text); if (j && j.token) cap.xhdToken = j.token; } catch {}
    }
  }

  window.fetch = function (input, init) {
    const url = typeof input === "string" ? input : (input && (input.url || input.href)) || "";
    const reqHeaders = hdrsObj(init && init.headers);
    if (input && input.headers) Object.assign(reqHeaders, hdrsObj(input.headers));
    if (url.includes("/captcha-api/api/v4/captcha/config")) {
      const s = reqHeaders["x-hunt-captcha-session"];
      if (s) cap.session = s;
    }
    return rawFetch(input, init).then((resp) => {
      if (interesting(resp.url || url)) {
        try {
          const ct = (resp.headers.get("x-captcha-token") || "");
          const head = { "x-captcha-token": ct, "x-hunt-captcha-session": reqHeaders["x-hunt-captcha-session"] || resp.headers.get("x-hunt-captcha-session") || "" };
          resp.clone().text().then((t) => handleNet(resp.url || url, resp.status, head, t)).catch(() => {});
        } catch {}
      }
      return resp;
    });
  };

  const xo = XMLHttpRequest.prototype.open;
  const xs = XMLHttpRequest.prototype.send;
  const xh = XMLHttpRequest.prototype.setRequestHeader;
  XMLHttpRequest.prototype.open = function (m, u, ...rest) {
    this.__lbUrl = String(u || "");
    return xo.call(this, m, u, ...rest);
  };
  XMLHttpRequest.prototype.setRequestHeader = function (k, v) {
    this.__lbHeaders = this.__lbHeaders || {};
    this.__lbHeaders[String(k).toLowerCase()] = String(v);
    return xh.call(this, k, v);
  };
  XMLHttpRequest.prototype.send = function (...args) {
    this.addEventListener("load", () => {
      try {
        const url = this.responseURL || this.__lbUrl || "";
        if (!interesting(url)) return;
        let text = "";
        try {
          if (!this.responseType || this.responseType === "text") text = this.responseText || "";
          else if (this.responseType === "json" && this.response != null) text = typeof this.response === "string" ? this.response : JSON.stringify(this.response);
        } catch {}
        const head = {
          "x-captcha-token": this.getResponseHeader("x-captcha-token") || "",
          "x-hunt-captcha-session": (this.__lbHeaders && this.__lbHeaders["x-hunt-captcha-session"]) || this.getResponseHeader("x-hunt-captcha-session") || "",
        };
        handleNet(url, this.status, head, text);
      } catch {}
    });
    return xs.apply(this, args);
  };

  /* ---------- captcha solver ported from SolverDZ ---------- */
  const TD = new TextDecoder();
  const TE = new TextEncoder();
  function b91(s, alphabet) {
    const out = [];
    let v = 0, b = 0, n = -1;
    for (const ch of s) {
      const i = alphabet.indexOf(ch);
      if (i < 0) continue;
      if (n < 0) n = i;
      else {
        n += i * 91; v |= n << b;
        b += (n & 0x1fff) > 0x58 ? 13 : 14;
        do { out.push(v & 0xff); v >>>= 8; b -= 8; } while (b > 7);
        n = -1;
      }
    }
    if (n > -1) out.push((v | (n << b)) & 0xff);
    return new Uint8Array(out);
  }
  function literals(t) {
    const lits = [];
    let i = 0;
    while (i < t.length) {
      const q = t[i];
      if (q === '"' || q === "'") {
        let j = i + 1, s = "";
        while (j < t.length) {
          if (t[j] === "\\") { s += t[j + 1]; j += 2; continue; }
          if (t[j] === q) break;
          s += t[j++];
        }
        lits.push(s); i = j + 1;
      } else i++;
    }
    return lits;
  }
  const moduleBody = (text) => literals(text).reduce((a, b) => (b.length > a.length ? b : a), "") || text;

  function fieldArt(body) {
    const lits = literals(body);
    const alphabets = [...new Set(lits.filter((s) => s.length >= 80 && s.length <= 100 && !/\s/.test(s) && new Set(s).size >= 60))];
    const longs = [...new Set(lits.filter((s) => s.length >= 500))];
    const isB64 = (s) => /^[A-Za-z0-9+/=\s]+$/.test(s);
    for (const alpha of alphabets) {
      const parts = longs.map((l) => { try { const s = TD.decode(b91(l, alpha)); return isB64(s) && s.length > 200 ? s : null; } catch { return null; } });
      for (let i = 0; i < parts.length; i++) {
        const head = parts[i];
        if (!head || !head.startsWith("UklGR")) continue;
        let joined = head;
        for (let j = i + 1; j < parts.length && parts[j]; j++) joined += parts[j];
        const clean = joined.replace(/\s+/g, "");
        if (clean.length < 1000) continue;
        if (!/^[A-Za-z0-9+/=]+$/.test(clean)) continue;
        return clean;
      }
    }
    return null;
  }

  async function findRing(artB64) {
    const img = new Image();
    img.src = "data:image/webp;base64," + artB64;
    await img.decode();
    const W = img.naturalWidth, H = img.naturalHeight;
    const cvs = document.createElement("canvas");
    cvs.width = W; cvs.height = H;
    const g = cvs.getContext("2d");
    g.drawImage(img, 0, 0);
    const d = g.getImageData(0, 0, W, H).data;
    const L = new Float32Array(W * H);
    for (let i = 0; i < W * H; i++) L[i] = 0.299 * d[i * 4] + 0.587 * d[i * 4 + 1] + 0.114 * d[i * 4 + 2];
    const acc = new Float32Array(W * H);
    for (let y = 2; y < H - 2; y++)
      for (let x = 2; x < W - 2; x++) {
        const i = y * W + x;
        const gx = L[i + 1] - L[i - 1], gy = L[i + W] - L[i - W];
        const mag = Math.hypot(gx, gy);
        if (mag < 28) continue;
        const ux = gx / mag, uy = gy / mag;
        for (let t = 19; t <= 29; t += 0.5)
          for (const s of [1, -1]) {
            const cx = Math.round(x + ux * t * s), cy = Math.round(y + uy * t * s);
            if (cx < 2 || cy < 2 || cx > W - 3 || cy > H - 3) continue;
            acc[cy * W + cx] += mag > 60 ? 2 : 1;
          }
      }
    let best = { s: -1, x: 0, y: 0 };
    for (let y = 5; y < H - 5; y++)
      for (let x = 15; x < W - 15; x++) {
        let s = 0;
        for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) s += acc[(y + dy) * W + x + dx];
        if (s > best.s) best = { s, x, y };
      }
    return { ring: { x: best.x, y: best.y, score: Math.round(best.s) }, W, H };
  }

  function challengeConfig(modText) {
    const body = moduleBody(modText);
    const lits = [...new Set(literals(body))];
    const alph = [...new Set(lits.filter((s) => s.length >= 80 && s.length <= 100 && !/\s/.test(s) && new Set(s).size >= 60))];
    const cand = lits.filter((s) => s.length >= 2 && s.length <= 1600);
    let coords = null, points = null, period = null;
    const keys = (o) => (o && typeof o === "object" && !Array.isArray(o)) ? Object.keys(o).sort().join(",") : "";
    const isCoords = (j) => keys(j) === "slider_pos,start_pos,start_pos_s" && keys(j.start_pos) === "x,y" && typeof j.start_pos.x === "number" && typeof j.start_pos.y === "number" && typeof j.start_pos_s === "number" && typeof j.slider_pos === "number" && j.start_pos.x >= 0 && j.start_pos.x <= 315 && j.start_pos.y >= 0 && j.start_pos.y <= 300 && j.start_pos_s >= 0.1 && j.start_pos_s <= 20 && j.slider_pos > 0 && j.slider_pos < 315;
    const isPeriod = (j) => keys(j) === "amplitude,frequency,phase" && typeof j.amplitude === "number" && typeof j.frequency === "number" && typeof j.phase === "number" && j.amplitude >= 0 && j.amplitude <= 500 && j.frequency >= 0 && j.frequency <= 100 && j.phase >= 0 && j.phase <= 10;
    const isPoints = (j) => Array.isArray(j) && j.length >= 3 && j.length <= 20 && j.every((p) => keys(p) === "x,y" && typeof p.x === "number" && typeof p.y === "number" && p.x >= 0 && p.x <= 315 && p.y >= 0 && p.y <= 300) && j.every((p, i) => i === 0 || p.x > j[i - 1].x);
    const printable = (d) => /^[\x20-\x7e]+$/.test(d);
    for (const a of alph) {
      const frags = [];
      for (const l of cand) {
        let d = ""; try { d = TD.decode(b91(l, a)); } catch { continue; }
        if (!d || !printable(d)) continue;
        const s = d.trim();
        if (/^[\[{]/.test(s) && !(coords && points && period)) {
          try {
            const j = JSON.parse(s);
            if (!coords && isCoords(j)) coords = j;
            else if (!period && isPeriod(j)) period = j;
            else if (!points && isPoints(j)) points = j;
          } catch {}
        }
        if (d.length <= 80) frags.push(d);
      }
      if (coords && points && period) break;
      const ufrags = [...new Set(frags)];
      const allowed = /^[A-Za-z0-9\[\]{}"':,._+\-]+$/;
      const join = (start, pool, maxDepth, ok, set, exhaustive = true) => {
        const used = new Set([start]);
        let bestLen = -1, bestObj = null;
        const check = (t) => {
          if (t.length <= bestLen) return false;
          for (const suf of ["", "}", "]", "]}"]) {
            try { const j = JSON.parse(t + suf); if (ok(j)) { bestObj = j; bestLen = t.length; return true; } } catch {}
          }
          return false;
        };
        const dfs = (acc, depth) => {
          const hit = check(acc);
          if (hit && !exhaustive) return true;
          if (depth <= 0) return false;
          for (const f of pool) {
            if (used.has(f)) continue;
            used.add(f);
            if (dfs(acc + f, depth - 1)) { used.delete(f); return true; }
            used.delete(f);
          }
          return false;
        };
        dfs(start, maxDepth);
        if (bestObj) set(bestObj);
        return bestObj !== null;
      };
      if ((!coords || !period) && ufrags.some((x) => /start|slider|amplitude|frequency|pos_s|phase/i.test(x))) {
        const starts = ufrags.filter((x) => x.startsWith("{") && x.length <= 60 && allowed.test(x));
        const cont = ufrags.filter((x) => !x.startsWith("{") && x.length >= 10 && x.length <= 80 && allowed.test(x) && (/["':,}]/.test(x) || /^[0-9.+\-eE]+$/.test(x)));
        if (starts.length && cont.length) {
          if (!coords) for (const st of starts) if (join(st, cont, 7, isCoords, (j) => { coords = j; })) break;
          if (!period) for (const st of starts) if (join(st, cont, 7, isPeriod, (j) => { period = j; })) break;
        }
      }
      if (!points && ufrags.some((x) => x.includes('"x"') || x.includes('"y"'))) {
        const pstarts = ufrags.filter((x) => x.startsWith("[") && x.length <= 80 && allowed.test(x));
        const pcont = ufrags.filter((x) => !x.startsWith("[") && x.length >= 10 && x.length <= 80 && allowed.test(x) && (/["{}:,]/.test(x) || /^[0-9.+\-eE]+$/.test(x)));
        if (pstarts.length && pcont.length) for (const st of pstarts) if (join(st, pcont, 14, isPoints, (j) => { points = j; }, false)) break;
      }
      if (coords && points && period) break;
    }
    return { coords, points, period };
  }

  class Bez {
    constructor(pts) { this.xs = pts.map((p) => p.x); this.ys = pts.map((p) => p.y); this.minX = Math.min(...this.xs); this.maxX = Math.max(...this.xs); }
    getYFromX(x, eps = 0.01) {
      if (x < this.minX || x > this.maxX) return 0;
      const n = this.xs.length, buf = new Float64Array(n);
      let lo = 0, hi = 1, t = Math.max(0, Math.min(1, (x - this.minX) / ((this.maxX - this.minX) || 1)));
      for (let it = 0; it < 25; it++) {
        const u = 1 - t;
        for (let i = 0; i < n; i++) buf[i] = this.xs[i];
        for (let l = 1; l < n; l++) for (let i = 0; i < n - l; i++) buf[i] = u * buf[i] + t * buf[i + 1];
        const bx = buf[0];
        if (Math.abs(bx - x) <= eps) break;
        if (bx < x) lo = t; else hi = t;
        if (hi - lo < 1e-7) break;
        t = (lo + hi) / 2;
      }
      const u = 1 - t;
      for (let i = 0; i < n; i++) buf[i] = this.ys[i];
      for (let l = 1; l < n; l++) for (let i = 0; i < n - l; i++) buf[i] = u * buf[i] + t * buf[i + 1];
      return buf[0];
    }
    at(x) { return this.getYFromX(x); }
  }
  function saw(u, amp, freq, phase) {
    let v = (u + phase / (2 * Math.PI)) * freq; v -= Math.floor(v);
    return amp * (2 * v - 1) * (0.9 + 0.1 * Math.sin(v * Math.PI));
  }
  function applyPeriodic(pts, amp, freq, phase) {
    const n = pts.length; if (n < 2) return pts;
    const xs = pts.map((p) => p.x), ys = pts.map((p) => p.y);
    const cum = new Float64Array(n); let total = 0;
    for (let i = 1; i < n; i++) { total += Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]); cum[i] = total; }
    const minY = Math.min(...ys), maxY = Math.max(...ys), rng = maxY - minY;
    const q = rng < 1 ? 3.5 : rng < 30 ? 3 : rng > 200 ? 0.8 : rng > 100 ? 1.2 : 2.5;
    const amp2 = amp * q, inv = total > 0 ? 1 / total : 0;
    const D = new Float64Array(n), S = new Float64Array(n);
    for (let i = 1; i < n - 1; i++) D[i] = saw(cum[i] * inv, amp2, freq, phase);
    for (let i = 1; i < n - 1; i++) S[i] = 0.25 * D[i - 1] + 0.5 * D[i] + 0.25 * D[i + 1];
    for (let i = 1; i < n - 1; i++) {
      const dx = xs[i + 1] - xs[i - 1], dy = ys[i + 1] - ys[i - 1], L = Math.hypot(dx, dy);
      let nx = 0, ny = 0;
      if (L > 0) { nx = -dy / L; ny = dx / L; }
      else { const a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1), ex = xs[b] - xs[a], ey = ys[b] - ys[a], EL = Math.hypot(ex, ey); if (EL > 0) { nx = -ey / EL; ny = ex / EL; } }
      const s = S[i];
      if ((nx * s > 0 && xs[i] <= xs[i - 1]) || (nx * s < 0 && xs[i] >= xs[i + 1])) nx = 0;
      xs[i] += nx * s; ys[i] += ny * s;
    }
    for (let i = 1; i < n; i++) if (xs[i] < xs[i - 1]) xs[i] = xs[i - 1] + 0.01;
    const C0 = -0.77, w = 0.35, g = 1 - w;
    for (let pass = 0; pass < 2; pass++) for (let i = 2; i < n - 1; i++) {
      const dx1 = xs[i - 1] - xs[i - 2], dy1 = ys[i - 1] - ys[i - 2];
      const dx2 = xs[i] - xs[i - 1], dy2 = ys[i] - ys[i - 1];
      const dx3 = xs[i + 1] - xs[i], dy3 = ys[i + 1] - ys[i];
      const l1 = Math.hypot(dx1, dy1), l2 = Math.hypot(dx2, dy2), l3 = Math.hypot(dx3, dy3);
      const c1 = l1 > 0 && l2 > 0 ? (dx1 * dx2 + dy1 * dy2) / (l1 * l2) : 1;
      const c2 = l2 > 0 && l3 > 0 ? (dx2 * dx3 + dy2 * dy3) / (l2 * l3) : 1;
      if (c1 < C0 || c2 < C0) {
        const mx = (xs[i - 1] + xs[i + 1]) * 0.5, my = (ys[i - 1] + ys[i + 1]) * 0.5;
        xs[i] = xs[i] * g + mx * w; ys[i] = ys[i] * g + my * w;
      }
    }
    return xs.map((x, i) => ({ x, y: ys[i] }));
  }
  function makeSpline(cfg) {
    const base = new Bez(cfg.points);
    const x0 = cfg.points[0].x, xN = cfg.points[cfg.points.length - 1].x, step = (xN - x0) / 99;
    const sampled = Array.from({ length: 100 }, (_, i) => { const x = x0 + i * step; return { x, y: base.at(x) }; });
    const mod = applyPeriodic(sampled, cfg.period.amplitude, cfg.period.frequency, cfg.period.phase);
    const sp = new Bez(mod);
    return { yAt: (x) => sp.at(x) };
  }

  const TRACE_X = [161.5, 166.5, 171.5, 176.5, 181.5, 186.5, 191.5, 196.5, 187.5, 179.5, 170.5, 161.5, 153.5, 144.5, 135.5, 127.5, 118.5, 110.5, 101.5, 93.5, 92.5, 91.5, 91.5];
  const TRACE_DT = [51, 38, 22, 150, 39, 40, 50, 204, 36, 19, 150, 11, 29, 149, 31, 40, 170, 21, 29, 170, 31, 30];
  const START_X = 156.5;
  function makeTimeline(sliderPx) {
    const scale = (sliderPx - START_X) / (91.5 - START_X);
    const xs = TRACE_X.map((x) => +(sliderPx + (x - 91.5) * scale).toFixed(1));
    if (xs[xs.length - 1] !== +sliderPx.toFixed(1)) xs[xs.length - 1] = +sliderPx.toFixed(1);
    const t0 = Date.now() - 3200;
    const relPre = 1400, relDown = 1460;
    let rel = 1540;
    const moves = xs.map((x, i) => { if (i > 0) rel += TRACE_DT[i - 1] ?? 40; return { x, rel }; });
    const relUp = rel + 55;
    return { t0, relPre, relDown, relUp, xs, moves };
  }
  class ByteWriter {
    constructor() { this.a = []; }
    uv(n) { n = Math.floor(n); if (!Number.isFinite(n) || n < 0) n = 0; while (n > 127) { this.a.push((n % 128) | 128); n = Math.floor(n / 128); } this.a.push(n); }
    sv(n) { n = Math.round(n); this.uv(n >= 0 ? n * 2 : -n * 2 - 1); }
    b() { return new Uint8Array(this.a); }
  }
  function encodeEvents(batch) {
    const w = new ByteWriter();
    w.uv(2); w.uv(batch.Seq);
    w.sv(batch.Timeline.StartTs); w.sv(batch.Timeline.FinishTs);
    if (!batch.Slider) w.uv(1);
    else {
      w.uv(0); w.uv(batch.Slider.SliderScale); w.uv(batch.Slider.Moves.length);
      for (const m of batch.Slider.Moves) { w.sv(m.X); w.sv(m.Ts); }
    }
    w.uv(batch.Pointer.length);
    for (const p of batch.Pointer) {
      w.sv(p.X); w.sv(p.Y); w.sv(p.Ts);
      w.uv(p.T); w.uv(p.P); w.uv(p.C); w.uv(p.E); w.uv(p.W); w.uv(p.H);
    }
    w.uv(batch.Mouse.length);
    for (const m of batch.Mouse) { w.sv(m.X); w.sv(m.Y); w.sv(m.Ts); }
    w.uv(batch.Touch ? batch.Touch.length : 0);
    if (!batch.Clicker) w.uv(1);
    else {
      w.uv(0); w.uv(batch.Clicker.AllClicks.length);
      for (const c of batch.Clicker.AllClicks) { w.sv(c.X); w.sv(c.Y); w.sv(c.Ts); w.uv(c.Action); }
    }
    w.uv(batch.UI.length);
    for (const u of batch.UI) { w.uv(u.Type); w.sv(u.Ts); }
    return w.b();
  }
  function eventsBatchFromTimeline(tl, finishTs) {
    const sliderMoves = []; let last = null;
    for (const m of tl.moves) {
      const X = Math.round(m.x);
      if (X === last) continue;
      last = X; sliderMoves.push({ X, Ts: m.rel });
    }
    const mouse = [
      { X: Math.round(START_X), Y: 284, Ts: tl.relPre },
      ...tl.moves.map((m) => ({ X: Math.round(m.x), Y: 284, Ts: m.rel })),
    ];
    const pointer = [
      { X: Math.round(START_X), Y: 284, Ts: tl.relPre, T: 116, P: 0, C: 1, E: 0, W: 1, H: 1 },
      { X: Math.round(START_X), Y: 284, Ts: tl.relDown, T: 116, P: 128, C: 0, E: 1, W: 1, H: 1 },
      ...tl.moves.map((m) => ({ X: Math.round(m.x), Y: 284, Ts: m.rel, T: 116, P: 128, C: 1, E: 0, W: 1, H: 1 })),
      { X: Math.round(tl.moves[tl.moves.length - 1].x), Y: 284, Ts: tl.relUp, T: 116, P: 0, C: 0, E: 2, W: 1, H: 1 },
    ];
    return {
      Seq: 0,
      Timeline: { StartTs: tl.t0, FinishTs: finishTs },
      Slider: { SliderScale: 315, Moves: sliderMoves },
      Pointer: pointer,
      Mouse: mouse,
      Touch: [],
      Clicker: null,
      UI: [{ Type: 1, Ts: 50 }],
    };
  }

  function b64(u8) { let s = ""; const n = u8.length; for (let i = 0; i < n; i += 0x8000) s += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000)); return btoa(s); }
  function hex(u8) { let s = ""; for (let i = 0; i < u8.length; i++) s += u8[i].toString(16).padStart(2, "0"); return s; }
  async function sha(str) { return new Uint8Array(await crypto.subtle.digest("SHA-256", TE.encode(str))); }
  async function aesGcm(keyBytes, data) {
    const key = await crypto.subtle.importKey("raw", keyBytes, { name: "AES-GCM" }, false, ["encrypt"]);
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv, tagLength: 128 }, key, data));
    const out = new Uint8Array(12 + ct.length);
    out.set(iv); out.set(ct, 12);
    return out;
  }
  async function post(url, headers, body, binary) {
    const h = { accept: "application/json", ...headers };
    if (!binary) h["content-type"] = h["content-type"] || "application/json";
    return rawFetch(url, { method: "POST", headers: h, body, credentials: "include" });
  }

  async function solveAndSend(national, alive) {
    if (!cap.extra) throw new Error("no captcha extra token");
    if (!cap.moduleText || !cap.k2) throw new Error("captcha module missing");
    if (!cap.xhdToken) throw new Error("x-hd token missing");
    const session = cap.session || sessionStorage.getItem("x-hunt-captcha-session") || "";
    if (!session) throw new Error("captcha session missing");
    const fp = JSON.parse(localStorage.getItem("fp_d") || "{}");
    const xhd = fp.token || "";
    if (!xhd) throw new Error("page fingerprint missing");
    if (!alive()) throw new Error("stopped");

    const art = fieldArt(moduleBody(cap.moduleText));
    if (!art) throw new Error("field art not found");
    const { ring } = await findRing(art);
    if (!ring || ring.score < 600) throw new Error("ring not found");
    if (!alive()) throw new Error("stopped");
    say("Solving captcha.");
    const cc = challengeConfig(cap.moduleText);
    if (!(cc.coords && cc.points && cc.period)) throw new Error("challenge config missing");
    const sp = makeSpline(cc);
    const sliderPx = cc.coords.slider_pos + (ring.x - cc.coords.start_pos.x) / cc.coords.start_pos_s;
    const ballX = cc.coords.start_pos.x + cc.coords.start_pos_s * (sliderPx - cc.coords.slider_pos);
    const ballY = sp.yAt(ballX);
    const tl = makeTimeline(sliderPx);
    const point = { x: ballX, y: ballY };
    const point1 = { x: sliderPx, y: Math.abs(sliderPx - cc.coords.slider_pos) };
    const moveData = tl.moves.map((m) => ({ x: m.x, ts: tl.t0 + m.rel }));
    const movements = [{ x: START_X, y: 342, t: 116 }, ...tl.moves.map((m) => ({ x: m.x, y: 342, t: 116 }))];
    const payload = {
      data: {
        point, point1,
        smove: { count: Math.min(10, moveData.length), data: moveData.slice(0, 10) },
        move: { count: moveData.length, data: moveData.slice(-50) },
        movements: { count: movements.length, data: movements.slice(-50) },
        pressures: [0.5],
      },
    };
    const key1 = await sha(art + CLIENT);
    if (!alive()) throw new Error("stopped");
    const sealed = await aesGcm(key1, TE.encode(JSON.stringify(payload)));
    const verifyBody = b64(sealed) + "|" + cap.k2;

    const evBatch = eventsBatchFromTimeline(tl, Math.max(Date.now(), tl.t0 + tl.relUp + 20));
    const pt = encodeEvents(evBatch);
    const innerHex = hex(key1);
    const evKey = await sha(innerHex + cap.k2);
    const evBody = await aesGcm(evKey, pt);
    if (!alive()) throw new Error("stopped");
    try {
      await post("/captcha-api/api/v4/captcha/events", {
        accept: "*/*",
        "content-type": "application/octet-stream",
        "x-hd-client": CLIENT,
        "x-captcha-token": cap.k2,
      }, evBody, true);
    } catch {}

    if (!alive()) throw new Error("stopped");
    const vr = await rawFetch("/captcha-api/api/v4/captcha/verify", {
      method: "POST",
      credentials: "include",
      headers: {
        accept: "application/json",
        "content-type": "application/json",
        "x-hd-client": CLIENT,
        "x-hunt-captcha-session": session,
        "x-captcha-extra-token": cap.extra,
        "x-hd-token": cap.xhdToken,
      },
      body: verifyBody,
    });
    const vt = await vr.text();
    let token = "";
    try { token = JSON.parse(vt).data.verify_token || ""; } catch {}
    if (!token) throw new Error("captcha verify failed: " + vr.status + " " + vt.slice(0, 120));
    if (!alive()) throw new Error("stopped");

    if (typeof cap.captchaSuccess !== "function") throw new Error("captcha bridge missing");
    say("Completing verification.");
    try { cap.captchaSuccess(token); } catch (e) { throw new Error("captcha callback failed: " + String((e && e.message) || e)); }
    const done = await waitFor(() => cap.sms200 || (cap.smsStatus && cap.smsStatus !== 200), 12000, 100);
    if (!alive()) throw new Error("stopped");
    if (!cap.sms200) {
      stopHide();
      const st = cap.smsStatus || 0;
      let msg = "";
      try { const j = JSON.parse(cap.smsText || ""); msg = j?.errors?.[0]?.detail || j?.errors?.[0]?.title || ""; } catch {}
      say("Request failed. HTTP " + st + ". " + (msg || String(cap.smsText || "").slice(0, 80)));
      emit("send_failed", "HTTP " + st + " " + (msg || ""));
      return { status: st, body: cap.smsText || "" };
    }
    stopHide();
    let msg = "";
    try { const j = JSON.parse(cap.smsText || "{}"); msg = j?.data?.attributes?.title || ""; } catch {}
    say((msg || "Verification accepted") + ". Waiting for the SMS code.");
    emit("sms_sent", national);
    return { status: 200, body: cap.smsText };
  }

  function hookHunt() {
    try {
      if (window.huntCaptcha && typeof window.huntCaptcha.mount === "function" && !window.huntCaptcha.__lbHooked) {
        const orig = window.huntCaptcha.mount;
        window.huntCaptcha.mount = function (sel, opts) {
          try { if (opts && typeof opts.onSuccess === "function") cap.captchaSuccess = opts.onSuccess; } catch {}
          return orig.apply(this, arguments);
        };
        window.huntCaptcha.__lbHooked = true;
      }
    } catch {}
  }
  try {
    let hcVal = window.huntCaptcha || null;
    if (hcVal) hookHunt();
    Object.defineProperty(window, "huntCaptcha", {
      configurable: true,
      enumerable: true,
      get() { return hcVal; },
      set(v) {
        hcVal = v;
        try {
          if (v && typeof v.mount === "function" && !v.__lbHooked) {
            const orig = v.mount;
            v.mount = function (sel, opts) {
              try { if (opts && typeof opts.onSuccess === "function") cap.captchaSuccess = opts.onSuccess; } catch {}
              return orig.apply(this, arguments);
            };
            v.__lbHooked = true;
          }
        } catch {}
      }
    });
  } catch {}

  async function pickCountry(full, alive) {
    const codeBox = await waitFor(() => document.querySelector(".ui-field-phone-default-code"), 6000, 150);
    if (!codeBox) throw new Error("country selector not found");
    const caption = () => {
      const el = document.querySelector(".ui-field-phone-default-code__caption");
      return el ? (el.innerText || "").replace(/\s+/g, "") : "";
    };
    const trigger = codeBox.querySelector(".field-base__container") || codeBox;
    trigger.click();
    const opts = await waitFor(() => {
      if (!alive()) return null;
      const list = [...document.querySelectorAll(".ui-select-modal .select-options__option, .ui-select-modal .select-options__item button")].filter((x) => {
        const t = (x.innerText || "").replace(/\s+/g, " ").trim();
        return /^\+\d{1,3}\s*\([^)]+\)$/.test(t) && x.offsetParent !== null;
      });
      return list.length ? list : null;
    }, 4000, 100);
    if (!alive()) throw new Error("stopped");
    if (!opts) {
      const cur = caption().replace(/^\+/, "");
      if (cur && full.startsWith(cur) && full.length > cur.length + 4) {
        return { cc: cur, national: full.slice(cur.length), name: "" };
      }
      throw new Error("country list did not open");
    }
    let best = null;
    for (const el of opts) {
      const m = (el.innerText || "").replace(/\s+/g, " ").trim().match(/^\+(\d{1,3})\s*\(([^)]+)\)$/);
      if (!m) continue;
      const code = m[1];
      if (full.startsWith(code) && full.length > code.length + 4) {
        if (!best || code.length > best.code.length) best = { el, code, name: m[2] };
      }
    }
    if (!best) throw new Error("country code not supported");
    best.el.click();
    const ok = await waitFor(() => caption().includes("+" + best.code), 3000, 80);
    if (!alive()) throw new Error("stopped");
    if (!ok) throw new Error("country selection failed");
    return { cc: best.code, national: full.slice(best.code.length), name: best.name };
  }

  async function ensurePhoneTab(alive) {
    const hasPhone = () => document.querySelector('input[type="tel"], .ui-field-phone-default-code, .ui-field-phone-mega');
    if (hasPhone()) return;
    const candidates = [];
    for (const el of document.querySelectorAll('svg[data-ico*="phone" i], [data-ico*="phone" i]')) {
      const c = el.closest("label,button,[role=tab],.ui-tabs-tab,.ui-tabs__tab,li");
      if (c && c.offsetParent !== null) candidates.push(c);
    }
    const re = /^(by phone|by mobile|phone|par t[ée]l[ée]phone|по телефону|телефон|फ़ोन|फोन|telefonla|per telefon|por tel[ée]fono|telefon ile)$/i;
    for (const el of document.querySelectorAll("label,button,[role=tab],.ui-tabs-tab,.ui-tabs__tab,p,span")) {
      const tx = (el.innerText || "").trim();
      if (!tx || tx.length > 40 || !re.test(tx)) continue;
      const c = el.closest("label,button,[role=tab],.ui-tabs-tab,.ui-tabs__tab") || el;
      if (c.offsetParent !== null) candidates.push(c);
    }
    const seen = new Set();
    for (const c of candidates) {
      if (seen.has(c)) continue;
      seen.add(c);
      try { c.click(); } catch {}
      if (await waitFor(hasPhone, 2000, 120)) return;
      if (!alive()) throw new Error("stopped");
    }
    if (await waitFor(hasPhone, 2000, 150)) return;
    throw new Error("phone registration is not available on this site");
  }

  window.__lbSend = async function (rawNumber) {
    const my = ++gen;
    const alive = () => my === gen;
    resetState();
    closeCaptchaModal();
    try { const oldPb = document.getElementById("lbPasteItem"); if (oldPb) oldPb.remove(); } catch {}
    startHide();
    try {
      const rawStr = String(rawNumber || "").trim();
      let full = "", national = "", hasPlus = false;
      if (/^\+\d{8,15}$/.test(rawStr)) { hasPlus = true; full = rawStr.slice(1); }
      else if (/^\d{8,15}$/.test(rawStr)) { full = rawStr; }
      else throw new Error("enter a valid phone number");
      say("Loading registration page.");
      await waitFor(() => document.querySelector('input[type="tel"], .ui-field-phone-default-code, .ui-tabs-tab, .ui-tabs__tab'), 7000, 150);
      await ensurePhoneTab(alive);
      if (!alive()) throw new Error("stopped");
      if (hasPlus) {
        const picked = await pickCountry(full, alive);
        national = picked.national;
      } else {
        const curCC = (document.querySelector(".ui-field-phone-default-code__caption")?.innerText || "").replace(/\D/g, "");
        if (curCC && full.startsWith(curCC) && full.length > curCC.length + 4) national = full.slice(curCC.length);
        else national = full;
        national = national.replace(/^0+/, "");
        if (!/^\d{6,12}$/.test(national)) throw new Error("enter a valid phone number");
        const box = await waitFor(() => document.querySelector(".ui-field-phone-default-code"), 5000, 150);
        if (!box) throw new Error("country selector not found");
      }
      for (let i = 0; i < 30; i++) {
        hookHunt();
        if (window.huntCaptcha && window.huntCaptcha.__lbHooked) break;
        await sleep(100);
      }
      let input = null;
      for (let i = 0; i < 100; i++) {
        if (!alive()) throw new Error("stopped");
        input = document.querySelector('input[type="tel"]');
        if (input) break;
        await sleep(200);
      }
      if (!input) throw new Error("Registration page is not ready");
      say("Opening captcha.");
      const desc = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value");
      input.focus();
      desc.set.call(input, national);
      input.dispatchEvent(new Event("input", { bubbles: true }));
      input.dispatchEvent(new Event("change", { bubbles: true }));
      const btn = await waitFor(() => {
        const b = findSendButton();
        return b && !b.disabled ? b : null;
      }, 6000, 100);
      if (!btn) {
        const any = findSendButton();
        throw new Error(any ? "Send SMS button is disabled" : "Send SMS button not found");
      }
      if (!alive()) throw new Error("stopped");
      btn.click();
      for (let i = 0; i < 300; i++) {
        if (!alive()) throw new Error("stopped");
        if (cap.extra && cap.moduleText && cap.k2 && cap.xhdToken) break;
        await sleep(100);
      }
      if (!(cap.extra && cap.moduleText && cap.k2 && cap.xhdToken)) throw new Error("captcha did not load " + JSON.stringify({ extra: !!cap.extra, session: !!cap.session, module: !!cap.moduleText, k2: !!cap.k2, xhd: !!cap.xhdToken, cb: typeof cap.captchaSuccess }));
      if (!alive()) throw new Error("stopped");
      await solveAndSend(national, alive);
    } catch (e) {
      stopHide();
      const msg = String((e && e.message) || e);
      if (msg !== "stopped") {
        say("Error. " + msg);
        emit("send_failed", msg);
      }
    }
  };

  window.__lbSubmitOtp = async function (otp) {
    const my = gen;
    const alive = () => my === gen;
    const successSeen = () => /[?&]type=success\b/i.test(location.href);
    const pb = document.getElementById("lbPasteBtn");
    const resetPb = () => { if (pb) { pb.dataset.busy = "0"; pb.disabled = false; pb.textContent = "Paste"; } };
    try {
      otp = String(otp || "").replace(/\D/g, "");
      if (otp.length !== 5) throw new Error("OTP must be 5 digits");
      const codeInput = findCodeInput();
      if (!codeInput) throw new Error("confirmation code field not found");
      if (!alive()) throw new Error("stopped");
      say("Entering verification code.");
      const desc = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value");
      codeInput.focus();
      desc.set.call(codeInput, otp);
      codeInput.dispatchEvent(new Event("input", { bubbles: true }));
      codeInput.dispatchEvent(new Event("change", { bubbles: true }));
      if (!alive()) throw new Error("stopped");
      const markDone = () => {
        say("Registration successful.");
        if (pb) { pb.dataset.busy = "1"; pb.disabled = true; pb.textContent = "Done"; }
        emit("registration_success", otp);
      };
      const ready = await waitFor(() => {
        if (successSeen()) return "success";
        const c = findConfirmButton();
        if (c) return { kind: "confirm", el: c };
        const r = findRegisterButton();
        if (r) return { kind: "register", el: r };
        return null;
      }, 10000, 100);
      if (!alive()) throw new Error("stopped");
      if (ready === "success") { markDone(); return; }
      if (!ready) throw new Error("Submit button did not become clickable");
      ready.el.click();
      if (ready.kind === "confirm") {
        say("Confirming verification code.");
        const reg = await waitFor(() => {
          if (successSeen()) return "success";
          const r = findRegisterButton();
          return r || null;
        }, 12000, 100);
        if (!alive()) throw new Error("stopped");
        if (reg === "success") { markDone(); return; }
        if (!reg) throw new Error("Register button did not become clickable");
        reg.click();
      } else {
        say("Submitting registration.");
      }
      say("Waiting for registration to complete.");
      const ok = await waitFor(() => successSeen(), 18000, 200);
      if (!alive()) return;
      if (ok) {
        markDone();
      } else {
        say("Registration was not completed.");
        resetPb();
        emit("otp_failed", "Registration was not completed.");
      }
    } catch (e) {
      const msg = String((e && e.message) || e);
      if (msg === "stopped" || !alive()) return;
      say("Verification failed. " + msg);
      resetPb();
      emit("otp_failed", msg);
    }
  };
})();
