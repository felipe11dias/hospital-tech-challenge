#!/usr/bin/env python3
"""Gera as imagens (SVG) do modelo de dados a partir dos arquivos .dbml.

Por que um gerador e não um desenho feito à mão: o arquivo .dbml é a fonte
única do modelo. Se a imagem fosse desenhada à parte, as duas versões
divergiriam na primeira coluna renomeada. Aqui a imagem é derivada.

Uso (na raiz do repositório):

    python docs/db/tools/dbml_para_svg.py

Entra: docs/db/v*.dbml   ·   Sai: docs/db/images/v*.svg

Dependências: nenhuma além da biblioteca padrão do Python 3.
O layout (posição de cada tabela) está em LAYOUTS, no fim do arquivo: o
parser extrai o conteúdo, o layout decide onde cada caixa fica.
"""

from __future__ import annotations

import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

# ---------------------------------------------------------------------------
# Modelo em memória
# ---------------------------------------------------------------------------


@dataclass
class Coluna:
    nome: str
    tipo: str
    pk: bool = False
    unico: bool = False
    nulo: bool = True
    indexada: bool = False
    fk: bool = False


@dataclass
class Tabela:
    nome: str
    colunas: list[Coluna] = field(default_factory=list)

    def coluna(self, nome: str) -> Coluna | None:
        return next((c for c in self.colunas if c.nome == nome), None)


@dataclass
class Ref:
    nome: str
    origem: str
    origem_col: str
    destino: str
    destino_col: str
    um_para_um: bool


@dataclass
class Enumeracao:
    nome: str
    valores: list[str] = field(default_factory=list)


@dataclass
class Modelo:
    tabelas: dict[str, Tabela] = field(default_factory=dict)
    refs: list[Ref] = field(default_factory=list)
    enums: dict[str, Enumeracao] = field(default_factory=dict)
    grupos: dict[str, list[str]] = field(default_factory=dict)


# ---------------------------------------------------------------------------
# Parser do subconjunto de DBML usado neste projeto
# ---------------------------------------------------------------------------

RE_TABELA = re.compile(r"^Table\s+(\w+)\s*\{")
RE_ENUM = re.compile(r"^Enum\s+(\w+)\s*\{")
RE_GRUPO = re.compile(r"^TableGroup\s+(\w+)\s*\{")
RE_COLUNA = re.compile(r"^(\w+)\s+(\w+(?:\([\d,\s]+\))?)\s*(\[.*\])?\s*$")
RE_INDICE = re.compile(r"^\(([^)]*)\)\s*(\[.*\])?\s*$")
RE_REF = re.compile(
    r"^Ref\s+(\w+)?\s*:\s*(\w+)\.(\w+)\s*([<>-])\s*(\w+)\.(\w+)"
)
RE_VALOR_ENUM = re.compile(r"^(\w+)\s*(\[.*\])?\s*$")


def ler_dbml(caminho: Path) -> Modelo:
    modelo = Modelo()
    linhas = caminho.read_text(encoding="utf-8").splitlines()

    bloco = None          # 'tabela' | 'enum' | 'grupo' | None
    alvo = None
    em_indices = False
    em_nota_longa = False
    i = 0

    while i < len(linhas):
        bruta = linhas[i]
        i += 1
        linha = bruta.strip()

        # Nota multilinha: tudo entre ''' e ''' é documentação, não estrutura.
        if em_nota_longa:
            if linha.endswith("'''"):
                em_nota_longa = False
            continue
        if "'''" in linha:
            if linha.count("'''") == 1:
                em_nota_longa = True
            continue

        if not linha or linha.startswith("//"):
            continue
        if re.match(r"^(Project|note:|Note:|database_type:)", linha):
            continue

        if bloco is None:
            if m := RE_TABELA.match(linha):
                alvo = Tabela(m.group(1))
                modelo.tabelas[alvo.nome] = alvo
                bloco = "tabela"
            elif m := RE_ENUM.match(linha):
                alvo = Enumeracao(m.group(1))
                modelo.enums[alvo.nome] = alvo
                bloco = "enum"
            elif m := RE_GRUPO.match(linha):
                alvo = m.group(1)
                modelo.grupos[alvo] = []
                bloco = "grupo"
            elif m := RE_REF.match(linha):
                modelo.refs.append(
                    Ref(
                        nome=m.group(1) or "",
                        origem=m.group(2),
                        origem_col=m.group(3),
                        destino=m.group(5),
                        destino_col=m.group(6),
                        um_para_um=m.group(4) == "-",
                    )
                )
            continue

        # Dentro de um bloco.
        if linha == "}":
            if em_indices:
                em_indices = False
            else:
                bloco, alvo = None, None
            continue

        if bloco == "tabela":
            if linha.startswith("indexes"):
                em_indices = True
                continue
            if em_indices:
                if m := RE_INDICE.match(linha):
                    cols = [c.strip() for c in m.group(1).split(",") if c.strip()]
                    opcoes = m.group(2) or ""
                    for nome_col in cols:
                        col = alvo.coluna(nome_col)
                        if col is None:
                            continue
                        if "pk" in opcoes:
                            col.pk, col.nulo = True, False
                        elif "unique" in opcoes:
                            col.unico = True
                        else:
                            col.indexada = True
                continue
            if m := RE_COLUNA.match(linha):
                opcoes = m.group(3) or ""
                alvo.colunas.append(
                    Coluna(
                        nome=m.group(1),
                        tipo=m.group(2),
                        pk="pk" in opcoes,
                        unico="unique" in opcoes,
                        nulo="not null" not in opcoes,
                    )
                )
            continue

        if bloco == "enum":
            if m := RE_VALOR_ENUM.match(linha):
                alvo.valores.append(m.group(1))
            continue

        if bloco == "grupo":
            if re.match(r"^\w+$", linha):
                modelo.grupos[alvo].append(linha)
            continue

    for ref in modelo.refs:
        if (t := modelo.tabelas.get(ref.origem)) and (c := t.coluna(ref.origem_col)):
            c.fk = True
    return modelo


