import asyncio
import json
import os
import re
import shutil
import time
import unicodedata
from pathlib import Path

from aiohttp import web
from telethon import TelegramClient
from telethon.tl.functions.messages import GetBotCallbackAnswerRequest

BASE = Path(__file__).resolve().parent
RUNTIME = BASE / "runtime"
RUNTIME.mkdir(exist_ok=True)
SESSION = RUNTIME / "main.session"
SRC_SESSION = Path(r"C:\Studio\Tools\GetCode\Rida\sessions\8801794740153.session")
if not SESSION.exists():
    shutil.copy2(SRC_SESSION, SESSION)
    j = SRC_SESSION.with_name(SRC_SESSION.name + "-journal")
    if j.exists():
        shutil.copy2(j, SESSION.with_name(SESSION.name + "-journal"))

API_ID = 2040
API_HASH = "b18441a1ff607e10a989891a5462e627"
PORT = int(os.environ.get("PORT", "8787"))

state = {
    "running": False,
    "job": None,
    "queue": [],
    "next_job_id": 1,
    "stop": False,
}

nf = lambda s: unicodedata.normalize("NFKC", s)


def log(*a):
    print("[backend " + time.strftime("%H:%M:%S") + "]", *a, flush=True)


def t2s(t):
    if t is None:
        return ""
    if isinstance(t, str):
        return t
    d = t.to_dict() if hasattr(t, "to_dict") else t
    k = d.get("_")
    if k == "TextPlain":
        return d.get("text", "")
    if k == "TextCustomEmoji":
        return d.get("alt") or ""
    if k == "TextConcat":
        return "".join(t2s(x) for x in d.get("texts", []))
    if k and k.startswith("Text"):
        v = d.get("text")
        return t2s(v) if v is not None else ""
    return ""


def parse_rich(m):
    rm = getattr(m, "rich_message", None)
    if not rm:
        return ""
    rows = []
    copy = ""
    for b in rm.blocks or []:
        d = b.to_dict() if hasattr(b, "to_dict") else b
        if d.get("_") == "PageBlockTable":
            for r in d.get("rows", []):
                rows.append(" | ".join(nf(t2s(cell.get("text"))) for cell in r.get("cells", [])))
        elif d.get("_") == "PageBlockButtonRow":
            for bt in d.get("buttons", []):
                typ = bt.get("type", {})
                if typ.get("_") == "InlineButtonTypeCopy":
                    copy = nf(str(typ.get("copy_text", "")))
    return " // ".join(rows), copy


def parse_dm(m):
    text, copy = parse_rich(m)
    mm = re.search(r"(?:\+?213)(\d{9})\b", text.replace(" ", ""))
    if not mm:
        return None
    number = "213" + mm.group(1)
    service = ""
    if "Linebet" in text or "linebet" in text.lower():
        service = "Linebet"
    return {
        "id": m.id,
        "ts": m.date.timestamp() if m.date else time.time(),
        "number": number,
        "national": mm.group(1),
        "service": service,
        "copy": copy.strip(),
        "text": text,
    }


def buttons(m):
    out = []
    rm = getattr(m, "reply_markup", None)
    if not rm:
        return out
    for r in getattr(rm, "rows", []) or []:
        for b in getattr(r, "buttons", []) or []:
            t = getattr(b, "text", "") or ""
            typ = getattr(b, "type", None)
            d = getattr(typ, "data", None) if typ else None
            if isinstance(d, (bytes, bytearray)):
                d = d.decode("utf-8", "replace")
            out.append((t, d))
    return out


