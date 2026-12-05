# TD-007 (DEUDA-001 P3b, lado backend): pruebas en rojo (fase 03)

Rama `fix/deuda-001-p3b-td007` (desde `fix/deuda-001-p3-backend`). Solo pruebas y recursos de prueba; `src/main` intacto. Sin `TESTS_FROZEN`.

## Archivos nuevos (no se editó ninguna prueba existente)

- `src/test/java/.../sqlserver/support/error/DbFailureClassifierTd007Test.java` (506 casos, 41 en rojo).
- `src/test/java/.../sqlserver/jpa/repository/DbCodeTranslatorNativoTd007Test.java` (9 casos, 7 en rojo, 2 guardas en verde).
- `src/test/resources/td007/db-error-codes.csv`: inventario de códigos de la BD.
- `docs/work-items/DEUDA-001-P3b-td007/generar_inventario_codigos_bd.py`: generador del inventario.

## Inventario de códigos de la BD

Fuente: repo de BD, rama `fix/deuda-001-p2-bd-codigos-rbac` (HEAD `38dd73f`).

- Catálogo de mensajes (`schema/seed/*.sql`, tuplas `('CODIGO','TIPO','SEV',N'texto')`): 575 códigos; 493 de error (se excluyen SUCCESS, INFORMATIVO, INFO).
- Inventario de prueba = los 493 que además aparecen como token en algún SQL de `schema/` que no es seed (los restantes son códigos de la capa de aplicación: `ERR_*`, `VAL_APP_*`, `ACC_APP_*`, `NOF_APP_*`, `DIS_APP_*`, que ningún SP emite, o de funciones retiradas): **248 códigos** = 207 BUSINESS_ERROR, 27 VALIDATION_ERROR, 11 SYSTEM_ERROR, 3 TECHNICAL_ERROR. Incluye los nuevos de P2: CAT_001..CAT_009, SES_032, SES_033, SEC_001, SYS_001.
- Los `CMA_*` (carga masiva) y `ERR_TIPO_VINCULACION_INVALIDO` solo existen en migraciones, ningún SP vigente los usa: fuera.
- Regenerar (desde la raíz del backend):
  `python -I docs/work-items/DEUDA-001-P3b-td007/generar_inventario_codigos_bd.py <ruta-repo-BD> src/test/resources/td007/db-error-codes.csv`
  (la prueba `inventario_incluye_los_codigos_nuevos_de_P2_y_el_catch_all` falla si el CSV pierde esos 13 códigos o baja de 240 filas).

## Pruebas, criterio y resultado actual

Comando:
`$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\jtmp -Djdk.net.hosts.file=C:\jtmp\hosts'; .\mvnw.cmd -B -ntp test -Dtest='DbFailureClassifierTd007Test,DbCodeTranslatorNativoTd007Test' -Dsurefire.failIfNoSpecifiedTests=false`

Salida: `Tests run: 515, Failures: 48, Errors: 0` (BUILD FAILURE, sin errores de compilación; todas son aserciones).

