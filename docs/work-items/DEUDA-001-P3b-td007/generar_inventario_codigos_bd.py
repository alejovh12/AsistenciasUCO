#!/usr/bin/env python3
"""Regenera src/test/resources/td007/db-error-codes.csv (TD-007, DEUDA-001 P3b).

Uso (desde la raiz del backend):
    python -I docs/work-items/DEUDA-001-P3b-td007/generar_inventario_codigos_bd.py <ruta-repo-BD> [salida.csv]

Inventario = codigos de rechazo/error de la tabla de mensajes (schema/seed/*.sql, tuplas
('CODIGO','TIPO','SEVERIDAD',N'texto')) cuyo tipo NO es SUCCESS/INFORMATIVO/INFO y que ademas aparecen como
token en algun SQL de schema/ distinto de los seeds (los codigos que solo existen en el catalogo, p. ej. los
de la capa de aplicacion ERR_*, VAL_APP_*, ACC_APP_*, NOF_APP_*, no los emite ningun SP).
"""
import glob
import re
import sys

root = sys.argv[1]
salida = sys.argv[2] if len(sys.argv) > 2 else "src/test/resources/td007/db-error-codes.csv"
tupla = re.compile(r"\(\s*'([A-Za-z0-9_]+)'\s*,\s*'([A-Z_]+)'\s*,\s*'(BAJO|MEDIO|ALTO|CRITICO)'")
sin_error = {"SUCCESS", "INFORMATIVO", "INFO"}

catalogo = {}
for f in sorted(glob.glob(root + "/schema/seed/*.sql")):
    texto = open(f, encoding="utf-8-sig", errors="replace").read()
    for m in tupla.finditer(texto):
        catalogo.setdefault(m.group(1), m.group(2))

sql = []
for f in glob.glob(root + "/schema/**/*.sql", recursive=True):
    if "/seed/" in f.replace("\\", "/"):
        continue
    sql.append(open(f, encoding="utf-8-sig", errors="replace").read())
sql = "\n".join(sql)

filas = []
for codigo, tipo in sorted(catalogo.items()):
    if tipo in sin_error:
        continue
    if re.search(r"(?<![A-Za-z0-9_])" + re.escape(codigo) + r"(?![A-Za-z0-9_])", sql):
        filas.append((codigo, tipo))

with open(salida, "w", encoding="utf-8", newline="\n") as out:
    out.write("# Generado por docs/work-items/DEUDA-001-P3b-td007/generar_inventario_codigos_bd.py desde el repo de BD (schema/seed + schema/).\n")
    out.write("# codigo;tipoCatalogo\n")
    for codigo, tipo in filas:
        out.write(codigo + ";" + tipo + "\n")
print(len(filas), "codigos ->", salida)
