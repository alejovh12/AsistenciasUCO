# PAG-SERVIDOR lote 2: inscritos del grupo (coordinador) y padrón del modal de información del grupo

**Fecha:** 2026-12-07. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, en lotes por rama y PR; "arranca los lotes necesarios").
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto).
**BD:** sin cambios. Se reutiliza `usp_consultar_estudiantes_grupo_ambito_paginado`, que ya valida el ámbito (docente titular o administrador: todo el grupo; coordinador: solo sus programas; otro: `SEC_002` → 403).

## Problema

- El coordinador ve los inscritos de un grupo (Materias del programa → Inscritos) con `GET /grupos/{id}/estudiantes`, que devuelve el padrón completo; el navegador paginaba con `paginarEnCliente`.
- El modal "Información del grupo" de la toma de asistencia (docente) cargaba el padrón completo y paginaba en el navegador.

## Cambio

| Endpoint | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/coordinador/grupos/{grupoId}/estudiantes` (nuevo) | COORDINADOR | `pagina`, `tamano`, `busqueda` (opcional) | `ApiPageResponse<EstudianteGrupoDTO>` |
| `GET /api/v1/docente/grupos/{grupoId}/estudiantes` (sin cambios) | DOCENTE | igual | igual |

- Las dos rutas las atiende `DocentePadronGrupoController` con el mismo caso de uso `ConsultarPadronGrupo` (sin duplicar código).
- `ConsultarPadronGrupoUseCaseImpl` permite al docente titular del grupo o al coordinador cuyo programa tiene el grupo (`canCoordinadorAccessGrupo`); a cualquier otro, 403 `ACC_APP_001` sin consultar SQL. El SP vuelve a validar el ámbito.
- Catálogo de acceso: una ruta nueva (COORDINADOR). Hay que reaprovisionar el PDP local (`provision_asistencias.py`, sin `--prune`).
- El frontend usa la página del docente para el modal de información del grupo y la ruta nueva del coordinador para Inscritos.

## Fuera de este lote

La lista de la toma de asistencia (#15) y el resumen de tomas (#16) van en el lote 6, según la decisión pendiente de John.