# ---------------------------------------------------------------------------
# Desenho
# ---------------------------------------------------------------------------

ALT_LINHA = 21
ALT_CABECALHO = 30
LARG_CHAR = 7.05
PAD = 14

PALETA = {
    "agendamento": {"forte": "#1e40af", "fraco": "#eff4ff", "borda": "#c7d6f8"},
    "notificacao": {"forte": "#9a3412", "fraco": "#fff6ed", "borda": "#f5d0b0"},
    "historico": {"forte": "#115e59", "fraco": "#effcf9", "borda": "#b4e3da"},
    "enum": {"forte": "#4c1d95", "fraco": "#f7f3ff", "borda": "#d9cdf5"},
}
TINTA = "#0f172a"
TINTA_FRACA = "#5b6577"
PAPEL = "#fbfcfe"
LINHA_REL = "#6b7893"


def esc(texto: str) -> str:
    return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def largura_tabela(tabela: Tabela) -> float:
    maior = max(
        (len(c.nome) + len(c.tipo) + 6 for c in tabela.colunas),
        default=len(tabela.nome) + 6,
    )
    return max(252.0, min(360.0, maior * LARG_CHAR + 2 * PAD))


def altura_tabela(tabela: Tabela) -> float:
    return ALT_CABECALHO + len(tabela.colunas) * ALT_LINHA + 6


def caixa_tabela(tabela: Tabela, x: float, y: float, w: float, cor: dict) -> str:
    h = altura_tabela(tabela)
    p = [
        f'<g><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="9" '
        f'fill="#ffffff" stroke="{cor["borda"]}" stroke-width="1.4"/>',
        f'<path d="M{x} {y + 9}a9 9 0 0 1 9-9h{w - 18}a9 9 0 0 1 9 9'
        f'v{ALT_CABECALHO - 9}H{x}Z" fill="{cor["forte"]}"/>',
        f'<text x="{x + PAD}" y="{y + 20}" font-family="Verdana,DejaVu Sans,sans-serif" '
        f'font-size="13" font-weight="700" fill="#ffffff">{esc(tabela.nome)}</text>',
    ]
    for indice, col in enumerate(tabela.colunas):
        topo = y + ALT_CABECALHO + indice * ALT_LINHA
        base = topo + ALT_LINHA / 2 + 4
        if indice % 2 == 1:
            p.append(
                f'<rect x="{x + 1}" y="{topo}" width="{w - 2}" height="{ALT_LINHA}" '
                f'fill="{cor["fraco"]}"/>'
            )
        marca, cor_marca = "", TINTA_FRACA
        if col.pk:
            marca, cor_marca = "PK", cor["forte"]
        elif col.fk:
            marca, cor_marca = "FK", LINHA_REL
        elif col.unico:
            marca, cor_marca = "U", TINTA_FRACA
        elif col.indexada:
            marca, cor_marca = "ix", TINTA_FRACA
        if marca:
            p.append(
                f'<text x="{x + PAD}" y="{base}" font-family="Verdana,DejaVu Sans,sans-serif" '
                f'font-size="8.5" font-weight="700" fill="{cor_marca}">{marca}</text>'
            )
        peso = "700" if col.pk else "400"
        nome = esc(col.nome) + ("" if col.nulo or col.pk else " *")
        p.append(
            f'<text x="{x + PAD + 24}" y="{base}" font-family="Consolas,DejaVu Sans Mono,monospace" '
            f'font-size="11.5" font-weight="{peso}" fill="{TINTA}">{nome}</text>'
        )
        p.append(
            f'<text x="{x + w - PAD}" y="{base}" text-anchor="end" '
            f'font-family="Consolas,DejaVu Sans Mono,monospace" font-size="10.5" '
            f'fill="{TINTA_FRACA}">{esc(col.tipo)}</text>'
        )
    p.append("</g>")
    return "".join(p)


