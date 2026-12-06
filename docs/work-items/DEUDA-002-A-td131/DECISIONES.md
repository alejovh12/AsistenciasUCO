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

## 2. Divergencias catalogo/clasificador (CORR_001, KPI_002, FES_003, FES_009, AQR_006)

No se cambia ninguna: alinearlas cambia el estado HTTP publicado y choca con pruebas vigentes (`DbFailureClassifierTd007Test.TECNICOS_POR_DECISION/NEGOCIO_POR_DECISION`, `DbFailureClassifierA02Test`, `DbFailureClassifierSesionCanceladaFestivosTest`, `DbFailureClassifierTomaQrTest`; regla 4 del encargo: detenerse y reportar). La prueba nueva (`las_divergencias_catalogo_clasificador_estan_fijadas_y_justificadas`) fija ambos lados: si el tipo del catalogo de la BD o el `ErrorKind` del backend cambia, falla y obliga a revisar esta tabla.

| Codigo | SP / condicion | Catalogo BD | Backend hoy | Texto | Propuesta (decision del responsable) |
|---|---|---|---|---|---|
| CORR_001 | cualquier SP publico: `idCorrelacion` ausente o no UUID | BUSINESS_ERROR / CRITICO | 500 `ERR_DB_CATALOG_INCONSISTENT` | el usuario ve el mensaje generico de soporte | Mantener: el backend siempre propaga el correlativo, su ausencia es un defecto de integracion, no de negocio. Corregir el tipo en el seed de la BD a TECHNICAL_ERROR. |
| KPI_002 | `usp_resolver_{programa_coordinador,facultad_decano,institucion_administrador}_interno` (KPI): faltan `ASISTENCIA/UMBRAL_ALERTA_*` en `CatalogoParametro` | BUSINESS_ERROR / CRITICO | 500 `ERR_DB_CATALOG_INCONSISTENT` | generico | Mantener (fallo de configuracion). Corregir el tipo en el seed de la BD a TECHNICAL_ERROR. |
| FES_003 | `usp_cargar_dias_festivos_interno`: total de festivos fuera de `FESTIVOS/MINIMO_POR_ANIO..MAXIMO_POR_ANIO` | VALIDATION_ERROR | 500 (`FestivoErrorCode.FES_003`, TECHNICAL) con texto propio | "El listado de festivos no tiene una cantidad valida de dias." | Candidato a 400 (`ErrorKind.VALIDATION`): lo causa la entrada. Requiere cambiar las pruebas `DbFailureClassifierSesionCanceladaFestivosTest` y `Td007Test`, por eso queda como decision. |
| FES_009 | `usp_aplicar_festivos_*`: grupos que fallaron al aplicar | BUSINESS_ERROR | 500 (`FestivoErrorCode.FES_009`, TECHNICAL) con texto propio | "Algunos grupos no se pudieron actualizar con los festivos." | Mantener 500 (fallo parcial interno, el detalle va al log) y corregir el tipo en el seed de la BD, o pasar a 409 si el responsable lo prefiere. |
| AQR_006 | `usp_abrir_qr_toma` / rotacion: PIN repetido entre activos | TECHNICAL_ERROR / BAJO | 409 `AsistenciaQrErrorCode.AQR_006` (CONFLICT) | "No fue posible generar el codigo. Intenta de nuevo." | Mantener 409 (reintento inmediato); corregir el tipo en el seed de la BD a BUSINESS_ERROR. |

Las correcciones de seed de la BD (CORR_001, KPI_002, FES_009, AQR_006) pertenecen al repo de BD y no se hacen aqui.