class Bot:
    def __init__(self, client):
        self.client = client
        self.ent = None
        self.last_id = 0

    async def init(self):
        self.ent = await self.client.get_entity("@Awsms_bot")
        latest = await self.client.get_messages(self.ent, limit=1)
        if latest:
            self.last_id = latest[0].id
        log("bot ready, last message", self.last_id)

    async def get_numbers(self):
        for attempt in range(4):
            try:
                sent = await self.client.send_message(self.ent, "Get Number")
                mid = None
                end = time.time() + 18
                while time.time() < end:
                    await asyncio.sleep(0.5)
                    for m in await self.client.get_messages(self.ent, limit=6):
                        if m.id >= sent.id and any((d or "") == "srv_Global" for _, d in buttons(m)):
                            mid = m.id
                            break
                    if mid:
                        break
                if not mid:
                    log("get_numbers: no service menu")
                    await asyncio.sleep(1)
                    continue
                try:
                    await self.client(GetBotCallbackAnswerRequest(peer=self.ent, msg_id=mid, data=b"srv_Global"))
                except Exception:
                    pass
                cm = None
                end = time.time() + 12
                while time.time() < end:
                    await asyncio.sleep(0.5)
                    mm = (await self.client.get_messages(self.ent, ids=[mid]))[0]
                    if mm and any((d or "").startswith("cnt_Global_Algeria") for _, d in buttons(mm)):
                        cm = mm
                        break
                if not cm:
                    log("get_numbers: no country menu")
                    continue
                try:
                    await self.client(GetBotCallbackAnswerRequest(peer=self.ent, msg_id=mid, data=b"cnt_Global_Algeria"))
                except Exception:
                    pass
                nm = None
                end = time.time() + 18
                while time.time() < end:
                    await asyncio.sleep(0.5)
                    mm = (await self.client.get_messages(self.ent, ids=[mid]))[0]
                    if mm and any(re.fullmatch(r"213\d{9}", (t or "").strip()) for t, _ in buttons(mm)):
                        nm = mm
                        break
                if not nm:
                    log("get_numbers: no numbers")
                    continue
                nums = []
                for t, _ in buttons(nm):
                    s = (t or "").strip()
                    if re.fullmatch(r"213\d{9}", s):
                        nums.append(s[3:])
                if nums:
                    log("bought numbers", nums)
                    return nums
            except Exception as e:
                log("get_numbers error", str(e)[:160])
                await asyncio.sleep(1.5)
        return []

    async def poll_once(self):
        try:
            msgs = await self.client.get_messages(self.ent, min_id=self.last_id, limit=30)
        except Exception:
            return
        for m in reversed(msgs):
            if m.id > self.last_id:
                self.last_id = m.id
            if getattr(m, "out", False):
                continue
            d = parse_dm(m)
            if not d:
                continue
            job = state.get("job")
            if not job or not state.get("running"):
                continue
            if d["national"] != job["national"]:
                continue
            if d["ts"] < job["created_ts"] - 1:
                continue
            copy = d["copy"]
            is_otp = bool(re.fullmatch(r"\d{5,6}", copy))
            if is_otp:
                if job["status"] in ("number_ready", "waiting_otp") and not job.get("otp"):
                    job["otp"] = copy
                    job["otp_ts"] = d["ts"]
                    job["status"] = "otp_received"
                    log("OTP", job["national"], copy)
            else:
                m_u = re.search(r"username\s*[:：]\s*([^\s]+)", copy, re.I)
                m_p = re.search(r"(?:password|mot de passe)\s*[:：]\s*([^\s]+)", copy, re.I)
                creds = {
                    "raw": copy,
                    "username": m_u.group(1) if m_u else copy,
                    "password": m_p.group(1) if m_p else "",
                }
                if job["status"] in ("waiting_creds", "otp_submitted", "cred_ready") or (job.get("otp") and d["ts"] >= job.get("otp_ts", 0)):
                    if not job.get("creds"):
                        job["creds"] = creds
                        job["creds_ts"] = d["ts"]
                        job["status"] = "creds_received"
                        log("CREDS", job["national"], creds)


async def bot_loop(bot: Bot):
    while True:
        try:
            await bot.poll_once()
            job = state.get("job")
            if state.get("running") and job:
                now = time.time()
                if job["status"] == "waiting_otp" and now - job.get("sent_ts", job["created_ts"]) > 110:
                    job["status"] = "timeout"
                    job["error"] = "no OTP in 110s"
                    log("timeout OTP", job["national"])
                elif job["status"] == "waiting_creds" and now - job.get("otp_submitted_ts", now) > 90:
                    job["status"] = "timeout"
                    job["error"] = "no second SMS in 90s"
                    log("timeout creds", job["national"])
        except Exception as e:
            log("bot_loop err", str(e)[:120])
        await asyncio.sleep(0.8)


bot: Bot = None


async def new_job(bot: Bot):
    if not state["running"]:
        state["job"] = None
        return None
    if not state["queue"]:
        nums = await bot.get_numbers()
        if nums:
            state["queue"].extend(nums)
    if not state["queue"]:
        state["job"] = None
        return None
    national = state["queue"].pop(0)
    jid = state["next_job_id"]
    state["next_job_id"] += 1
    job = {
        "id": jid,
        "national": national,
        "number": "213" + national,
        "country": "DZ",
        "status": "number_ready",
        "otp": "",
        "creds": None,
        "error": "",
        "created_ts": time.time(),
    }
    state["job"] = job
    log("new job", jid, national, "queue left", len(state["queue"]))
    return job


def job_json():
    if not state["running"]:
        return {"running": False, "job": None}
    job = state.get("job")
    if not job:
        return {"running": True, "job": None}
    out = dict(job)
    for k in ("created_ts", "sent_ts", "otp_ts", "otp_submitted_ts", "creds_ts"):
        out.pop(k, None)
    return {"running": True, "job": out}


