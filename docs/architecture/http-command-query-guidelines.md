---
status: active
type: normative
scope: backend
owner: backend-team
last-reviewed: 2026-09-24
---

# Guía HTTP Command / Query

La norma única es [API_DESIGN_RULES](../../../AsistenciasUCO-Infra/docs/governance/API_DESIGN_RULES.md). LB-001C.1 resolvió
CF-001: la API usa `PRAGMATIC_RESOURCE_PLUS_BUSINESS_COMMAND`; no aplica una regla simplista
`COMMAND→POST` a toda mutación ni normaliza endpoints existentes automáticamente.

AsistenciasUCO modela las operaciones HTTP segun su intencion de negocio:

- QUERY: usa `GET`, no modifica estado y recibe datos por `PathVariable` o `RequestParam`.
- BUSINESS COMMAND: usa `POST` y un verbo de dominio cuando representa una acción/transición.
- PARTIAL UPDATE: usa `PATCH` cuando modifica parcialmente una representación.
- PUT/DELETE nuevos: restringidos por defecto y sujetos a `METHOD_EXCEPTION`.

PUT, PATCH y DELETE no están obsoletos. Los PUT/DELETE existentes se inventarían y clasifican;
una migración exige análisis de compatibilidad. El PUT de sesión del Golden Path es
`MIGRATION_CANDIDATE` y permanece AS-IS en LB-001C.1.

Rutas canonicas de consulta:

- `GET /api/v1/sesiones/{sesionId}`
- `GET /api/v1/grupos/{grupoId}/asistencias`

Los POST de consulta anteriores se conservan temporalmente por compatibilidad. Se eliminaran cuando el frontend consuma las rutas GET canonicas.

CORS permite GET, POST, PUT, PATCH, DELETE y OPTIONS; evidencia: `SecurityConfig.corsConfigurationSource`. La API vigente incluye esos métodos.

Los parametros booleanos HTTP utilizan representacion estricta exacta `true`/`false`.

## Paginación (estándar y deuda, 2026-12-10)

**Estándar:** los listados paginados reciben los parámetros de consulta `pagina` (base 1) y `tamano`, y responden
`ApiPageResponse<T>` (`exitoso`, `elementos`, `numeroPagina`, `tamanoPagina`, `totalElementos`, `totalPaginas`). Las rutas
nuevas lo cumplen; la paginación se resuelve en el servidor (SP `*_paginado` o vista `uv_*`), no en el cliente. Los códigos
internos de paginación (`PAG_001`) se publican como `VALIDATION_ERROR`.

**Rutas que no cumplen (deuda; no se migran en esta ronda):**

| Ruta | Controller | Incumplimiento |
|---|---|---|
| `GET /api/v1/estudiantes` | `EstudianteController` | Recibe `page` (base 0) y `size`, y responde `EstudiantePaginaDTO` en lugar de `ApiPageResponse` |
| `GET /api/v1/estudiante/faltas-reclamables` | `EstudianteFaltasReclamablesController` | Acepta `numeroPagina`/`tamanoPagina` además de `pagina`/`tamano` (alias heredados) |

El resto de controllers paginados usa `pagina`/`tamano`. Al migrar una ruta incumplidora hay que alinear contrato, frontend y
pruebas en el mismo cambio; el registro de la deuda vive en `AsistenciasUCO-Infra/docs/baseline/TECHNICAL_DEBT.md`.
