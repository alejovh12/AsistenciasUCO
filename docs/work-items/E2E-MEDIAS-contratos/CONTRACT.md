---
status: active
type: work-item
scope: backend
owner: backend-team
last-reviewed: 2026-12-02
---

# CONTRACT — Medias de la campaña E2E 2026-11-30 (H-27, H-31, H-30)

Cambios de contrato acordados con la persona responsable del proyecto el 2026-12-02 ("si tienes que cambiar el contrato, hazlo y que quede bien").
Todos son **aditivos o de rechazo más estricto**; ningún campo ni ruta existente se retira. Fuente de los hallazgos:
`AsistenciasUCO-Infra/docs/pruebas-e2e-2026-11-30/HALLAZGOS.md`.

## H-27 — Estado del enlace de verificación o activación

| Aspecto | Valor |
|---|---|
| Ruta | `POST /api/v1/public/verificar-correo/estado` (pública; credencial = el token de un solo uso del enlace) |
| Cuerpo | `{ "token": "<token del fragmento>" }` (mismo `VerificarCorreoRequest`; el token no viaja en la URL) |
| Respuesta 200 | `{ "exitoso": true, "datos": { "vigente": true \| false } }` |
| Semántica | `vigente=false` para cualquier token que no se pueda usar (ausente, mal formado, desconocido, vencido, usado o revocado), sin distinguir el motivo. No consume el token, no toca el proveedor de identidad y no devuelve datos personales. |
| Límite | Comparte el contador por IP de `VerificacionCorreoRateLimitFilter` con `POST /verificar-correo` (429). |
| Seguridad | `SecurityPublicEndpoints.VERIFICAR_CORREO_ESTADO`, `permitAll` y exención del PEP; entrada en `infra/security-baseline/access-catalog.json` (`exempt`). |
| Consumidor | Frontend `/activar-cuenta`: consulta el estado antes de mostrar el formulario; un enlace usado o vencido muestra el aviso y no el formulario. Si la consulta falla, abre el formulario y la activación real decide. |
| SQL | Reutiliza `usp_consultar_token_verificacion_correo` (sin cambios). |

## H-31 — INP del plan de estudio con formato y rango

| Aspecto | Valor |
|---|---|
| Rutas | `POST` y `PUT /api/v1/coordinador/planes-estudio` (sin cambio de firma) |
| Regla nueva | `inp` es `YYYY` o `YYYYP` (el Frontend toma los primeros 4 dígitos como año); año entre `PLAN_ESTUDIO/INP_ANIO_MINIMO` (1990) y el año actual + `INP_ANIOS_FUTURO` (5); periodo entre 1 y `INP_PERIODO_MAXIMO` (3). |
| Error | 400 con código `PLA_007` y el texto de la BD con el rango vigente (`{}` = año mínimo y máximo). Un parámetro `INP_*` faltante o inválido responde `GEN_001` (fail-closed). |
| Backend | `MensajeUsuarioErrorCode.PLA_007` (VALIDATION), clasificado en `DbFailureClassifier` y con mensaje de la BD conservado en `DbExceptionTranslator`. |
| SQL | Migración 87 de la BD (`usp_registrar_o_actualizar_plan_estudio`, parámetros y mensaje `PLA_007`). |

## H-30 — Estado del correo en la lista de estudiantes del administrador

| Aspecto | Valor |
|---|---|
| Ruta | `GET /api/v1/admin/estudiantes` |
| Campo nuevo | `correoConfirmado` (`boolean`, nullable) en cada elemento. `false` = cuenta con el correo sin verificar; `null` = la BD no lo informa (BD anterior a la migración 87). |
| Compatibilidad | Aditivo; los constructores previos de `EstudianteInstitucionProjection` y `EstudianteInstitucionDTO` se conservan. |
| SQL | Migración 87: `usp_buscar_estudiantes_institucion_paginado` agrega `correoConfirmado` al final del resultset. |

## Fuera de alcance de este work item

- H-16 en la planilla del docente y el texto de las alertas: requiere exponer `horasPeriodo` (ya existe en `uv_resumen_asistencia_estudiante_grupo`) en `IndicadoresAsistenciaDTO` y en los SP `usp_consultar_resumen_asistencia_grupo_docente_paginado` y `usp_consultar_resumen_asistencia_estudiante`. Pendiente.
- H-14, H-13, H-11, H-20, H-43: se resolvieron solo en el Frontend (sin cambio de contrato).
