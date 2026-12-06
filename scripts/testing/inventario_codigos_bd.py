#!/usr/bin/env python3
"""Regenera src/test/resources/dbcode/codigos_dbcode_bd.txt (DEUDA-002 A / TD-131).

Inventario de TODOS los codigos que la BD emite con ``DBCODE=<codigo>``: los que un SP, una funcion o un trigger de schema/
(stored-procedures, functions, triggers) entrega a ``usp_obtener_mensaje_catalogo`` (``@p_codigo = 'X'``), cita en un
``DBCODE=X`` literal o nombra como literal ``'AAA_000'`` / ``'ERR_...'``. Cada codigo lleva el tipo que tiene en el
catalogo de mensajes de la BD (schema/seed/*.sql y, si falta, migrations/*_up.sql); sin fila de catalogo: SIN_CATALOGO.

Uso (desde la raiz del backend):
    python -X utf8 -I scripts/testing/inventario_codigos_bd.py <ruta-repo-BD> [salida.txt]

Formato: ``codigo;tipoCatalogo;primerSpQueLoEmite`` (orden alfabetico por codigo). La prueba
DbCodesParidadInventarioTd131Test compara este archivo con el clasificador del backend y, si el arbol de la BD
esta disponible, tambien con el arbol (misma logica de extraccion: mantenerlas iguales).
"""
import pathlib
import re
import sys

TUPLA = re.compile(r"^\s*\(\s*'([A-Za-z][A-Za-z0-9_]*_[A-Za-z0-9_]+)'\s*,\s*'([A-Z_]+)'\s*,\s*'(?:BAJO|MEDIO|ALTO|CRITICO)'", re.M)
LITERAL = re.compile(r"@p_codigo\s*=\s*'([A-Z0-9_]+)'|DBCODE=([A-Z0-9_]+)|'([A-Z]{2,5}_[0-9]{3})'|'(ERR_[A-Z0-9_]+)'")
CODIGO_VALIDO = re.compile(r"^(?:[A-Z]{2,5}_[0-9]{3}|ERR_[A-Z0-9_]+)$")


def leer(ruta):
    return ruta.read_text(encoding="utf-8-sig", errors="replace")


def sin_comentarios_de_linea(texto):
    return "\n".join(l for l in texto.splitlines() if not l.strip().startswith("--"))


def inventario(raiz):
    catalogo = {}
    for archivo in sorted((raiz / "schema" / "seed").glob("*.sql")) + sorted((raiz / "migrations").glob("*_up.sql")):
        for m in TUPLA.finditer(leer(archivo)):
            catalogo.setdefault(m.group(1), m.group(2))
    emitidos = {}
    fuentes = []
    for carpeta in ("stored-procedures", "functions", "triggers"):
        fuentes += sorted((raiz / "schema" / carpeta).glob("*.sql"))
    for archivo in fuentes:
        for m in LITERAL.finditer(sin_comentarios_de_linea(leer(archivo))):
            codigo = next(g for g in m.groups() if g)
            if CODIGO_VALIDO.match(codigo):
                emitidos.setdefault(codigo, archivo.stem)
    return [(c, catalogo.get(c, "SIN_CATALOGO"), emitidos[c]) for c in sorted(emitidos)]


def main():
    raiz = pathlib.Path(sys.argv[1])
    salida = pathlib.Path(sys.argv[2] if len(sys.argv) > 2 else "src/test/resources/dbcode/codigos_dbcode_bd.txt")
    filas = inventario(raiz)
    with open(salida, "w", encoding="utf-8", newline="\n") as out:
        out.write("# Generado por scripts/testing/inventario_codigos_bd.py desde el repo de BD (schema/). No editar a mano.\n")
        out.write("# codigo;tipoCatalogo;primerSpQueLoEmite\n")
        for fila in filas:
            out.write(";".join(fila) + "\n")
    print(len(filas), "codigos ->", salida)


if __name__ == "__main__":
    main()
