"""Gera um print (PNG) por requisição a partir do relatório do Newman.

Cada print mostra o que de fato aconteceu na execução da collection: a requisição enviada, a
resposta recebida (status, cabeçalhos relevantes e corpo) e o resultado de cada verificação
automática. Os segredos aparecem mascarados: a senha do HTTP Basic e o meio dos tokens.

Uso (depois de postman/ferramentas/executar.sh):
    python postman/ferramentas/gerar-prints.py
Saída: postman/prints/<número>-<nome>.png e postman/prints/indice.md.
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
import unicodedata
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
RELATORIO = RAIZ / "postman" / "resultados" / "newman.json"
PRINTS = RAIZ / "postman" / "prints"
LARGURA = 1180
LIMITE_DE_LINHAS = 64
CABECALHOS_DA_RESPOSTA = ("content-type", "www-authenticate", "allow", "cache-control", "location")
NAVEGADORES = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/microsoft-edge",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
]


def navegador() -> str:
    for caminho in NAVEGADORES:
        if os.path.exists(caminho):
            return caminho
    for nome in ("msedge", "chrome", "google-chrome", "chromium"):
        if shutil.which(nome):
            return shutil.which(nome)
    sys.exit("Nenhum Edge ou Chrome encontrado para gerar os prints.")


def slug(texto: str) -> str:
    texto = unicodedata.normalize("NFKD", texto).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", texto.lower()).strip("-")


def mascarar_token(token: str) -> str:
    return token if len(token) <= 40 else f"{token[:24]}…{token[-10:]}"


def mascarar_autorizacao(valor: str) -> str:
    if valor.startswith("Basic "):
        try:
            usuario = base64.b64decode(valor[6:]).decode().split(":", 1)[0]
        except ValueError:
            usuario = "?"
        return f"Basic {usuario}:••••••"
    if valor.startswith("Bearer "):
        return "Bearer " + mascarar_token(valor[7:])
    return valor


def corpo_da_resposta(resposta: dict) -> tuple[str, bool]:
    dados = bytes(resposta.get("stream", {}).get("data", []))
    texto = dados.decode("utf-8", errors="replace")
    tipo = next((h["value"] for h in resposta.get("header", []) if h["key"].lower() == "content-type"), "")
    if "json" in tipo and texto:
        try:
            objeto = json.loads(texto)
            if isinstance(objeto, dict) and isinstance(objeto.get("token"), str):
                objeto["token"] = mascarar_token(objeto["token"])
            texto = json.dumps(objeto, ensure_ascii=False, indent=2)
        except json.JSONDecodeError:
            pass
    linhas = texto.splitlines()
    if len(linhas) > LIMITE_DE_LINHAS:
        return "\n".join(linhas[:LIMITE_DE_LINHAS]) + f"\n… ({len(linhas) - LIMITE_DE_LINHAS} linhas omitidas no print)", True
    if len(texto) > 4000:
        return texto[:4000] + "\n… (corpo cortado no print)", True
    return texto, False


def endereco(requisicao: dict) -> str:
    url = requisicao["url"]
    caminho = "/".join(url.get("path", []))
    porta = f":{url['port']}" if url.get("port") else ""
    return f"{url.get('protocol', 'http')}://{'.'.join(url.get('host', []))}{porta}/{caminho}"


def pastas_por_item(colecao: dict) -> dict:
    mapa = {}
    for pasta in colecao.get("item", []):
        for item in pasta.get("item", []):
            mapa[item["id"]] = pasta["name"]
    return mapa


CSS = """
body{margin:0;background:#eef1f5;font:14px/1.45 'Segoe UI',system-ui,sans-serif;color:#1f2733}
.cartao{margin:18px;background:#fff;border-radius:10px;box-shadow:0 1px 4px rgba(0,0,0,.12);overflow:hidden}
.topo{background:#1f2733;color:#fff;padding:12px 18px}
.topo .pasta{color:#9fb3c8;font-size:12px;text-transform:uppercase;letter-spacing:.06em}
.topo h1{margin:2px 0 0;font-size:18px;font-weight:600}
.secao{padding:12px 18px;border-top:1px solid #e3e7ec}
.secao h2{margin:0 0 6px;font-size:12px;color:#5b6b7c;text-transform:uppercase;letter-spacing:.06em}
.linha{font-family:Consolas,'Cascadia Mono',monospace;font-size:13px}
.metodo{display:inline-block;min-width:52px;text-align:center;font-weight:700;border-radius:4px;padding:1px 6px;margin-right:8px;color:#fff}
.GET{background:#2f9e44}.POST{background:#e8890c}
.status{display:inline-block;font-weight:700;border-radius:4px;padding:1px 8px;color:#fff;margin-right:10px}
.s2{background:#2f9e44}.s4{background:#d9480f}.s5{background:#c92a2a}.s3{background:#1971c2}
pre{margin:0;background:#f6f8fa;border:1px solid #e3e7ec;border-radius:6px;padding:10px;font:12.5px/1.4 Consolas,'Cascadia Mono',monospace;white-space:pre-wrap;word-break:break-all}
table{border-collapse:collapse;font:12.5px Consolas,monospace}td{padding:1px 12px 1px 0;vertical-align:top}td:first-child{color:#5b6b7c}
.ok{color:#2f9e44}.falha{color:#c92a2a}.rodape{color:#8795a1;font-size:11px;padding:6px 18px 10px}
"""


def cartao(execucao: dict, pasta: str, quando: str) -> str:
    requisicao, resposta = execucao["request"], execucao.get("response", {})
    metodo = requisicao["method"]
    cab_req = [(h["key"], mascarar_autorizacao(h["value"]) if h["key"].lower() == "authorization" else h["value"])
               for h in requisicao.get("header", []) if h["key"].lower() in ("authorization", "content-type")]
    corpo_req = requisicao.get("body", {}).get("raw", "") if requisicao.get("body") else ""
    corpo, _ = corpo_da_resposta(resposta)
    cab_resp = [(h["key"], h["value"]) for h in resposta.get("header", []) if h["key"].lower() in CABECALHOS_DA_RESPOSTA]
    codigo = resposta.get("code", 0)
    testes = "".join(
        f'<div class="{"falha" if a.get("error") else "ok"}">{"✗" if a.get("error") else "✓"} {html.escape(a["assertion"])}</div>'
        for a in execucao.get("assertions", []))
    linhas = lambda pares: "".join(f"<tr><td>{html.escape(k)}</td><td>{html.escape(v)}</td></tr>" for k, v in pares)
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CSS}</style></head><body><div class="cartao">
<div class="topo"><div class="pasta">{html.escape(pasta)}</div><h1>{html.escape(execucao['item']['name'])}</h1></div>
<div class="secao"><h2>Requisição</h2><div class="linha"><span class="metodo {metodo}">{metodo}</span>{html.escape(endereco(requisicao))}</div>
{f'<table style="margin-top:6px">{linhas(cab_req)}</table>' if cab_req else ''}
{f'<pre style="margin-top:6px">{html.escape(corpo_req)}</pre>' if corpo_req else ''}</div>
<div class="secao"><h2>Resposta</h2><div class="linha"><span class="status s{str(codigo)[0]}">{codigo} {html.escape(resposta.get('status', ''))}</span>{resposta.get('responseTime', '?')} ms</div>
{f'<table style="margin:6px 0">{linhas(cab_resp)}</table>' if cab_resp else ''}
{f'<pre>{html.escape(corpo)}</pre>' if corpo else '<pre>(sem corpo)</pre>'}</div>
<div class="secao"><h2>Verificações automáticas</h2>{testes or '—'}</div>
<div class="rodape">Execução real da collection pelo Newman em {html.escape(quando)} · segredos mascarados no print</div>
</div></body></html>"""


def altura(html_do_cartao: str) -> int:
    texto = re.sub(r"<style>.*?</style>", "", html_do_cartao, flags=re.S)
    linhas = texto.count("\n") + texto.count("<div class=\"ok\">") + texto.count("<tr>")
    return 260 + linhas * 19


def main() -> None:
    relatorio = json.loads(RELATORIO.read_text(encoding="utf-8"))
    execucoes = relatorio["run"]["executions"]
    pastas = pastas_por_item(relatorio["collection"])
    quando = relatorio["run"]["timings"].get("started")
    from datetime import datetime, timezone
    quando = datetime.fromtimestamp(quando / 1000, tz=timezone.utc).strftime("%Y-%m-%d %H:%M UTC") if quando else "?"
    exe = navegador()
    PRINTS.mkdir(parents=True, exist_ok=True)
    for antigo in PRINTS.glob("*.png"):
        antigo.unlink()
    indice = ["| Print | Pasta | Cenário | Status | Verificações |", "| --- | --- | --- | --- | --- |"]
    with tempfile.TemporaryDirectory() as temporario:
        for execucao in execucoes:
            nome = execucao["item"]["name"]
            pasta = pastas.get(execucao["item"]["id"], "")
            arquivo = f"{slug(nome.split(' — ')[0])}.png"
            pagina = Path(temporario) / "cartao.html"
            conteudo = cartao(execucao, pasta, quando)
            pagina.write_text(conteudo, encoding="utf-8")
            subprocess.run([exe, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                            f"--user-data-dir={Path(temporario) / 'perfil'}", f"--window-size={LARGURA},{altura(conteudo)}",
                            f"--screenshot={PRINTS / arquivo}", pagina.as_uri()],
                           check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60)
            falhas = sum(1 for a in execucao.get("assertions", []) if a.get("error"))
            total = len(execucao.get("assertions", []))
            codigo = execucao.get("response", {}).get("code", "?")
            indice.append(f"| [{arquivo}]({arquivo}) | {pasta} | {nome} | {codigo} | {total - falhas}/{total} |")
            print(f"{arquivo}: {codigo}, {total - falhas}/{total} verificações")
    (PRINTS / "indice.md").write_text(
        "# Prints da collection\n\nGerados por `postman/ferramentas/gerar-prints.py` a partir da execução real da "
        f"collection em {quando}. Um print por requisição, com o resultado das verificações automáticas.\n\n"
        + "\n".join(indice) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