DASHBOARD = """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>LineBet Server</title>
<style>body{font-family:system-ui,Arial,sans-serif;background:#0f172a;color:#e2e8f0;margin:0;padding:16px}button{font-size:16px;padding:10px 18px;margin-right:8px;border:0;border-radius:8px;cursor:pointer}.start{background:#22c55e;color:#052e16}.stop{background:#ef4444;color:#fff}.card{background:#1e293b;border-radius:12px;padding:14px;margin-top:14px}pre{white-space:pre-wrap;word-break:break-word;font-size:14px;margin:0}h1{font-size:20px;margin:0 0 12px}</style></head><body>
<h1>LineBet Server</h1>
<button class="start" onclick="call('/api/start')">Start</button><button class="stop" onclick="call('/api/stop')">Stop</button>
<div class="card"><div id="status">Loading...</div></div>
<div class="card"><div>Number: <b id="num">-</b></div><div>Status: <b id="st">-</b></div><div>OTP: <b id="otp">-</b></div><div>Credentials: <b id="creds">-</b></div><div id="err" style="color:#fca5a5"></div></div>
<script>
async function call(p){await fetch(p,{method:'POST',headers:{'content-type':'application/json'},body:'{}'});poll();}
async function poll(){try{const r=await fetch('/api/job');const j=await r.json();document.getElementById('status').textContent=j.running?'RUNNING':'STOPPED';const job=j.job;if(!job){document.getElementById('num').textContent='-';document.getElementById('st').textContent='waiting for start';document.getElementById('otp').textContent='-';document.getElementById('creds').textContent='-';document.getElementById('err').textContent='';return;}document.getElementById('num').textContent=job.number||job.national;document.getElementById('st').textContent=job.status;document.getElementById('otp').textContent=job.otp||'-';const c=job.creds;document.getElementById('creds').textContent=c?(c.password?c.username+' / '+c.password:c.raw||c.username):'-';document.getElementById('err').textContent=job.error||'';}catch(e){document.getElementById('status').textContent='server offline';}}setInterval(poll,1000);poll();
</script></body></html>"""


async def handle_index(request):
    return web.Response(text=DASHBOARD, content_type="text/html")


async def handle_health(request):
    return web.json_response({"ok": True, "running": state["running"], "bot_ready": bot is not None})


async def handle_start(request):
    state["running"] = True
    state["stop"] = False
    if not state.get("job"):
        await new_job(bot)
    log("START")
    return web.json_response(job_json())


async def handle_stop(request):
    state["running"] = False
    state["queue"] = []
    state["job"] = None
    log("STOP")
    return web.json_response({"ok": True, "running": False})


async def handle_job(request):
    if state["running"] and state.get("job") is None:
        await new_job(bot)
    return web.json_response(job_json())


async def handle_status(request):
    try:
        data = await request.json()
    except Exception:
        return web.json_response({"error": "bad json"}, status=400)
    job = state.get("job")
    if not job or int(data.get("id", -1)) != job["id"]:
        return web.json_response({"ok": False, "error": "stale job"})
    stage = data.get("stage", "")
    if stage == "sms_sent":
        job["status"] = "waiting_otp"
        job["sent_ts"] = time.time()
        log("sms_sent", job["national"])
    elif stage == "send_failed":
        job["status"] = "failed"
        job["error"] = str(data.get("error", "send failed"))[:200]
        log("send_failed", job["national"], job["error"])
    elif stage == "otp_submitted":
        job["status"] = "waiting_creds"
        job["otp_submitted_ts"] = time.time()
        log("otp_submitted", job["national"])
    elif stage in ("done", "failed", "timeout_done"):
        log("job finished", job["id"], job["national"], stage, "creds", bool(job.get("creds")))
        await new_job(bot)
    return web.json_response(job_json())


async def on_startup(app):
    global bot
    client = TelegramClient(str(SESSION), API_ID, API_HASH)
    await client.connect()
    bot = Bot(client)
    await bot.init()
    asyncio.create_task(bot_loop(bot))
    app["client"] = client


async def on_cleanup(app):
    try:
        await app["client"].disconnect()
    except Exception:
        pass


def main():
    app = web.Application()
    app.router.add_get("/", handle_index)
    app.router.add_get("/health", handle_health)
    app.router.add_get("/api/health", handle_health)
    app.router.add_post("/api/start", handle_start)
    app.router.add_post("/api/stop", handle_stop)
    app.router.add_get("/api/job", handle_job)
    app.router.add_post("/api/status", handle_status)
    app.on_startup.append(on_startup)
    app.on_cleanup.append(on_cleanup)
    log("listening on 0.0.0.0:" + str(PORT))
    web.run_app(app, host="0.0.0.0", port=PORT)


if __name__ == "__main__":
    main()
