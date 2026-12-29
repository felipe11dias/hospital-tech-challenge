"""Gera um print (PNG) por requisição a partir do relatório do Newman.

Cada print mostra o que de fato aconteceu na execução da collection: a requisição enviada, a
resposta recebida (status, cabeçalhos relevantes e corpo) e o resultado de cada verificação
automática. Os segredos aparecem mascarados: a senha do HTTP Basic e o meio dos tokens.

Uso (depois de postman/tools/run.sh):
    python postman/tools/generate-prints.py
Saída: postman/prints/<número>-<nome>.png e postman/prints/index.md.
Exige o Microsoft Edge ou o Google Chrome instalados (modo headless).
"""
import base64
import html
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import unicodedata
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REPORT = ROOT / "postman" / "results" / "newman.json"
PRINTS = ROOT / "postman" / "prints"
WIDTH = 1180
MAX_BODY_LINES = 64
RESPONSE_HEADERS = ("content-type", "www-authenticate", "allow", "cache-control", "location", "etag")
BROWSERS = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/microsoft-edge",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
]


def find_browser() -> str:
    for path in BROWSERS:
        if os.path.exists(path):
            return path
    for name in ("msedge", "chrome", "google-chrome", "chromium"):
        if shutil.which(name):
            return shutil.which(name)
    sys.exit("Nenhum Edge ou Chrome encontrado para gerar os prints.")


def slug(text: str) -> str:
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def mask_token(token: str) -> str:
    return token if len(token) <= 40 else f"{token[:24]}…{token[-10:]}"


def mask_authorization(value: str) -> str:
    if value.startswith("Basic "):
        try:
            user = base64.b64decode(value[6:]).decode().split(":", 1)[0]
        except ValueError:
            user = "?"
        return f"Basic {user}:••••••"
    if value.startswith("Bearer "):
        return "Bearer " + mask_token(value[7:])
    return value


def response_body(response: dict) -> tuple[str, bool]:
    raw = bytes(response.get("stream", {}).get("data", []))
    text = raw.decode("utf-8", errors="replace")
    content_type = next((h["value"] for h in response.get("header", []) if h["key"].lower() == "content-type"), "")
    if "json" in content_type and text:
        try:
            parsed = json.loads(text)
            if isinstance(parsed, dict) and isinstance(parsed.get("token"), str):
                parsed["token"] = mask_token(parsed["token"])
            text = json.dumps(parsed, ensure_ascii=False, indent=2)
        except json.JSONDecodeError:
            pass
    lines = text.splitlines()
    if len(lines) > MAX_BODY_LINES:
        return "\n".join(lines[:MAX_BODY_LINES]) + f"\n… ({len(lines) - MAX_BODY_LINES} linhas omitidas no print)", True
    if len(text) > 4000:
        return text[:4000] + "\n… (corpo cortado no print)", True
    return text, False


def address(request: dict) -> str:
    url = request["url"]
    path = "/".join(url.get("path", []))
    port = f":{url['port']}" if url.get("port") else ""
    return f"{url.get('protocol', 'http')}://{'.'.join(url.get('host', []))}{port}/{path}"


def folders_by_item(collection: dict) -> dict:
    folders = {}
    for folder in collection.get("item", []):
        for item in folder.get("item", []):
            folders[item["id"]] = folder["name"]
    return folders


CSS = """
body{margin:0;background:#eef1f5;font:14px/1.45 'Segoe UI',system-ui,sans-serif;color:#1f2733}
.card{margin:18px;background:#fff;border-radius:10px;box-shadow:0 1px 4px rgba(0,0,0,.12);overflow:hidden}
.top{background:#1f2733;color:#fff;padding:12px 18px}
.top .folder{color:#9fb3c8;font-size:12px;text-transform:uppercase;letter-spacing:.06em}
.top h1{margin:2px 0 0;font-size:18px;font-weight:600}
.section{padding:12px 18px;border-top:1px solid #e3e7ec}
.section h2{margin:0 0 6px;font-size:12px;color:#5b6b7c;text-transform:uppercase;letter-spacing:.06em}
.line{font-family:Consolas,'Cascadia Mono',monospace;font-size:13px}
.method{display:inline-block;min-width:52px;text-align:center;font-weight:700;border-radius:4px;padding:1px 6px;margin-right:8px;color:#fff}
.GET{background:#2f9e44}.POST{background:#e8890c}.PATCH{background:#12659b}
.status{display:inline-block;font-weight:700;border-radius:4px;padding:1px 8px;color:#fff;margin-right:10px}
.s2{background:#2f9e44}.s4{background:#d9480f}.s5{background:#c92a2a}.s3{background:#1971c2}
pre{margin:0;background:#f6f8fa;border:1px solid #e3e7ec;border-radius:6px;padding:10px;font:12.5px/1.4 Consolas,'Cascadia Mono',monospace;white-space:pre-wrap;word-break:break-all}
table{border-collapse:collapse;font:12.5px Consolas,monospace}td{padding:1px 12px 1px 0;vertical-align:top}td:first-child{color:#5b6b7c}
.ok{color:#2f9e44}.fail{color:#c92a2a}.footer{color:#8795a1;font-size:11px;padding:6px 18px 10px}
"""


