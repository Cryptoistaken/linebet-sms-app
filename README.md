# Kilo — LineBet SMS app

Tiny Android WebView app.

- Enter one or multiple Algeria phone numbers (`668324586 668329771 668335193`).
- Press **Register** → opens `https://linebet.com/en/registration` fresh, fills the number, solves the hunt-captcha via API-only inside the page (visual captcha hidden), and sends the SMS request.
- Up to 3 captcha attempts per number.
- On `Code sent`, an OTP popup asks for the 5-digit code (type or paste). The code is typed into the page, Confirm/Register clicked, and the app waits for `/en/registration?type=success`.
- Multiple numbers: browser data is cleared and the flow repeats for the next number.
- **Clear** stops processing and wipes cookies, storage, cache, history and service workers.
- `solver.js` auto-updates from GitHub raw on every page load.

Design: dark navy Melbet-style UI with yellow `#FFC400` primary buttons, rounded cards and the supplied auto-light SVG as the Kilo launcher icon.

Build: push to `main` → GitHub Actions **Build APK** → download `linebet-sms-debug-apk` artifact.
