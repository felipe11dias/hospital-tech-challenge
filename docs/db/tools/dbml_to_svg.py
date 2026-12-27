#!/usr/bin/env python3
"""Gera as imagens (SVG) do modelo de dados a partir dos arquivos .dbml.

Por que um gerador e não um desenho feito à mão: o arquivo .dbml é a fonte
única do modelo. Se a imagem fosse desenhada à parte, as duas versões
divergiriam na primeira coluna renomeada. Aqui a imagem é derivada.

Uso (na raiz do repositório):

    python docs/db/tools/dbml_to_svg.py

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
class Column:
    name: str
    kind: str
    pk: bool = False
    unique: bool = False
    nullable: bool = True
    indexed: bool = False
    fk: bool = False


@dataclass
class Table:
    name: str
    columns: list[Column] = field(default_factory=list)

    def column(self, name: str) -> Column | None:
        return next((c for c in self.columns if c.name == name), None)


@dataclass
class Ref:
    name: str
    origin: str
    origin_col: str
    dest: str
    dest_col: str
    one_to_one: bool


@dataclass
class Enumeration:
    name: str
    value_list: list[str] = field(default_factory=list)


@dataclass
class Model:
    tables: dict[str, Table] = field(default_factory=dict)
    refs: list[Ref] = field(default_factory=list)
    enums: dict[str, Enumeration] = field(default_factory=dict)
    groups: dict[str, list[str]] = field(default_factory=dict)


# ---------------------------------------------------------------------------
# Parser do subconjunto de DBML usado neste projeto
# ---------------------------------------------------------------------------

RE_TABLE = re.compile(r"^Table\s+(\w+)\s*\{")
RE_ENUM = re.compile(r"^Enum\s+(\w+)\s*\{")
RE_GROUP = re.compile(r"^TableGroup\s+(\w+)\s*\{")
RE_COLUMN = re.compile(r"^(\w+)\s+(\w+(?:\([\d,\s]+\))?)\s*(\[.*\])?\s*$")
RE_INDEX = re.compile(r"^\(([^)]*)\)\s*(\[.*\])?\s*$")
RE_REF = re.compile(
    r"^Ref\s+(\w+)?\s*:\s*(\w+)\.(\w+)\s*([<>-])\s*(\w+)\.(\w+)"
)
RE_ENUM_VALUE = re.compile(r"^(\w+)\s*(\[.*\])?\s*$")


def read_dbml(path_data: Path) -> Model:
    model = Model()
    lines = path_data.read_text(encoding="utf-8").splitlines()

    block = None          # 'tabela' | 'enum' | 'grupo' | None
    target = None
    in_indexes = False
    in_long_note = False
    i = 0

    while i < len(lines):
        raw = lines[i]
        i += 1
        line = raw.strip()

        # Nota multilinha: tudo entre ''' e ''' é documentação, não estrutura.
        if in_long_note:
            if line.endswith("'''"):
                in_long_note = False
            continue
        if "'''" in line:
            if line.count("'''") == 1:
                in_long_note = True
            continue

        if not line or line.startswith("//"):
            continue
        if re.match(r"^(Project|note:|Note:|database_type:)", line):
            continue

        if block is None:
            if m := RE_TABLE.match(line):
                target = Table(m.group(1))
                model.tables[target.name] = target
                block = "table"
            elif m := RE_ENUM.match(line):
                target = Enumeration(m.group(1))
                model.enums[target.name] = target
                block = "enum"
            elif m := RE_GROUP.match(line):
                target = m.group(1)
                model.groups[target] = []
                block = "group"
            elif m := RE_REF.match(line):
                model.refs.append(
                    Ref(
                        name=m.group(1) or "",
                        origin=m.group(2),
                        origin_col=m.group(3),
                        dest=m.group(5),
                        dest_col=m.group(6),
                        one_to_one=m.group(4) == "-",
                    )
                )
            continue

        # Dentro de um bloco.
        if line == "}":
            if in_indexes:
                in_indexes = False
            else:
                block, target = None, None
            continue

        if block == "table":
            if line.startswith("indexes"):
                in_indexes = True
                continue
            if in_indexes:
                if m := RE_INDEX.match(line):
                    cols = [c.strip() for c in m.group(1).split(",") if c.strip()]
                    options = m.group(2) or ""
                    for col_name in cols:
                        col = target.column(col_name)
                        if col is None:
                            continue
                        if "pk" in options:
                            col.pk, col.nullable = True, False
                        elif "unique" in options:
                            col.unique = True
                        else:
                            col.indexed = True
                continue
            if m := RE_COLUMN.match(line):
                options = m.group(3) or ""
                target.columns.append(
                    Column(
                        name=m.group(1),
                        kind=m.group(2),
                        pk="pk" in options,
                        unique="unique" in options,
                        nullable="not null" not in options,
                    )
                )
            continue

        if block == "enum":
            if m := RE_ENUM_VALUE.match(line):
                target.value_list.append(m.group(1))
            continue

        if block == "group":
            if re.match(r"^\w+$", line):
                model.groups[target].append(line)
            continue

    for ref in model.refs:
        if (t := model.tables.get(ref.origin)) and (c := t.column(ref.origin_col)):
            c.fk = True
    return model


# ---------------------------------------------------------------------------
# Desenho
# ---------------------------------------------------------------------------

ROW_HEIGHT = 21
HEADER_HEIGHT = 30
CHAR_WIDTH = 7.05
PAD = 14

PALETTE = {
    "scheduling": {"strong": "#1e40af", "light": "#eff4ff", "border": "#c7d6f8"},
    "notification": {"strong": "#9a3412", "light": "#fff6ed", "border": "#f5d0b0"},
    "history": {"strong": "#115e59", "light": "#effcf9", "border": "#b4e3da"},
    "enum": {"strong": "#4c1d95", "light": "#f7f3ff", "border": "#d9cdf5"},
}
INK = "#0f172a"
FAINT_INK = "#5b6577"
PAPER = "#fbfcfe"
REL_LINE = "#6b7893"


def esc(text: str) -> str:
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def table_width(table: Table) -> float:
    longest = max(
        (len(c.name) + len(c.kind) + 6 for c in table.columns),
        default=len(table.name) + 6,
    )
    return max(252.0, min(360.0, longest * CHAR_WIDTH + 2 * PAD))


def table_height(table: Table) -> float:
    return HEADER_HEIGHT + len(table.columns) * ROW_HEIGHT + 6


def table_box(table: Table, x: float, y: float, w: float, color: dict) -> str:
    h = table_height(table)
    p = [
        f'<g><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="9" '
        f'fill="#ffffff" stroke="{color["border"]}" stroke-width="1.4"/>',
        f'<path d="M{x} {y + 9}a9 9 0 0 1 9-9h{w - 18}a9 9 0 0 1 9 9'
        f'v{HEADER_HEIGHT - 9}H{x}Z" fill="{color["strong"]}"/>',
        f'<text x="{x + PAD}" y="{y + 20}" font-family="Verdana,DejaVu Sans,sans-serif" '
        f'font-size="13" font-weight="700" fill="#ffffff">{esc(table.name)}</text>',
    ]
    for idx, col in enumerate(table.columns):
        top = y + HEADER_HEIGHT + idx * ROW_HEIGHT
        base = top + ROW_HEIGHT / 2 + 4
        if idx % 2 == 1:
            p.append(
                f'<rect x="{x + 1}" y="{top}" width="{w - 2}" height="{ROW_HEIGHT}" '
                f'fill="{color["light"]}"/>'
            )
        mark, mark_color = "", FAINT_INK
        if col.pk:
            mark, mark_color = "PK", color["strong"]
        elif col.fk:
            mark, mark_color = "FK", REL_LINE
        elif col.unique:
            mark, mark_color = "U", FAINT_INK
        elif col.indexed:
            mark, mark_color = "ix", FAINT_INK
        if mark:
            p.append(
                f'<text x="{x + PAD}" y="{base}" font-family="Verdana,DejaVu Sans,sans-serif" '
                f'font-size="8.5" font-weight="700" fill="{mark_color}">{mark}</text>'
            )
        weight = "700" if col.pk else "400"
        name = esc(col.name) + ("" if col.nullable or col.pk else " *")
        p.append(
            f'<text x="{x + PAD + 24}" y="{base}" font-family="Consolas,DejaVu Sans Mono,monospace" '
            f'font-size="11.5" font-weight="{weight}" fill="{INK}">{name}</text>'
        )
        p.append(
            f'<text x="{x + w - PAD}" y="{base}" text-anchor="end" '
            f'font-family="Consolas,DejaVu Sans Mono,monospace" font-size="10.5" '
            f'fill="{FAINT_INK}">{esc(col.kind)}</text>'
        )
    p.append("</g>")
    return "".join(p)


def enum_box(enum: Enumeration, x: float, y: float, w: float) -> str:
    color = PALETTE["enum"]
    h = HEADER_HEIGHT + len(enum.value_list) * ROW_HEIGHT + 6
    p = [
        f'<g><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="9" fill="#ffffff" '
        f'stroke="{color["border"]}" stroke-width="1.4" stroke-dasharray="5 3"/>',
        f'<path d="M{x} {y + 9}a9 9 0 0 1 9-9h{w - 18}a9 9 0 0 1 9 9'
        f'v{HEADER_HEIGHT - 9}H{x}Z" fill="{color["strong"]}"/>',
        f'<text x="{x + PAD}" y="{y + 20}" font-family="Verdana,DejaVu Sans,sans-serif" '
        f'font-size="12" font-weight="700" fill="#ffffff">enum {esc(enum.name)}</text>',
    ]
    for idx, value in enumerate(enum.value_list):
        base = y + HEADER_HEIGHT + idx * ROW_HEIGHT + ROW_HEIGHT / 2 + 4
        p.append(
            f'<text x="{x + PAD}" y="{base}" font-family="Consolas,DejaVu Sans Mono,monospace" '
            f'font-size="11" fill="{INK}">{esc(value)}</text>'
        )
    p.append("</g>")
    return "".join(p)


def column_y(table: Table, pos: tuple[float, float], col_name: str) -> float:
    idx = next(
        (i for i, c in enumerate(table.columns) if c.name == col_name), 0
    )
    return pos[1] + HEADER_HEIGHT + idx * ROW_HEIGHT + ROW_HEIGHT / 2


def edge(
    x1: float, y1: float, x2: float, y2: float, mid: float,
    labels: tuple[str, str], dashed: bool, color: str,
) -> str:
    dash = ' stroke-dasharray="6 4"' if dashed else ""
    d = f"M{x1} {y1} H{mid} V{y2} H{x2}"
    sign_1 = -1 if x1 > mid else 1
    sign_2 = -1 if x2 > mid else 1
    return (
        f'<g><path d="{d}" fill="none" stroke="{color}" stroke-width="1.5"{dash}/>'
        f'<circle cx="{x1}" cy="{y1}" r="3" fill="{color}"/>'
        f'<circle cx="{x2}" cy="{y2}" r="3" fill="#ffffff" stroke="{color}" stroke-width="1.5"/>'
        f'<text x="{x1 + sign_1 * 11}" y="{y1 - 6}" text-anchor="middle" '
        f'font-family="Verdana,DejaVu Sans,sans-serif" font-size="10" font-weight="700" '
        f'fill="{color}">{labels[0]}</text>'
        f'<text x="{x2 + sign_2 * 11}" y="{y2 - 6}" text-anchor="middle" '
        f'font-family="Verdana,DejaVu Sans,sans-serif" font-size="10" font-weight="700" '
        f'fill="{color}">{labels[1]}</text></g>'
    )


def render_svg(model: Model, layout: dict) -> str:
    pos = layout["positions"]
    widths = {n: table_width(t) for n, t in model.tables.items()}
    uniform = max(widths.values())
    widths = {n: uniform for n in widths}

    parts: list[str] = []

    # Caixas de grupo (um grupo = um banco), atrás das tabelas.
    if layout.get("draw_groups"):
        for group, tables in model.groups.items():
            visible = [t for t in tables if t in pos]
            if not visible:
                continue
            key = group.removesuffix("_db")
            color = PALETTE.get(key, PALETTE["scheduling"])
            x0 = min(pos[t][0] for t in visible) - 22
            y0 = min(pos[t][1] for t in visible) - 44
            x1 = max(pos[t][0] + widths[t] for t in visible) + 22
            y1 = max(pos[t][1] + table_height(model.tables[t]) for t in visible) + 22
            parts.append(
                f'<g><rect x="{x0}" y="{y0}" width="{x1 - x0}" height="{y1 - y0}" rx="14" '
                f'fill="{color["light"]}" fill-opacity="0.75" stroke="{color["strong"]}" '
                f'stroke-width="1.3" stroke-dasharray="9 5"/>'
                f'<text x="{x0 + 16}" y="{y0 + 26}" font-family="Verdana,DejaVu Sans,sans-serif" '
                f'font-size="12.5" font-weight="700" fill="{color["strong"]}">'
                f'{esc(layout["group_labels"].get(group, group))}</text></g>'
            )

    # Relacionamentos declarados no DBML (chaves estrangeiras reais).
    for idx, ref in enumerate(model.refs):
        if ref.origin not in pos or ref.dest not in pos:
            continue
        t_o, t_d = model.tables[ref.origin], model.tables[ref.dest]
        p_o, p_d = pos[ref.origin], pos[ref.dest]
        w = uniform
        y1 = column_y(t_o, p_o, ref.origin_col)
        y2 = column_y(t_d, p_d, ref.dest_col)
        labels = ("1", "1") if ref.one_to_one else ("N", "1")
        if p_d[0] > p_o[0] + w / 2:                     # destino à direita
            x1, x2 = p_o[0] + w, p_d[0]
            mid = (x1 + x2) / 2
        elif p_d[0] + w / 2 < p_o[0]:                   # destino à esquerda
            x1, x2 = p_o[0], p_d[0] + w
            mid = (x1 + x2) / 2
        else:                                           # mesma coluna: contorna
            x1, x2 = p_o[0], p_d[0]
            mid = min(x1, x2) - 26 - (idx % 3) * 12
        parts.append(edge(x1, y1, x2, y2, mid, labels, False, REL_LINE))

    # Vínculos lógicos entre bancos: existem no evento, não no schema.
    for link in layout.get("logical_links", []):
        o_tab, o_col = link["from"].split(".")
        d_tab, d_col = link["to"].split(".")
        if o_tab not in pos or d_tab not in pos:
            continue
        y1 = column_y(model.tables[o_tab], pos[o_tab], o_col)
        y2 = column_y(model.tables[d_tab], pos[d_tab], d_col)
        parts.append(
            edge(
                pos[o_tab][0] + uniform, y1, pos[d_tab][0], y2,
                link["mid"], ("", ""), True, "#8a93a6",
            )
        )

    # Tabelas.
    for name, table in model.tables.items():
        if name not in pos:
            continue
        key = next(
            (g.removesuffix("_db") for g, ts in model.groups.items() if name in ts),
            "scheduling",
        )
        parts.append(
            table_box(
                table, pos[name][0], pos[name][1], uniform,
                PALETTE.get(key, PALETTE["scheduling"]),
            )
        )

    # Enumerações.
    enum_positions = layout.get("enum_positions", {})
    if enum_positions and layout.get("enums_title"):
        x0 = min(p[0] for p in enum_positions.values())
        y0 = min(p[1] for p in enum_positions.values())
        parts.append(
            f'<text x="{x0}" y="{y0 - 12}" font-family="Verdana,DejaVu Sans,sans-serif" '
            f'font-size="12" font-weight="700" fill="{FAINT_INK}">'
            f'{esc(layout["enums_title"])}</text>'
        )
    for name, enum in model.enums.items():
        if name in enum_positions:
            x, y = enum_positions[name]
            parts.append(enum_box(enum, x, y, uniform))

    width = layout["width"]
    height = layout["height"]
    legend_y = height - 54

    header = (
        f'<rect width="{width}" height="{height}" fill="{PAPER}"/>'
        f'<text x="40" y="46" font-family="Verdana,DejaVu Sans,sans-serif" font-size="21" '
        f'font-weight="700" fill="{INK}">{esc(layout["title"])}</text>'
        f'<text x="40" y="70" font-family="Verdana,DejaVu Sans,sans-serif" font-size="12.5" '
        f'fill="{FAINT_INK}">{esc(layout["subtitle"])}</text>'
    )

    legend = (
        f'<g font-family="Verdana,DejaVu Sans,sans-serif" font-size="11" fill="{FAINT_INK}">'
        f'<text x="40" y="{legend_y}" font-weight="700" fill="{INK}">Legenda</text>'
        f'<text x="40" y="{legend_y + 18}">'
        f'PK chave primária · FK chave estrangeira · U índice único · ix índice · '
        f'* obrigatório (NOT NULL) · N—1 muitos para um · 1—1 um para um'
        f'</text>'
        f'<text x="40" y="{legend_y + 34}">{esc(layout["legend_note"])}</text></g>'
    )

    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}" role="img" '
        f'aria-label="{esc(layout["title"])}">'
        f"<title>{esc(layout['title'])}</title>"
        f"{header}{''.join(parts)}{legend}</svg>\n"
    )


# ---------------------------------------------------------------------------
# Layouts — posição de cada caixa, por versão do modelo
# ---------------------------------------------------------------------------

LAYOUTS = {
    "v1-identidade-e-cadastros": {
        "title": "Hospital — modelo de dados · v1: identidade e cadastros",
        "subtitle": (
            "F1 (Sprint 1) · banco scheduling · os tres tipos de usuario do enunciado, "
            "cada um com cadastro proprio"
        ),
        "legend_note": (
            "Perfil unico por usuario: indice unico uk_user_role_user. "
            "Vinculo unico: CHECK num_nonnulls(patient_id, doctor_id, nurse_id) = 1."
        ),
        "enums_title": "Dominio fechado — no PostgreSQL vira VARCHAR + CHECK, nao tipo ENUM nativo",
        "width": 1280,
        "height": 970,
        "draw_groups": False,
        "group_labels": {},
        "positions": {
            "role": (110, 180),
            "user_role": (110, 420),
            "user_account": (505, 180),
            "nurse": (505, 480),
            "patient": (900, 180),
            "doctor": (900, 480),
        },
        "enum_positions": {"role_name": (110, 760)},
    },
    "v2-agendamento": {
        "title": "Hospital — modelo de dados · v2: agendamento de consultas",
        "subtitle": (
            "v1 + F2 e F3 (Sprint 2) · banco scheduling completo · appointment e o unico "
            "agregado de escrita do sistema"
        ),
        "legend_note": (
            "RN2 (medico sem dois horarios iguais): indice unico parcial "
            "uk_appointment_schedule_doctor WHERE status <> 'CANCELLED'."
        ),
        "enums_title": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "width": 2100,
        "height": 1230,
        "draw_groups": False,
        "group_labels": {},
        "positions": {
            "role": (110, 180),
            "user_role": (110, 420),
            "user_account": (505, 180),
            "nurse": (505, 480),
            "patient": (900, 180),
            "doctor": (900, 480),
            "published_event": (1295, 180),
            "event_delivery": (1295, 450),
            "encounter": (1295, 720),
            "appointment": (1690, 180),
        },
        "enum_positions": {
            "role_name": (110, 1000),
            "appointment_status": (505, 1000),
            "event_type": (900, 1000),
            "publication_status": (1295, 1000),
            "publication_channel": (1690, 1000),
        },
    },
    "v3-notificacao": {
        "title": "Hospital — modelo de dados · v3: notificacao ao paciente",
        "subtitle": (
            "v2 + F4 (Sprint 3) · PostgreSQL no scheduling, MongoDB no notification · "
            "nenhuma FK atravessa a fronteira"
        ),
        "legend_note": (
            "Tracejado = vinculo logico que viaja dentro do anuncio, nao chave "
            "estrangeira. O grupo MongoDB mostra colecoes: os tipos sao da notacao do diagrama."
        ),
        "enums_title": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "width": 2500,
        "height": 1440,
        "draw_groups": True,
        "group_labels": {
            "scheduling_db": "banco scheduling · PostgreSQL · dono das escritas",
            "notification_db": "banco notification · MongoDB · colecoes, nao tabelas",
        },
        "positions": {
            "role": (110, 180),
            "user_role": (110, 420),
            "user_account": (505, 180),
            "nurse": (505, 480),
            "patient": (900, 180),
            "doctor": (900, 480),
            "published_event": (1295, 180),
            "event_delivery": (1295, 450),
            "encounter": (1295, 720),
            "appointment": (1690, 180),
            "notification": (2085, 180),
            "processed_event": (2085, 570),
        },
        "enum_positions": {
            "role_name": (110, 1040),
            "appointment_status": (505, 1040),
            "event_type": (900, 1040),
            "publication_status": (1295, 1040),
            "publication_channel": (1690, 1040),
            "notification_type": (2085, 1040),
            "notification_status": (2085, 1180),
        },
        "logical_links": [
            {"from": "appointment.id", "to": "notification.appointment_id", "mid": 2035},
        ],
    },
    "v4-modelo-final": {
        "title": "Hospital — modelo de dados · v4: modelo final (os tres bancos)",
        "subtitle": (
            "v3 + F5 (Sprint 4) · PostgreSQL (scheduling, history) e MongoDB "
            "(notification) · um banco por servico"
        ),
        "legend_note": (
            "Tracejado = vinculo logico no anuncio (Kafka ou RabbitMQ); doctor.id chega ao historico do mesmo "
            "modo (omitido para nao cruzar linhas). O grupo MongoDB mostra colecoes, nao tabelas."
        ),
        "enums_title": "Dominios fechados — no PostgreSQL viram VARCHAR + CHECK, nao tipo ENUM nativo",
        "width": 2900,
        "height": 1310,
        "draw_groups": True,
        "group_labels": {
            "scheduling_db": "banco scheduling · PostgreSQL · dono das escritas",
            "notification_db": "banco notification · MongoDB · colecoes, nao tabelas",
            "history_db": "banco history · PostgreSQL · modelo de leitura",
        },
        "positions": {
            "role": (110, 180),
            "user_role": (110, 420),
            "user_account": (505, 180),
            "nurse": (505, 480),
            "patient": (900, 180),
            "doctor": (900, 480),
            "published_event": (1295, 180),
            "event_delivery": (1295, 450),
            "encounter": (1295, 720),
            "appointment": (1690, 180),
            "notification": (2085, 340),
            "processed_event": (2085, 730),
            "appointment_history": (2480, 340),
            "patient_history": (2480, 690),
            "doctor_history": (2480, 840),
        },
        "enum_positions": {
            "role_name": (110, 1050),
            "appointment_status": (505, 1050),
            "event_type": (900, 1050),
            "publication_status": (1295, 1050),
            "publication_channel": (1690, 1050),
            "notification_type": (2085, 1050),
            "notification_status": (2480, 1050),
        },
        "logical_links": [
            {"from": "appointment.id", "to": "appointment_history.appointment_id", "mid": 2440},
            {"from": "appointment.patient_id", "to": "patient_history.patient_id", "mid": 2420},
            {"from": "appointment.id", "to": "notification.appointment_id", "mid": 2035},
        ],
    },
}

def main() -> int:
    root = Path(__file__).resolve().parents[1]
    dest = root / "images"
    dest.mkdir(parents=True, exist_ok=True)

    for name, layout in LAYOUTS.items():
        source = root / f"{name}.dbml"
        if not source.exists():
            print(f"ERRO: {source} não existe", file=sys.stderr)
            return 1
        model = read_dbml(source)
        output = dest / f"{name}.svg"
        output.write_text(render_svg(model, layout), encoding="utf-8")
        missing = [t for t in model.tables if t not in layout["positions"]]
        warning = f"  ATENÇÃO: sem posição no layout: {missing}" if missing else ""
        print(
            f"{output.relative_to(root.parents[1])}  "
            f"{len(model.tables)} tabelas, {len(model.refs)} relacionamentos, "
            f"{len(model.enums)} enums{warning}"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
