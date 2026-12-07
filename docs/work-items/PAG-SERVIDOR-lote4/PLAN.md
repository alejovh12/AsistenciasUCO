# PAG-SERVIDOR lote 4: periodos, historial de cierre masivo y festivos paginados en el servidor

**Fecha:** 2026-12-07. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, en lotes por rama y PR; "arranca los lotes necesarios").
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto), filas 4, 5, 6, 7 y 10.
**BD:** rama `feat/pag-servidor-lote4` de `gestion-asistencia-db`, migración 110 (`usp_consultar_periodos_academicos_consulta_paginado`,
`usp_consultar_historial_cierres_masivos_paginado`; contrato en `docs/work-items/PAG-SERVIDOR/CONTRACT.md` de ese repositorio).
**Rama:** parte de `feat/pag-servidor-lote3` (se fusiona después de ella).

## Problema

`GET /coordinador/periodos-academicos` y `GET /admin/cierre-masivo/historial` devuelven la lista completa, y `GET /admin/festivos`
devuelve el año completo; las pantallas de periodos (administrador, decano, coordinador), el historial de cierre masivo y la tabla de
festivos buscaban, ordenaban y paginaban en el navegador.

## Cambio

| Endpoint | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/coordinador/periodos-academicos/paginados` (nuevo) | ADMINISTRADOR, DECANO, COORDINADOR | `busqueda` (≤ 100, sin tildes: código o nombre), `estado` (PLANEACION, ACTIVO, CERRADO), `pagina`, `tamano` | `ApiPageResponse<PeriodoAcademicoDTO>`, la más reciente primero |
| `GET /api/v1/admin/cierre-masivo/historial/paginado` (nuevo) | ADMINISTRADOR | `pagina`, `tamano` | `ApiPageResponse<CierrePeriodoReporteDTO>`, el más reciente primero |
| `GET /api/v1/admin/festivos` (cambia) | ADMINISTRADOR | `pagina`, `tamano` opcionales | sin ellos, igual que antes; con ellos `festivos` trae solo esa página y `totalFestivos` el total del año |

- Las listas completas no cambian (las usan selectores y el caché del portal).
- `pagina < 1` o `tamano` fuera de 1..100: 400 `PAG_001`. Perfil equivocado: 403 (PDP y el SP, `SEC_001`).
- El historial ya no lee `AuditoriaEvento` con SQL propio en la versión paginada: lo hace el SP sobre `uv_auditoria_evento`, con el
  mismo filtro; el mapeo del metadato se comparte con la lista completa (`CierrePeriodoJpaRepository.aReporte`,
  `HistorialCierreRepositoryMapper`).
- Planes de estudio: `GET /coordinador/planes-estudio` ya paginaba; solo cambia el frontend.
- `SecurityConfig`: el ADMINISTRADOR también puede leer `/coordinador/periodos-academicos/paginados` (como la lista completa).
- Catálogo de acceso: dos rutas nuevas. Hay que reaprovisionar el PDP local (`provision_asistencias.py`, sin `--prune`).

## Fuera de este lote

Plantillas de correo (fila 23): las sirve el componente externo de notificaciones (de Sergio) y no son una tabla sino un selector de
unos pocos tipos fijos; se dejan como están.