def caixa_enum(enum: Enumeracao, x: float, y: float, w: float) -> str:
    cor = PALETA["enum"]
    h = ALT_CABECALHO + len(enum.valores) * ALT_LINHA + 6
    p = [
        f'<g><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="9" fill="#ffffff" '
        f'stroke="{cor["borda"]}" stroke-width="1.4" stroke-dasharray="5 3"/>',
        f'<path d="M{x} {y + 9}a9 9 0 0 1 9-9h{w - 18}a9 9 0 0 1 9 9'
        f'v{ALT_CABECALHO - 9}H{x}Z" fill="{cor["forte"]}"/>',
        f'<text x="{x + PAD}" y="{y + 20}" font-family="Verdana,DejaVu Sans,sans-serif" '
        f'font-size="12" font-weight="700" fill="#ffffff">enum {esc(enum.nome)}</text>',
    ]
    for indice, valor in enumerate(enum.valores):
        base = y + ALT_CABECALHO + indice * ALT_LINHA + ALT_LINHA / 2 + 4
        p.append(
            f'<text x="{x + PAD}" y="{base}" font-family="Consolas,DejaVu Sans Mono,monospace" '
            f'font-size="11" fill="{TINTA}">{esc(valor)}</text>'
        )
    p.append("</g>")
    return "".join(p)


def y_da_coluna(tabela: Tabela, pos: tuple[float, float], nome_col: str) -> float:
    indice = next(
        (i for i, c in enumerate(tabela.colunas) if c.nome == nome_col), 0
    )
    return pos[1] + ALT_CABECALHO + indice * ALT_LINHA + ALT_LINHA / 2


def aresta(
    x1: float, y1: float, x2: float, y2: float, meio: float,
    rotulos: tuple[str, str], tracejada: bool, cor: str,
) -> str:
    traco = ' stroke-dasharray="6 4"' if tracejada else ""
    d = f"M{x1} {y1} H{meio} V{y2} H{x2}"
    sinal_1 = -1 if x1 > meio else 1
    sinal_2 = -1 if x2 > meio else 1
    return (
        f'<g><path d="{d}" fill="none" stroke="{cor}" stroke-width="1.5"{traco}/>'
        f'<circle cx="{x1}" cy="{y1}" r="3" fill="{cor}"/>'
        f'<circle cx="{x2}" cy="{y2}" r="3" fill="#ffffff" stroke="{cor}" stroke-width="1.5"/>'
        f'<text x="{x1 + sinal_1 * 11}" y="{y1 - 6}" text-anchor="middle" '
        f'font-family="Verdana,DejaVu Sans,sans-serif" font-size="10" font-weight="700" '
        f'fill="{cor}">{rotulos[0]}</text>'
        f'<text x="{x2 + sinal_2 * 11}" y="{y2 - 6}" text-anchor="middle" '
        f'font-family="Verdana,DejaVu Sans,sans-serif" font-size="10" font-weight="700" '
        f'fill="{cor}">{rotulos[1]}</text></g>'
    )


