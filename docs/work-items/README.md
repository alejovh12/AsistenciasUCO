---
status: active
type: active
scope: backend
owner: backend-team
last-reviewed: 2026-09-20
---

# Work items versionables

Convención: `LB-XXX-descripcion/`, con `PLAN.md`, `TEST_PLAN.md`, `VALIDATION.md`, `CLOSURE.md`. Se puede descomponer una fase en tareas acotadas dentro de su plan, conservando ID de fase y trazabilidad. No crear carpetas vacías.

- Copiar las [plantillas](../../.claude/templates/PLAN.md) y resolver campos con evidencia o NO APLICA justificado. Todo PLAN declara clase de cambio, rutas permitidas/prohibidas y variable principal. Para comparar contratos entre repositorios usar [CONTRACT_MATRIX](../../.claude/templates/CONTRACT_MATRIX.md).
- PLAN guarda AS-IS/TARGET, alcance, fuentes, consumidores, riesgos, rollback y resultado de [DoR](../governance/DEFINITION_OF_READY.md).
- TEST_PLAN fija conducta esperada y RED antes de implementación; registra archivos/hash o commit de los tests aprobados mediante la sección `RED_SNAPSHOT` ([estándar](../testing/TESTING_STANDARD.md#red_snapshot)).
- VALIDATION conserva comandos, resultados, cobertura, skips, dictamen y bloqueos. No versionar logs crudos/secretos.
- CLOSURE vincula [DoD](../baseline/DEFINITION_OF_DONE.md), deuda y manuales; no marca DONE si falla un gate aplicable.

`.workspace/plans`/`.workspace/validation` no son la fuente oficial. Si aparecen, trasladar solo evidencia útil y sanitizada; no copiar estado local ni worktrees.

Los work items activos se determinan desde [LINEA_BASE.md](../baseline/LINEA_BASE.md). La carpeta conserva trabajo activo y cerrado.

Ejemplo de work item técnico cerrado: [TECH-001](TECH-001-restaurar-gate-arquitectura/CLOSURE.md).

## Work item transversal quality
[QUALITY-PR15-recovery](QUALITY-PR15-recovery/PLAN.md) documenta recuperación de checks del PR #15 y no inaugura una baseline funcional. Q0 documental, Q1 diagnóstico, Q2/Q3 implementación con DoR+RED independientes, Q4 certificación remota; LB-004 sigue separada.

## Revisión y reanudación — octubre 2026
- [Auditoría independiente PR #15](QUALITY-PR15-recovery/INDEPENDENT_REVIEW_2026-10-08.md): evidencia remota, riesgos y checklist humano de merge.
- [Plan LB-004 después de PR #15](LB-004-stateless-serverless-readiness/RESUMPTION_CONTRACT_PLAN_2026-10-08.md): análisis contractual DB antes de backend/frontend. Sin implementación autorizada todavía.
- [LB-004C MinIO + ClamAV](LB-004-stateless-serverless-readiness/LB-004C-EXECUTION_REPORT.md): reanudación autorizada 2026-10-18 de la storage foundation independiente de DB; handoffs [DB](LB-004-stateless-serverless-readiness/DB_BINDING_HANDOFF.md) y [frontend](LB-004-stateless-serverless-readiness/FRONTEND_FILES_HANDOFF.md).

## Correcciones de defectos — octubre 2026
- [FIX-002 — reporte Excel de asistencia](FIX-002-reporte-asistencia-titularidad/PLAN.md): trabajo activo para validar rol y scope institucional antes de consultar o generar el XLSX; no altera OpenAPI, SQL ni el formato del reporte.
- [FIX-001](FIX-001-sse-error-content-negotiation/PLAN.md): errores de `/api/v1/realtime/stream` con `Accept: text/event-stream` respondían 500 (403 esperado) o 400 sin cuerpo; ahora el `ApiErrorResponse` se escribe siempre en JSON. Hallado en el E2E SEC-BASELINE-002.

## Corrección funcional APP-01 — 2026-11-02
- [APP-01 — parámetros institucionales](APP-01-parametros-institucionales/PLAN.md): fase A elimina la falsa escritura y mantiene modo consulta; persistencia end-to-end NOT_READY por ausencia de contrato OpenAPI y contrato DB de escritura aprobado.

## Corrección funcional APP-02 — 2026-11-02
- [APP-02 — errores multipart](APP-02-multipart-error-handling/PLAN.md): normalización de solicitudes no multipart/multipart malformadas en `POST /api/v1/archivos/subir`; DoR READY, pruebas y validación en curso. No cambia el flujo válido de MinIO/ClamAV ni DB.
## P0-B2 — implementación y estabilización — 2026-10-20
- [Higiene de logs](P0-B2-log-hygiene/PLAN.md): runner local corregido, rotación y retención aisladas; arranque real pendiente de servicios externos.
- [Consolidación local](P0-B2-local-consolidation/PLAN.md): matriz de copias preservada; retiro de carpetas requiere autorización explícita.

## P0-D — consolidación física — 2026-10-20
- [Consolidación física](P0-D-consolidacion-fisica/PLAN.md): worktrees limpios retirados con Git, refs recuperadas y clones independientes trasladados a cuarentena reversible; el borrado definitivo sigue pendiente de aprobación.

## P0-E — consolidación funcional local — 2026-10-20
- [Consolidación funcional](P0-E-consolidacion-funcional/PLAN.md): checkouts oficiales y proveedores locales validados; la integración cross-repo permanece abierta por autoridad divergente y las tres SQL de paginación quedan preservadas sin integrar.

- [P0-B](P0-B-unificacion-repositorios/PLAN.md): remotos canónicos de organización, sincronización Git segura y auditoría diferencial multirrepositorio; cierre funcional bloqueado por Infra/gates externos no ejecutados.

## HU de coordinación y decanatura — paquetes 1 a 5 — 2026-10-25/26
- [HU081-HU083](HU081-HU082-HU083-plan-estudio-estado-semestres/CLOSURE.md): estado y semestres del plan de estudio. DONE (MV-007 PASS).
- [HU096-HU098](HU096-HU097-HU098-periodos-academicos/CLOSURE.md): períodos académicos solo por el Administrador. En `develop`; PENDIENTE de MV-008.
- [HU064/HU060/HU061](HU064-HU060-HU061-consultas-coordinador/CLOSURE.md): consultas del coordinador sobre su programa. En `develop`; PENDIENTE de MV-008.
- [HU104/HU105/HU109/HU119/HU145](HU104-HU105-HU109-HU119-HU145-lecturas-decano/CLOSURE.md): consultas del decano sobre su facultad. En `develop`; PENDIENTE de MV-008.
- [HU108 (planes y malla)](HU108-malla-plan-decano/CLOSURE.md): malla del plan para el decano. En `develop`; PENDIENTE de MV-008.
- [HU010/HU011 (consulta)](HU010-HU011-consulta-reclamos-estudiante/CLOSURE.md): "Mis Reclamos" del estudiante (`GET /api/v1/estudiante/reclamos`). En `develop`; PENDIENTE de MV-008.
- [HU051 (retiro)](HU051-retirar-estudiante-grupo/CLOSURE.md): el docente titular retira a un estudiante de su grupo con motivo y aviso. PR por integrar; PENDIENTE de MV-008.
- [HU006 (perfil propio)](HU006-perfil-usuario/CLOSURE.md): `GET /api/v1/usuarios/perfil` con datos personales de la DB y vínculos por rol; sección "Expediente y vínculos" en "Mi perfil". El PUT sigue en 501. PR hacia `develop`; PENDIENTE de MV-008.
- [HU094/HU095 (directorio docente del coordinador)](HU094-HU095-directorio-docentes-coordinador/CLOSURE.md): ficha del docente con historial de grupos y resumen de carga; contadores de activos, inactivos y por tipo de vinculación con filtro. PR #51 hacia `develop`; PENDIENTE de MV-008.
- [HU008 (oferta de grupos del estudiante)](HU008-oferta-grupos-estudiante/CLOSURE.md): especificas de sus programas y transversales de su institución con cupos (CULM-001 A: sin "Solicitar ingreso"); regla: solo una ESP inscribe en el programa. Commits locales; PENDIENTE de MV-008.
- HU053/HU054/HU055 (solicitudes de ingreso): **RETIRADAS en CULM-001 A** (HU descartadas, decision del responsable 2026-11-06); el work item se elimino.
- [HU018/HU019 (plan de estudios y horas de cada materia del estudiante)](HU018-HU019-plan-horas-estudiante/PLAN.md): `GET /api/v1/estudiante/plan-estudio` (estructura curricular por semestres de los planes activos del estudiante) y `horasProgramadas` en `GET /api/v1/estudiante/materias` para la barra de horas. Sin subir; PENDIENTE de aprovisionar el PDP con 1 ruta.
- [PC (tomas de asistencia como puntos de control)](PC-puntos-control-tomas/PLAN.md): minutos por tramos entre tomas, resumen por estudiante (`GET /sesiones/{id}/tomas/resumen`), reclamo por toma (`tomaId`) y resolución con `resultado`. Aditivo, sin subir; PENDIENTE de aprovisionar el PDP con 1 ruta.
- [HU177 (recuperar contraseña): retiro del flujo propio](HU177-recuperar-contrasena/PLAN.md): recuperar la contraseña es del servicio de seguridad de terceros (decisión de John, 2026-11-11). Se revierte el flujo propio; HU177 queda pendiente de terceros.
- [CERT-CULM001 (correcciones de la certificación de CULM-001)](CERT-CULM001-CORRECCIONES/PLAN.md): motor de alertas (HU026C), carga CSV de docentes (HU171), estado con varias tomas (`PARCIAL`) y marcadores `{}` del catálogo de mensajes. Sin subir.
- [HU112/HU128/HU143/HU157 (consultas del decano y del administrador)](HU112-HU128-HU143-HU157-consultas-transversales/PLAN.md): tabla de programas y créditos, docentes de la facultad por programa, búsqueda de asignaturas (decano: su facultad; administrador: su institución) y ficha unificada del estudiante con historial. En `develop` (BD #79, backend #77, frontend #36, Infra #9; CI remoto en verde); PENDIENTE de reaprovisionar el PDP con 7 rutas y de MV-012.

## FASE 2A — 2026-11-14

- [Arranque controlado, altas individuales e IDENTITY_DRIFT](FASE-2A-altas-identity-drift/PLAN.md): autorización explícita del usuario para validación funcional en navegador integrado y corrección de defectos propios del Backend demostrados. No autoriza cambios en Frontend, DB/SP ni providers externos; el arranque espera preflight seguro.

## SES-GEN-01 — 2026-11-19

- [Calendario de sesiones del semestre al definir el grupo](SES-GEN-01-calendario-semestre-grupo/PLAN.md): el coordinador define días/horas del grupo y el sistema calcula las sesiones y el total de horas del semestre con todas las validaciones. `CONTRACT_ANALYSIS` READY; la implementación fue autorizada explícitamente y ejecutada según el PLAN (2026-11-19). El PR Backend está en revisión y validación; no se ha cerrado el work item. Ver contrato implementado ([CONTRACT](SES-GEN-01-calendario-semestre-grupo/CONTRACT.md)), evidencia de análisis ([CONTRACT_PROPOSAL](SES-GEN-01-calendario-semestre-grupo/CONTRACT_PROPOSAL.md)) y el [handoff DB](SES-GEN-01-calendario-semestre-grupo/HANDOFF_DB.md).

## FASE 2B — 2026-11-15

- [Certificación integral de sesiones, tomas, asistencia, matrícula y reclamos](FASE-2B-certificacion-integral/PLAN.md): recorrido manual completo en navegador integrado con login real de los 5 roles (ADMINISTRADOR, DECANO, COORDINADOR, DOCENTE, ESTUDIANTE). 15 hallazgos documentados en VALIDATION.md (1 P1 crítico que bloquea el flujo de decisión por inasistencia del docente, varios P1/P2 por un patrón sistémico de errores de backend no mostrados en el frontend, y KPIs de dashboard desincronizados de sus propias pantallas en 3 roles). Escrituras y cambios de comportamiento siguen NOT_READY por falta de fixture seguro y conflictos contractuales documentados.

## REDIS-001 — 2026-11-25

- [Caché de consultas y tiempo real entre réplicas](REDIS-001-cache-y-tiempo-real/PLAN.md): Redis opcional ([ADR-007](../adr/ADR-007-redis-cache-y-relevo-realtime.md)). Caché cache-aside del portal, indicadores y catálogos (`local` por defecto, `redis` o `none`), límite del QR compartido y relevo SSE entre réplicas (`redis-sse`, mitiga TD-003). Análisis por módulo en [cache-y-tiempo-real.md](../architecture/cache-y-tiempo-real.md). Pedido y aprobado por John.

## UTC-ZONA-001 — 2026-12-06

- [Hora local y zona IANA de las sesiones futuras](UTC-ZONA-001-sesiones-futuras/PLAN.md): job diario que guarda la hora local y la zona de cada sesión futura y recalcula su instante UTC si cambian las reglas de la zona (pedido del asesor; aprobado por John). Sin cambios de contrato HTTP.

## PAG-SERVIDOR lote 1 — 2026-12-06

- [Mis grupos del docente y Mis materias del estudiante paginados en el servidor](PAG-SERVIDOR-lote1/PLAN.md): `GET /docente/grupos` y `GET /estudiante/materias/paginadas` buscan, filtran y paginan en la BD (migración 108); las listas completas no cambian. Decisión de John (todas las tablas en el servidor, por lotes).

## PAG-SERVIDOR lote 2 — 2026-12-07

- [Inscritos del grupo (coordinador) y padrón del modal de información del grupo paginados en el servidor](PAG-SERVIDOR-lote2/PLAN.md): `GET /coordinador/grupos/{grupoId}/estudiantes` reutiliza el caso de uso y el SP del padrón paginado del docente; sin cambios de BD.

## PAG-SERVIDOR lote 3 — 2026-12-07

- [Facultades, decanos y áreas paginados en el servidor](PAG-SERVIDOR-lote3/PLAN.md): `GET /admin/facultades/paginadas`, `GET /admin/decanos/paginados` y `GET /admin/areas/paginadas` buscan, filtran por estado y paginan en la BD (migración 109); las listas completas no cambian.

## PAG-SERVIDOR lote 4 — 2026-12-07

- [Periodos, historial de cierre masivo y festivos paginados en el servidor](PAG-SERVIDOR-lote4/PLAN.md): `GET /coordinador/periodos-academicos/paginados` y `GET /admin/cierre-masivo/historial/paginado` paginan en la BD (migración 110) y `GET /admin/festivos` acepta `pagina`/`tamano`; las listas completas no cambian.

## PAG-SERVIDOR lote 5 — 2026-12-07

- [Comparativas de indicadores paginadas en el servidor](PAG-SERVIDOR-lote5/PLAN.md): `GET /decano/comparativa-programas/paginada` y `GET /admin/comparativa-facultades/paginada` cortan la página sobre la comparativa cacheada (el SP es un agregado sin paginar por diseño); sin cambios de BD. Sesiones del grupo e inicio del decano usan rutas que ya paginaban.

## PAG-SERVIDOR lote 6 — 2026-12-07

- [Toma de asistencia, resumen y detalle de la sesión paginados en el servidor](PAG-SERVIDOR-lote6/PLAN.md): `GET /tomas/{id}/asistencias/filtradas` (filtro por estado, búsqueda y conteos en la BD), `POST /tomas/{id}/asistencias/masivas` (marcar presentes o faltantes en la BD), `GET /sesiones/{id}/tomas/resumen/paginado` y `GET /sesiones/{id}/registros/paginados` (migración 111); las rutas anteriores no cambian.
