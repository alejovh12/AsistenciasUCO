# DEUDA-002 A (TD-131, backend): decisiones

## 1. Hallazgo: los codigos "sin clasificar" no son rechazos

Inventario completo de la BD (`scripts/testing/inventario_codigos_bd.py`, BD `develop` HEAD `2a56c05`): 290 codigos emitidos con `DBCODE=`.

| Tipo de catalogo | Codigos | En el clasificador |
|---|---|---|
| BUSINESS_ERROR | 204 | 204 |
| VALIDATION_ERROR | 27 | 27 |
| SYSTEM_ERROR | 11 | 11 |
| TECHNICAL_ERROR | 3 | 3 |
| SUCCESS | 39 | 0 (excepcion justificada) |
| INFORMATIVO | 6 | 0 (excepcion justificada) |

Los 45 codigos que `DbFailureClassifier` no conoce (los "32" de TD-131 eran un recuento parcial de estos) son todos mensajes de exito o informativos: el SP los devuelve con `estadoResultado = 1` y el mensaje tecnico `DBCODE=<codigo>|...`, no lanza `THROW` ni llega a `DbExceptionTranslator`. Clasificarlos como 400/403/404/409 seria incorrecto (publicaria un exito como error). **No se anade ningun `case`**; no hay cambio en `src/main`, en el catalogo de respaldo ni en la siembra del Catalogo de mensajes (el fixture `messageucolab/catalogo-mensajes-usuario.psv` ya trae los textos y `MensajeRespaldoParidadCatalogoTest` sigue en verde).

Excepciones (regla de la prueba: tipo de catalogo SUCCESS, INFORMATIVO o INFO):

| Codigo | SP que lo emite (primero) | Tipo catalogo | Tipo HTTP |
|---|---|---|---|
| ADS_001 | `usp_admitir_estudiante` | SUCCESS | no aplica (estadoResultado = 1) |
| ALR_001 | `usp_evaluar_alertas_inasistencia_grupo` | SUCCESS | no aplica (estadoResultado = 1) |
| ALR_003 | `usp_evaluar_alertas_inasistencia_grupo` | SUCCESS | no aplica (estadoResultado = 1) |
| ALR_007 | `usp_actualizar_resolutores_revisiones_cancelacion` | SUCCESS | no aplica (estadoResultado = 1) |
| AQR_008 | `usp_registrar_asistencia_por_token` | SUCCESS | no aplica (estadoResultado = 1) |
| AQR_009 | `usp_registrar_asistencia_por_token` | SUCCESS | no aplica (estadoResultado = 1) |
| AQR_012 | `usp_abrir_qr_toma` | SUCCESS | no aplica (estadoResultado = 1) |
| AQR_013 | `usp_cerrar_qr_toma` | SUCCESS | no aplica (estadoResultado = 1) |
| ASI_011 | `usp_toggle_estado_asignatura` | SUCCESS | no aplica (estadoResultado = 1) |
| ASI_012 | `usp_toggle_estado_asignatura` | SUCCESS | no aplica (estadoResultado = 1) |
| DEC_003 | `usp_cambiar_estado_decano` | SUCCESS | no aplica (estadoResultado = 1) |
| EST_007 | `usp_actualizar_semestre_estudiante_programa` | SUCCESS | no aplica (estadoResultado = 1) |
| FES_005 | `usp_cargar_dias_festivos_interno` | SUCCESS | no aplica (estadoResultado = 1) |
| FES_008 | `usp_aplicar_festivos_automatico` | SUCCESS | no aplica (estadoResultado = 1) |
| GEN_004 | `usp_abrir_ventana_matricula_grupo` | SUCCESS | no aplica (estadoResultado = 1) |
| GEN_005 | `usp_actualizar_coordinador` | SUCCESS | no aplica (estadoResultado = 1) |
| HOR_010 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| HOR_011 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| HOR_012 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| HOR_013 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| HOR_014 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| IDE_002 | `usp_corregir_identidad_usuario_interno` | SUCCESS | no aplica (estadoResultado = 1) |
| PER_006 | `usp_eliminar_periodo_academico` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_001 | `usp_actualizar_parametro` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_011 | `usp_actualizar_parametro` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_013 | `usp_sincronizar_parametro_catalogo_externo` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_014 | `usp_sincronizar_parametro_catalogo_externo` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_015 | `usp_sincronizar_parametro_catalogo_externo` | SUCCESS | no aplica (estadoResultado = 1) |
| PRM_016 | `usp_sincronizar_parametro_catalogo_externo` | SUCCESS | no aplica (estadoResultado = 1) |
| RCN_011 | `usp_decidir_revision_cancelacion` | SUCCESS | no aplica (estadoResultado = 1) |
| REC_001 | `usp_crear_receso_academico` | SUCCESS | no aplica (estadoResultado = 1) |
| REC_002 | `usp_retirar_receso_academico` | SUCCESS | no aplica (estadoResultado = 1) |
| REC_011 | `usp_previsualizar_horario_grupo` | INFORMATIVO | no aplica (estadoResultado = 1) |
| RET_005 | `usp_retirar_estudiante_grupo` | SUCCESS | no aplica (estadoResultado = 1) |
| REV_008 | `usp_retirar_solicitud_revision_asistencia` | SUCCESS | no aplica (estadoResultado = 1) |
| SES_014 | `usp_cancelar_sesion` | SUCCESS | no aplica (estadoResultado = 1) |
| SES_020 | `usp_cancelar_sesion_coordinador` | SUCCESS | no aplica (estadoResultado = 1) |
| SES_022 | `usp_crear_sesion_interno` | SUCCESS | no aplica (estadoResultado = 1) |
| SES_026 | `usp_aprobar_solicitud_sesion` | SUCCESS | no aplica (estadoResultado = 1) |
| SES_027 | `usp_rechazar_solicitud_sesion` | SUCCESS | no aplica (estadoResultado = 1) |
| TOM_008 | `usp_abrir_toma_asistencia` | SUCCESS | no aplica (estadoResultado = 1) |
| TOM_009 | `usp_cerrar_toma_asistencia` | SUCCESS | no aplica (estadoResultado = 1) |
| TOM_010 | `usp_registrar_asistencias_toma` | SUCCESS | no aplica (estadoResultado = 1) |
| TOM_011 | `usp_cerrar_toma_asistencia` | SUCCESS | no aplica (estadoResultado = 1) |
| VCE_006 | `usp_confirmar_verificacion_correo` | SUCCESS | no aplica (estadoResultado = 1) |