def gerar_svg(modelo: Modelo, layout: dict) -> str:
    pos = layout["posicoes"]
    larguras = {n: largura_tabela(t) for n, t in modelo.tabelas.items()}
    uniforme = max(larguras.values())
    larguras = {n: uniforme for n in larguras}

    partes: list[str] = []

    # Caixas de grupo (um grupo = um banco), atrás das tabelas.
    if layout.get("desenhar_grupos"):
        for grupo, tabelas in modelo.grupos.items():
            visiveis = [t for t in tabelas if t in pos]
            if not visiveis:
                continue
            chave = grupo.replace("banco_", "")
            cor = PALETA.get(chave, PALETA["agendamento"])
            x0 = min(pos[t][0] for t in visiveis) - 22
            y0 = min(pos[t][1] for t in visiveis) - 44
            x1 = max(pos[t][0] + larguras[t] for t in visiveis) + 22
            y1 = max(pos[t][1] + altura_tabela(modelo.tabelas[t]) for t in visiveis) + 22
            partes.append(
                f'<g><rect x="{x0}" y="{y0}" width="{x1 - x0}" height="{y1 - y0}" rx="14" '
                f'fill="{cor["fraco"]}" fill-opacity="0.75" stroke="{cor["forte"]}" '
                f'stroke-width="1.3" stroke-dasharray="9 5"/>'
                f'<text x="{x0 + 16}" y="{y0 + 26}" font-family="Verdana,DejaVu Sans,sans-serif" '
                f'font-size="12.5" font-weight="700" fill="{cor["forte"]}">'
                f'{esc(layout["rotulo_grupos"].get(grupo, grupo))}</text></g>'
            )

    # Relacionamentos declarados no DBML (chaves estrangeiras reais).
    for indice, ref in enumerate(modelo.refs):
        if ref.origem not in pos or ref.destino not in pos:
            continue
        t_o, t_d = modelo.tabelas[ref.origem], modelo.tabelas[ref.destino]
        p_o, p_d = pos[ref.origem], pos[ref.destino]
        w = uniforme
        y1 = y_da_coluna(t_o, p_o, ref.origem_col)
        y2 = y_da_coluna(t_d, p_d, ref.destino_col)
        rotulos = ("1", "1") if ref.um_para_um else ("N", "1")
        if p_d[0] > p_o[0] + w / 2:                     # destino à direita
            x1, x2 = p_o[0] + w, p_d[0]
            meio = (x1 + x2) / 2
        elif p_d[0] + w / 2 < p_o[0]:                   # destino à esquerda
            x1, x2 = p_o[0], p_d[0] + w
            meio = (x1 + x2) / 2
        else:                                           # mesma coluna: contorna
            x1, x2 = p_o[0], p_d[0]
            meio = min(x1, x2) - 26 - (indice % 3) * 12
        partes.append(aresta(x1, y1, x2, y2, meio, rotulos, False, LINHA_REL))

    # Vínculos lógicos entre bancos: existem no evento, não no schema.
    for logico in layout.get("vinculos_logicos", []):
        o_tab, o_col = logico["de"].split(".")
        d_tab, d_col = logico["para"].split(".")
        if o_tab not in pos or d_tab not in pos:
            continue
        y1 = y_da_coluna(modelo.tabelas[o_tab], pos[o_tab], o_col)
        y2 = y_da_coluna(modelo.tabelas[d_tab], pos[d_tab], d_col)
        partes.append(
            aresta(
                pos[o_tab][0] + uniforme, y1, pos[d_tab][0], y2,
                logico["meio"], ("", ""), True, "#8a93a6",
            )
        )

    # Tabelas.
    for nome, tabela in modelo.tabelas.items():
        if nome not in pos:
            continue
        chave = next(
            (g.replace("banco_", "") for g, ts in modelo.grupos.items() if nome in ts),
            "agendamento",
        )
        partes.append(
            caixa_tabela(
                tabela, pos[nome][0], pos[nome][1], uniforme,
                PALETA.get(chave, PALETA["agendamento"]),
            )
        )

    # Enumerações.
    posicoes_enums = layout.get("posicoes_enums", {})
    if posicoes_enums and layout.get("titulo_enums"):
        x0 = min(p[0] for p in posicoes_enums.values())
        y0 = min(p[1] for p in posicoes_enums.values())
        partes.append(
            f'<text x="{x0}" y="{y0 - 12}" font-family="Verdana,DejaVu Sans,sans-serif" '
            f'font-size="12" font-weight="700" fill="{TINTA_FRACA}">'
            f'{esc(layout["titulo_enums"])}</text>'
        )
    for nome, enum in modelo.enums.items():
        if nome in posicoes_enums:
            x, y = posicoes_enums[nome]
            partes.append(caixa_enum(enum, x, y, uniforme))

    largura = layout["largura"]
    altura = layout["altura"]
    legenda_y = altura - 54

    cabecalho = (
        f'<rect width="{largura}" height="{altura}" fill="{PAPEL}"/>'
        f'<text x="40" y="46" font-family="Verdana,DejaVu Sans,sans-serif" font-size="21" '
        f'font-weight="700" fill="{TINTA}">{esc(layout["titulo"])}</text>'
        f'<text x="40" y="70" font-family="Verdana,DejaVu Sans,sans-serif" font-size="12.5" '
        f'fill="{TINTA_FRACA}">{esc(layout["subtitulo"])}</text>'
    )

    legenda = (
        f'<g font-family="Verdana,DejaVu Sans,sans-serif" font-size="11" fill="{TINTA_FRACA}">'
        f'<text x="40" y="{legenda_y}" font-weight="700" fill="{TINTA}">Legenda</text>'
        f'<text x="40" y="{legenda_y + 18}">'
        f'PK chave primária · FK chave estrangeira · U índice único · ix índice · '
        f'* obrigatório (NOT NULL) · N—1 muitos para um · 1—1 um para um'
        f'</text>'
        f'<text x="40" y="{legenda_y + 34}">{esc(layout["nota_legenda"])}</text></g>'
    )

    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{largura}" height="{altura}" '
        f'viewBox="0 0 {largura} {altura}" role="img" '
        f'aria-label="{esc(layout["titulo"])}">'
        f"<title>{esc(layout['titulo'])}</title>"
        f"{cabecalho}{''.join(partes)}{legenda}</svg>\n"
    )