| # | Prueba | Criterio | Hoy |
|---|---|---|---|
| 1a | `todo_codigo_que_emite_la_bd_tiene_clasificacion_concreta` (246 casos, parametrizada por el CSV) | `classify(null, "DBCODE=<c>\|detalle", null)` != `ERR_DB_UNCLASSIFIED` | 14 en rojo: ARC_007, SES_032, SES_033, SYS_001, CAT_002..CAT_009, ERR_CAPACIDAD_GRUPO_INVALIDA, ALR_002 (CAT_001 ya está clasificado) |
| 1b | `el_tipo_de_la_clasificacion_respeta_el_tipo_del_catalogo` (246) | SYSTEM/TECHNICAL_ERROR => `ErrorKind.TECHNICAL`; el resto => no técnico | los mismos 14 (por no estar clasificados) |
| 1c | `codigos_dependientes_de_operacion_...` (GEN_001, VAL_007) | con `operation=null` tampoco caen en UNCLASSIFIED | 2 en rojo (hoy `classifyGen001/classifyVal007` devuelven UNCLASSIFIED sin operación) |
| 2a | `sys_001_con_detalle_de_error_nativo_es_error_tecnico_de_sistema` | `DBCODE=SYS_001\|[CORRELATION_ID=..][ERROR_NUMBER=..]..` => TECHNICAL y != UNCLASSIFIED | rojo (hoy `case "SYS_001" -> ERR_DB_UNCLASSIFIED`) |
| 2b | `sys_001_no_depende_del_texto_...` | con mensaje de usuario "estudiante inactivo/grupo no existe" o sin `[CORRELATION_ID`, misma clasificación técnica | rojo |
| 3 | `DbCodeTranslatorNativoTd007Test` (ver tabla abajo) | `DbCodeTranslator.traducir(PersistenceException)` clasifica por `SQLException.getErrorCode()` | 7 en rojo (devuelve la excepción original) |
| 4a | `el_respaldo_heuristico_por_texto_ya_no_existe` | `DbFailureClassifier` no declara `classifyLegacy`, `normalize`, `contains`, `containsAny`, `doesNotExist`, `isScheduleConflict` | rojo |
| 4b | `un_mensaje_sin_dbcode_no_se_clasifica_por_su_texto` (5) | sin DBCODE, textos que antes resolvía la heurística (estudiante no existe, cupo, correo duplicado, cruce de horario, usuario inactivo) => `ERR_DB_UNCLASSIFIED` | 5 en rojo |
| 5a | `el_dbcode_se_reconoce_aunque_el_mensaje_tecnico_traiga_prefijo` | `"[CORRELATION_ID=abc] DBCODE=ASI_006\|x"` y `"...SQLServerException: DBCODE=ASI_006\|x"` => `CatalogoErrorCode.ASI_006` | rojo (el patrón está anclado con `^`) |
| 5b | `dbTechnicalError_extrae_codigo_y_detalle_con_prefijo`, `dbCodeOf_extrae_el_codigo_con_prefijo` | `DbTechnicalError.parse` / `DbExceptionTranslator.dbCodeOf` aceptan prefijo | rojo |

### Tabla de errores nativos esperada (SP de lectura, `SQLException.getErrorCode()`)

| Número | Significado | Resultado esperado de `DbCodeTranslator.traducir` |
|---|---|---|
| 2627, 2601 | clave única/PK duplicada | `ConflictException` (409) |
| 547 | violación de FK/CHECK | `ConflictException` (409) |
| 1205 | deadlock víctima | `ApplicationException` con definición `ErrorKind.SERVICE_UNAVAILABLE` (503, reintentable) |
| 9820 | zona horaria inválida | `ApplicationException` técnica (`ErrorKind.TECHNICAL`), código != `ERR_DB_UNCLASSIFIED` |
| 8152 | cadena truncada | `ValidationException` (400) |
| el número se busca en toda la cadena de causas (p. ej. `ConstraintViolationException` -> `SQLException`) | | |

Guardas que ya pasan hoy y no deben romperse: un `DBCODE=` en el mensaje manda sobre el número nativo (2627 + `DBCODE=ASI_004` => 404); un número desconocido (99999) devuelve la misma excepción (fallo técnico).

## Conflicto con una prueba existente (no se tocó; hay que actualizarla en GREEN)

`DbTechnicalErrorTest.parse_devuelve_vacio_para_mensajes_nulos_o_fuera_de_formato` afirma `assertTrue(DbTechnicalError.parse("prefijo DBCODE=SES_001|detalle").isEmpty())`, lo contrario del criterio 5 (reconocer DBCODE con prefijo). Es un cambio formal de contrato, así que al implementar hay que invertir esa línea. Además `hasDbCodeMarker` y la rama `ERR_DB_UNCLASSIFIED` por marcador inválido quedan a criterio del implementador.

Otras 30 clases `DbFailureClassifier*Test` existentes usan siempre `DBCODE=` al inicio y no dependen de la heurística (no se ejecutaron; se revisará la suite completa en GREEN).

## Dudas

1. Código nuevo para SYS_001: las pruebas solo exigen "técnico y distinto de ERR_DB_UNCLASSIFIED" para no atar el nombre del enum; el implementador elige (p. ej. `ERR_DB_SYSTEM`).
2. GEN_001 y VAL_007 dependen del SP (`operation`); se exige solo que sin operación no caigan en UNCLASSIFIED (p. ej. GEN_001 => 404 genérico, VAL_007 => validación). Confirmar con el responsable.
3. Divergencias entre el tipo del catálogo y el clasificador vigente, que la prueba 1b conserva como decisión: CORR_001 y KPI_002 (BUSINESS en catálogo, técnicos), FES_003 (VALIDATION) y FES_009 (BUSINESS) con `ErrorKind.TECHNICAL`, AQR_006 (TECHNICAL en catálogo, 409). Conviene alinear el catálogo de la BD o la decisión.
4. Los números de la tabla nativa (547 como 409, 1205 como 503, 9820 técnico, 8152 como 400) son propuesta; el clasificador actual no tenía ninguna regla por número.