## 2. Divergencias catalogo/clasificador (CORR_001, KPI_002, FES_003, FES_009, AQR_006): decision final

Decision del orquestador (el responsable le delego inferir y documentar los tipos): el contrato HTTP del backend NO cambia (sus estados ya estan fijados por las pruebas de TD-007, que se conservan). Se corrige el catalogo de la BD para que refleje lo publicado. Fix en el repo de BD (rama `fix/deuda-002-td131-bd`, migracion 106, semillas `04`, `18`, `34` y `35`, severidad sin cambio):

| Codigo | SP / condicion | Tipo en el catalogo antes | Tipo ahora | Backend (sin cambio) |
|---|---|---|---|---|
| CORR_001 | cualquier SP publico: `idCorrelacion` ausente o no UUID | BUSINESS_ERROR | TECHNICAL_ERROR | 500 `ERR_DB_CATALOG_INCONSISTENT` |
| KPI_002 | `usp_resolver_{programa_coordinador,facultad_decano,institucion_administrador}_interno` (KPI): faltan `ASISTENCIA/UMBRAL_ALERTA_*` | BUSINESS_ERROR | TECHNICAL_ERROR | 500 `ERR_DB_CATALOG_INCONSISTENT` |
| FES_003 | `usp_cargar_dias_festivos_interno`: total fuera de `FESTIVOS/MINIMO_POR_ANIO..MAXIMO_POR_ANIO` | VALIDATION_ERROR | TECHNICAL_ERROR | 500 `FestivoErrorCode.FES_003` |
| FES_009 | `usp_aplicar_festivos_automatico` / `_periodo`: grupos que fallaron al aplicar | BUSINESS_ERROR | TECHNICAL_ERROR | 500 `FestivoErrorCode.FES_009` |
| AQR_006 | `usp_abrir_qr_toma` / `usp_rotar_token_asistencia_interno`: PIN repetido entre activos | TECHNICAL_ERROR | BUSINESS_ERROR | 409 `AsistenciaQrErrorCode.AQR_006` |

Posible mejora (no es deuda): publicar FES_003 como 400 (`ErrorKind.VALIDATION`), porque lo causa la entrada del usuario. Queda descartado por ahora.

### Cambio autorizado de una prueba congelada

`DbCodesParidadInventarioTd131Test` fijaba las cinco divergencias como excepciones. Con el catalogo corregido ya no hay ninguna: el orquestador autorizo reemplazar `las_divergencias_catalogo_clasificador_estan_fijadas_y_justificadas` por `ningun_codigo_diverge_entre_el_tipo_del_catalogo_y_el_kind_publicado` (parametrizada: todo rechazo con tipo SYSTEM_ERROR/TECHNICAL_ERROR se publica como `ErrorKind.TECHNICAL`; el resto, no tecnico) y `las_cinco_divergencias_de_td131_quedaron_alineadas_en_el_catalogo`. El inventario versionado se regenero con `inventario_codigos_bd.py` contra la BD corregida y `TESTS_FROZEN.sha256` se recalculo. No se relajo ninguna asercion: la prueba es mas estricta (ahora exige "cero divergencias" para los 245 rechazos, no solo para los cinco).

`src/test/resources/td007/db-error-codes.csv` (fixture congelado de `DbFailureClassifierTd007Test`) no se toca: conserva los tipos viejos y su prueba sigue valida con sus decisiones TECNICOS_POR_DECISION/NEGOCIO_POR_DECISION (el kind publicado no cambio).

### Inventario actualizado tras mezclar TD-130 (2026-12-05)

Al rebasar sobre `develop` con la migracion 105 (TD-130, BD PR 190) la prueba de paridad fallo como debia: la BD emite un codigo nuevo, `ARC_008` (BUSINESS_ERROR, el soporte no esta huerfano), que el clasificador no conocia, y `ARC_001` ahora sale tambien de `usp_marcar_objeto_soporte_borrado`. Se corrigio el codigo de produccion: `DbFailureClassifier` clasifica `ARC_008` como `CommonErrorCode.CONFLICT` (409, conflicto de estado, igual que `ARC_002`), con su prueba en `DbExceptionTranslatorSoporteTest`. El inventario se regenero con `inventario_codigos_bd.py` contra el `develop` de BD (291 codigos) y el orquestador autorizo recalcular su hash en `TESTS_FROZEN.sha256`. La prueba congelada no cambio.
