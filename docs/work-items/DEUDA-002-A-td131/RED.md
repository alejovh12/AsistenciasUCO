# DEUDA-002 A (TD-131, backend) - Fase 03 RED

Rama `fix/deuda-002-td131-be`. Solo pruebas, inventario y generador; `src/main` intacto.

- `scripts/testing/inventario_codigos_bd.py <repo-BD>` genera `src/test/resources/dbcode/codigos_dbcode_bd.txt` (290 codigos que la BD emite con `DBCODE=`: literales `@p_codigo = 'X'`, `DBCODE=X` y `'AAA_000'`/`'ERR_...'` en SP, funciones y triggers, sin comentarios; tipo del catalogo de mensajes de la BD).
- `DbCodesParidadInventarioTd131Test` (249 casos): cada codigo de rechazo del inventario debe estar en `DbFailureClassifier`; las excepciones justificadas son los tipos de catalogo SUCCESS, INFORMATIVO e INFO; ningun codigo sin fila de catalogo; las cinco divergencias (CORR_001, KPI_002, FES_003, FES_009, AQR_006) se alinearon en la BD (ver DECISIONES.md 2): ya no hay divergencias; con el arbol de la BD disponible (`-Duco.bd.path`, `UCO_BD_PATH` o `../GestioAsistenciaDB`) el inventario versionado debe coincidir con la extraccion del arbol.

## Resultado: no hay rojo real

Los 32 codigos de TD-131 resultaron ser mensajes de exito o informativos (ADS_001, REC_001, TOM_008..TOM_011, GEN_004, GEN_005...), no rechazos: la BD los devuelve con `estadoResultado = 1` y no pasan por el clasificador. Todo codigo de rechazo que emite la BD ya esta clasificado (lo dejo comprobado por la prueba, que pasa 249/249 desde el primer momento). La prueba si discrimina: al quitar `case "TOM_004"` del clasificador falla con `El codigo TOM_004 (BUSINESS_ERROR) que emite la BD no esta en DbFailureClassifier` (mutacion local, revertida).