def card(execution: dict, folder: str, started_at: str) -> str:
    request, response = execution["request"], execution.get("response", {})
    method = request["method"]
    request_headers = [(h["key"], mask_authorization(h["value"]) if h["key"].lower() == "authorization" else h["value"])
                       for h in request.get("header", []) if h["key"].lower() in ("authorization", "content-type", "if-match")]
    request_body = request.get("body", {}).get("raw", "") if request.get("body") else ""
    body, _ = response_body(response)
    headers = [(h["key"], h["value"]) for h in response.get("header", []) if h["key"].lower() in RESPONSE_HEADERS]
    code = response.get("code", 0)
    checks = "".join(
        f'<div class="{"fail" if a.get("error") else "ok"}">{"✗" if a.get("error") else "✓"} {html.escape(a["assertion"])}</div>'
        for a in execution.get("assertions", []))
    rows = lambda pairs: "".join(f"<tr><td>{html.escape(k)}</td><td>{html.escape(v)}</td></tr>" for k, v in pairs)
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CSS}</style></head><body><div class="card">
<div class="top"><div class="folder">{html.escape(folder)}</div><h1>{html.escape(execution['item']['name'])}</h1></div>
<div class="section"><h2>Requisição</h2><div class="line"><span class="method {method}">{method}</span>{html.escape(address(request))}</div>
{f'<table style="margin-top:6px">{rows(request_headers)}</table>' if request_headers else ''}
{f'<pre style="margin-top:6px">{html.escape(request_body)}</pre>' if request_body else ''}</div>
<div class="section"><h2>Resposta</h2><div class="line"><span class="status s{str(code)[0]}">{code} {html.escape(response.get('status', ''))}</span>{response.get('responseTime', '?')} ms</div>
{f'<table style="margin:6px 0">{rows(headers)}</table>' if headers else ''}
{f'<pre>{html.escape(body)}</pre>' if body else '<pre>(sem corpo)</pre>'}</div>
<div class="section"><h2>Verificações automáticas</h2>{checks or '—'}</div>
<div class="footer">Execução real da collection pelo Newman em {html.escape(started_at)} · segredos mascarados no print</div>
</div></body></html>"""


def height(card_html: str) -> int:
    text = re.sub(r"<style>.*?</style>", "", card_html, flags=re.S)
    lines = text.count("\n") + text.count("<div class=\"ok\">") + text.count("<tr>")
    return 260 + lines * 19


def main() -> None:
    report = json.loads(REPORT.read_text(encoding="utf-8"))
    executions = report["run"]["executions"]
    folders = folders_by_item(report["collection"])
    started = report["run"]["timings"].get("started")
    started_at = datetime.fromtimestamp(started / 1000, tz=timezone.utc).strftime("%Y-%m-%d %H:%M UTC") if started else "?"
    browser = find_browser()
    PRINTS.mkdir(parents=True, exist_ok=True)
    for old in PRINTS.glob("*.png"):
        old.unlink()
    index = ["| Print | Pasta | Cenário | Status | Verificações |", "| --- | --- | --- | --- | --- |"]
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        for execution in executions:
            name = execution["item"]["name"]
            folder = folders.get(execution["item"]["id"], "")
            file_name = f"{slug(name.split(' — ')[0])}.png"
            page = Path(temp) / "card.html"
            content = card(execution, folder, started_at)
            page.write_text(content, encoding="utf-8")
            subprocess.run([browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                            f"--user-data-dir={Path(temp) / file_name.removesuffix('.png')}", f"--window-size={WIDTH},{height(content)}",
                            f"--screenshot={PRINTS / file_name}", page.as_uri()],
                           check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60)
            # No Windows o processo inicial pode sair antes de o navegador terminar o PNG.
            for _ in range(150):
                if (PRINTS / file_name).is_file() and (PRINTS / file_name).read_bytes().endswith(b"IEND\xaeB`\x82"):
                    break
                time.sleep(0.1)
            else:
                raise RuntimeError(f"Print ausente: {file_name}")
            failures = sum(1 for a in execution.get("assertions", []) if a.get("error"))
            total = len(execution.get("assertions", []))
            code = execution.get("response", {}).get("code", "?")
            index.append(f"| [{file_name}]({file_name}) | {folder} | {name} | {code} | {total - failures}/{total} |")
            print(f"{file_name}: {code}, {total - failures}/{total} verificações")
    (PRINTS / "index.md").write_text(
        "# Prints da collection\n\nGerados por `postman/tools/generate-prints.py` a partir da execução real da "
        f"collection em {started_at}. Um print por requisição, com o resultado das verificações automáticas.\n\n"
        + "\n".join(index) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
