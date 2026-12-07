# PAG-SERVIDOR lote 6: toma de asistencia, resumen y detalle de la sesión paginados en el servidor

**Fecha:** 2026-12-07. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, en lotes
por rama y PR) y, para la toma, "Sí, con filtros y acciones en servidor" (2026-12-07).
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md`: toma de asistencia, resumen de la sesión por
toma, detalle de la sesión del docente y decisiones del grupo.
**BD:** migración 111 (`feat/pag-servidor-lote6` del repositorio de BD). **Rama:** parte de `feat/pag-servidor-lote5`.

## Problema

- La toma pedía TODAS las páginas de `GET /tomas/{id}/asistencias` y de `GET /tomas/{id}/faltantes` y filtraba, buscaba y contaba
  en el navegador; "Marcar todos presentes" y "Marcar faltantes" recorrían la lista completa en el navegador.
- El resumen de la sesión pedía todas las páginas de cada toma para armar la matriz estudiante × toma.
- El detalle de la sesión unía el padrón completo del grupo con todas sus asistencias y paginaba en el navegador.

## Cambio

| Endpoint | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/tomas/{tomaId}/asistencias/filtradas` (nuevo) | DOCENTE titular | `estado` (TODOS, AN, SJC, EX, SIN, POR_VALIDAR), `busqueda`, `pagina`, `tamano` | Forma de `ApiPageResponse` + `conteos` (totalEstudiantes, totalPresentes, totalAusentes, totalExcusas, totalSinRegistro, totalMarcadosAlCerrar) de toda la toma; cada fila agrega `esFaltante` y `fueMarcadoAlCerrar` |
| `POST /api/v1/tomas/{tomaId}/asistencias/masivas` (nuevo) | DOCENTE titular | `{"accion":"PRESENTES"\|"FALTANTES"}` | `ApiDataResponse<{idToma, idSesion, totalRegistros}>` |
| `GET /api/v1/sesiones/{sesionId}/tomas/resumen/paginado` (nuevo) | DOCENTE titular | `busqueda`, `pagina`, `tamano` | `ApiPageResponse` del item de `/tomas/resumen` + `tomas[]` (`tomaId`, `estado`) |
| `GET /api/v1/sesiones/{sesionId}/registros/paginados` (nuevo) | DOCENTE titular | `busqueda` (nombre o documento), `pagina`, `tamano` | `ApiPageResponse<{estudianteId, documento, nombreCompleto, estado}>` |

- Acciones masivas: `PRESENTES` marca AN a quien no tiene AN ni EX (las excusas se respetan); `FALTANTES` marca SJC a quien no tiene
  registro. El SP elige a los estudiantes con la toma bloqueada y aplica las mismas reglas que el lote (`usp_registrar_asistencias_toma`):
  titularidad, ventana de la sesión al escribir y al confirmar, registro manual del docente. Si cambió a alguien se publica
  `ASISTENCIAS_TOMA_ACTUALIZADAS` y se evalúan las alertas del grupo, como el lote.
- Conteos: los calcula la BD sobre toda la toma; si la página filtrada no trae filas, el SP devuelve una fila sin estudiante que solo
  lleva los conteos (el adaptador la omite de `elementos`).
- Estado o acción inválidos y búsqueda de más de 100 caracteres: 400 en Application (el SP repite la validación); página o tamaño
  inválidos: 400 `PAG_001`.
- Las rutas anteriores (`/asistencias`, `/faltantes`, `/tomas/resumen`, `/grupos/{id}/asistencias`) no cambian.
- Catálogo de acceso: cuatro rutas nuevas y dos reglas nuevas en `SecurityConfig` (las de `/tomas/**` ya estaban cubiertas). Hay que
  reaprovisionar el PDP local (`provision_asistencias.py`, sin `--prune`).
