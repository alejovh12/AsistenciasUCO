# PAG-SERVIDOR lote 5: comparativas de indicadores, sesiones e inicio del decano paginados en el servidor

**Fecha:** 2026-12-07. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, en lotes por rama y PR; "arranca los lotes necesarios").
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto): comparativa de programas
(decano), comparativa de facultades (administrador), sesiones del grupo (decano) e inicio del decano.
**BD:** sin cambios. **Rama:** parte de `feat/pag-servidor-lote4` (se fusiona después de ella).

## Problema

`GET /decano/comparativa-programas` y `GET /admin/comparativa-facultades` devuelven la comparativa completa y las tablas la
paginaban en el navegador. Las sesiones del grupo (decano) se pedían recorriendo todas las páginas de `GET /decano/sesiones`, y el
inicio del decano pedía 100 coordinadores para separar en el navegador los que tienen programa.

## Cambio

| Endpoint | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/decano/comparativa-programas/paginada` (nuevo) | DECANO | `idPeriodoAcademico`, `pagina`, `tamano` | `ApiPageResponse<ComparativaProgramaDTO>`, mismo orden que la completa (mayor ausentismo primero) |
| `GET /api/v1/admin/comparativa-facultades/paginada` (nuevo) | ADMINISTRADOR | `idPeriodoAcademico`, `pagina`, `tamano` | `ApiPageResponse<ComparativaFacultadDTO>`, mismo orden que la completa |

- Las comparativas son agregados acotados (una fila por programa de la facultad o por facultad de la institución) que calculan
  SP congelados de KPIs, marcados `READ_QUERY_RESULTSET sin paginar` por diseño (D6) y cacheados por actor y período
  (`ConsultasCacheadasPostProcessor`). Por eso la página se corta en el backend (`PaginaEnMemoriaDTO.de`) sobre el puerto de la
  comparativa completa ya decorado con la caché: cambiar de página no recalcula los KPIs ni toca el SP. Ámbito y reglas son los
  mismos que la comparativa completa.
- Las comparativas completas no cambian: la del decano sigue alimentando el selector de programas del aforo.
- `pagina < 1` o `tamano` fuera de 1..100: 400 `PAG_001`.
- Sesiones del grupo (decano) e inicio del decano: solo cambia el frontend; usan `GET /decano/sesiones?idGrupo&pagina&tamano` y
  `GET /decano/coordinadores?sinPrograma=false|true`, que ya paginaban y filtraban en la BD.
- Catálogo de acceso: dos rutas nuevas. Hay que reaprovisionar el PDP local (`provision_asistencias.py`, sin `--prune`).