# ---------------------------------------------------------------------------
# Layouts — posição de cada caixa, por versão do modelo
# ---------------------------------------------------------------------------

LAYOUTS = {
    "v1-identidade-e-cadastros": {
        "titulo": "Hospital — modelo de dados · v1: identidade e cadastros",
        "subtitulo": (
            "F1 (Sprint 1) · banco agendamento · os tres tipos de usuario do enunciado, "
            "cada um com cadastro proprio"
        ),
        "nota_legenda": (
            "Perfil unico por usuario: indice unico uk_usuario_perfil_usuario. "
            "Vinculo unico: CHECK num_nonnulls(paciente_id, medico_id, enfermeiro_id) = 1."
        ),
        "titulo_enums": "Dominio fechado — no PostgreSQL vira VARCHAR + CHECK, nao tipo ENUM nativo",
        "largura": 1280,
        "altura": 970,
        "desenhar_grupos": False,
        "rotulo_grupos": {},
        "posicoes": {
            "perfil": (110, 180),
            "usuario_perfil": (110, 420),
            "usuario": (505, 180),
            "enfermeiro": (505, 480),
            "paciente": (900, 180),
            "medico": (900, 480),
        },
        "posicoes_enums": {"nome_perfil": (110, 760)},
    },
    "v2-agendamento": {
        "titulo": "Hospital — modelo de dados · v2: agendamento de consultas",
        "subtitulo": (
            "v1 + F2 e F3 (Sprint 2) · banco agendamento completo · consulta e o unico "
            "agregado de escrita do sistema"
        ),
        "nota_legenda": (
            "RN2 (medico sem dois horarios iguais): indice unico parcial "
            "uk_consulta_agenda_medico WHERE status <> 'CANCELADA'."
        ),
        "titulo_enums": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "largura": 2100,
        "altura": 1230,
        "desenhar_grupos": False,
        "rotulo_grupos": {},
        "posicoes": {
            "perfil": (110, 180),
            "usuario_perfil": (110, 420),
            "usuario": (505, 180),
            "enfermeiro": (505, 480),
            "paciente": (900, 180),
            "medico": (900, 480),
            "evento_publicado": (1295, 180),
            "evento_entrega": (1295, 450),
            "atendimento": (1295, 720),
            "consulta": (1690, 180),
        },
        "posicoes_enums": {
            "nome_perfil": (110, 1000),
            "status_consulta": (505, 1000),
            "tipo_evento": (900, 1000),
            "status_publicacao": (1295, 1000),
            "canal_publicacao": (1690, 1000),
        },
    },
    "v3-notificacao": {
        "titulo": "Hospital — modelo de dados · v3: notificacao ao paciente",
        "subtitulo": (
            "v2 + F4 (Sprint 3) · PostgreSQL no agendamento, MongoDB na notificacao · "
            "nenhuma FK atravessa a fronteira"
        ),
        "nota_legenda": (
            "Tracejado = vinculo logico que viaja dentro do anuncio, nao chave "
            "estrangeira. O grupo MongoDB mostra colecoes: os tipos sao da notacao do diagrama."
        ),
        "titulo_enums": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "largura": 2500,
        "altura": 1440,
        "desenhar_grupos": True,
        "rotulo_grupos": {
            "banco_agendamento": "banco agendamento · PostgreSQL · dono das escritas",
            "banco_notificacao": "banco notificacao · MongoDB · colecoes, nao tabelas",
        },
        "posicoes": {
            "perfil": (110, 180),
            "usuario_perfil": (110, 420),
            "usuario": (505, 180),
            "enfermeiro": (505, 480),
            "paciente": (900, 180),
            "medico": (900, 480),
            "evento_publicado": (1295, 180),
            "evento_entrega": (1295, 450),
            "atendimento": (1295, 720),
            "consulta": (1690, 180),
            "notificacao": (2085, 180),
            "evento_processado": (2085, 570),
        },
        "posicoes_enums": {
            "nome_perfil": (110, 1040),
            "status_consulta": (505, 1040),
            "tipo_evento": (900, 1040),
            "status_publicacao": (1295, 1040),
            "canal_publicacao": (1690, 1040),
            "tipo_notificacao": (2085, 1040),
            "status_notificacao": (2085, 1180),
        },
        "vinculos_logicos": [
            {"de": "consulta.id", "para": "notificacao.consulta_id", "meio": 2035},
        ],
    },
    "v4-modelo-final": {
        "titulo": "Hospital — modelo de dados · v4: modelo final (os tres bancos)",
        "subtitulo": (
            "v3 + F5 (Sprint 4) · PostgreSQL (agendamento, historico) e MongoDB "
            "(notificacao) · um banco por servico"
        ),
        "nota_legenda": (
            "Tracejado = vinculo logico no anuncio (Kafka ou RabbitMQ); medico.id chega ao historico do mesmo "
            "modo (omitido para nao cruzar linhas). O grupo MongoDB mostra colecoes, nao tabelas."
        ),
        "titulo_enums": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "largura": 2900,
        "altura": 1310,
        "desenhar_grupos": True,
        "rotulo_grupos": {
            "banco_agendamento": "banco agendamento · PostgreSQL · dono das escritas",
            "banco_notificacao": "banco notificacao · MongoDB · colecoes, nao tabelas",
            "banco_historico": "banco historico · PostgreSQL · modelo de leitura",
        },
        "posicoes": {
            "perfil": (110, 180),
            "usuario_perfil": (110, 420),
            "usuario": (505, 180),
            "enfermeiro": (505, 480),
            "paciente": (900, 180),
            "medico": (900, 480),
            "evento_publicado": (1295, 180),
            "evento_entrega": (1295, 450),
            "atendimento": (1295, 720),
            "consulta": (1690, 180),
            "notificacao": (2085, 340),
            "evento_processado": (2085, 730),
            "consulta_historico": (2480, 340),
            "paciente_historico": (2480, 690),
            "medico_historico": (2480, 840),
        },
        "posicoes_enums": {
            "nome_perfil": (110, 1050),
            "status_consulta": (505, 1050),
            "tipo_evento": (900, 1050),
            "status_publicacao": (1295, 1050),
            "canal_publicacao": (1690, 1050),
            "tipo_notificacao": (2085, 1050),
            "status_notificacao": (2480, 1050),
        },
        "vinculos_logicos": [
            {"de": "consulta.id", "para": "consulta_historico.consulta_id", "meio": 2440},
            {"de": "consulta.paciente_id", "para": "paciente_historico.paciente_id", "meio": 2420},
            {"de": "consulta.id", "para": "notificacao.consulta_id", "meio": 2035},
        ],
    },
}

def main() -> int:
    raiz = Path(__file__).resolve().parents[1]
    destino = raiz / "images"
    destino.mkdir(parents=True, exist_ok=True)

    for nome, layout in LAYOUTS.items():
        entrada = raiz / f"{nome}.dbml"
        if not entrada.exists():
            print(f"ERRO: {entrada} não existe", file=sys.stderr)
            return 1
        modelo = ler_dbml(entrada)
        saida = destino / f"{nome}.svg"
        saida.write_text(gerar_svg(modelo, layout), encoding="utf-8")
        faltando = [t for t in modelo.tabelas if t not in layout["posicoes"]]
        aviso = f"  ATENÇÃO: sem posição no layout: {faltando}" if faltando else ""
        print(
            f"{saida.relative_to(raiz.parents[1])}  "
            f"{len(modelo.tabelas)} tabelas, {len(modelo.refs)} relacionamentos, "
            f"{len(modelo.enums)} enums{aviso}"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
