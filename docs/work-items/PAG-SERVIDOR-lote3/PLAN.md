# PAG-SERVIDOR lote 3: facultades, decanos y áreas paginados en el servidor

**Fecha:** 2026-12-07. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, en lotes por rama y PR; "arranca los lotes necesarios").
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto), filas 1, 2, 3 y 21.
**BD:** rama `feat/pag-servidor-lote3` de `gestion-asistencia-db`, migración 109 (`usp_consultar_facultades_resumen_paginado`,
`usp_consultar_decanos_paginado`, `usp_consultar_areas_paginado`; contrato en `docs/work-items/PAG-SERVIDOR/CONTRACT.md` de ese repositorio).
**Rama:** parte de `feat/pag-servidor-lote2` (se fusiona después de ella).

## Problema

`GET /admin/facultades`, `GET /admin/decanos` y `GET /admin/areas` devuelven la lista completa; las pantallas Admin › Facultades,
Admin › Decanos, el inicio del administrador y la pestaña Áreas buscaban, filtraban por estado y paginaban en el navegador.

## Cambio

| Endpoint nuevo | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/admin/facultades/paginadas` | ADMINISTRADOR | `busqueda` (≤ 100, sin tildes: facultad o decano), `estaActiva`, `pagina`, `tamano` | `ApiPageResponse<FacultadDTO>` |
| `GET /api/v1/admin/decanos/paginados` | ADMINISTRADOR | `busqueda` (≤ 100, sin tildes: nombres, facultad o documento), `estaActivo`, `pagina`, `tamano` | `ApiPageResponse<DecanoDTO>` |
| `GET /api/v1/admin/areas/paginadas` | ADMINISTRADOR, DECANO, COORDINADOR | `busqueda` (≤ 100, sin tildes: código o nombre), `pagina`, `tamano` | `ApiPageResponse<AreaDTO>` |

- Mismo item que las listas completas, que no cambian (las usan selectores, validaciones y el caché del portal).
- `pagina < 1` o `tamano` fuera de 1..100: 400 `PAG_001`. Perfil equivocado: 403 (PDP y el SP, `SEC_001`).
- Un solo controlador (`AdminListadosPaginadosController`) y un helper de lectura paginada (`PaginaNativaSp`) para no duplicar código;
  los casos de uso reutilizan los mappers de las listas completas y comparten `CriteriosPaginaAdmin`.
- Catálogo de acceso: tres rutas nuevas. Hay que reaprovisionar el PDP local (`provision_asistencias.py`, sin `--prune`).
