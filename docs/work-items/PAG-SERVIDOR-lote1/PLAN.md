# PAG-SERVIDOR lote 1: Mis grupos del docente y Mis materias del estudiante

**Fecha:** 2026-12-06. **Pedido:** equipo y asesor (todas las tablas paginan y filtran en el servidor). **Decisión:** John (D2, "paginar y filtrar en servidor todas las tablas", en lotes por rama y PR).
**Auditoría de origen:** `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto).
**BD:** rama `feat/pag-servidor-lote1` de `gestion-asistencia-db`, migración 108 (`usp_consultar_grupos_docente_paginado`, `usp_consultar_materias_estudiante_paginado`; contrato en `docs/work-items/PAG-SERVIDOR/CONTRACT.md` de ese repositorio).

## Problema

`GET /docente/asignaturas` y `GET /estudiante/materias` devuelven la lista completa y el navegador busca, filtra por nivel formativo y pagina
(`paginarEnCliente`). Con muchos grupos o materias la respuesta crece sin límite y el total mostrado depende del navegador.

## Cambio

| Endpoint nuevo | Rol | Parámetros | Respuesta |
| --- | --- | --- | --- |
| `GET /api/v1/docente/grupos` | DOCENTE | `busqueda` (≤ 100, sin tildes: asignatura, grupo y sus códigos), `idTipoPrograma`, `grupoId` (abrir un grupo propio desde un enlace), `pagina`, `tamano` | `ApiPageResponse<AsignaturaDocenteDTO>` |
| `GET /api/v1/estudiante/materias/paginadas` | ESTUDIANTE | `busqueda` (≤ 100, sin tildes: asignatura, código, grupo o docente), `pagina`, `tamano` | `ApiPageResponse<MateriaEstudianteDTO>` |

- Mismo contenido que las listas completas: el docente ve una fila por grupo con el programa alfabéticamente primero; el estudiante ve las mismas
  matrículas (inscrita; cancelada o retirada solo del periodo vigente) con los mismos indicadores y horas programadas (`IndicadoresMateriasEstudiante`,
  extraído del caso de uso existente y compartido por ambos).
- Aditivo: `AsignaturaDocenteDTO.codigoAsignatura`, `MateriaEstudianteDTO.codigoAsignatura` y `nombreDocente` (nulos en las listas completas).
- `pagina < 1` o `tamano` fuera de 1..100: 400 `PAG_001`. Sin docente o estudiante institucional: 403 (`ACC_APP_003` / `ACC_APP_004`), igual que las listas.
- Las listas completas (`/docente/asignaturas`, `/estudiante/materias`) no cambian: las usan selectores y el caché del portal. Las páginas nuevas no
  se guardan en caché (cada combinación de filtros es distinta y la base ya pagina).
- Catálogo de acceso (`infra/security-baseline/access-catalog.json`): dos rutas nuevas (DOCENTE, ESTUDIANTE). Hay que reaprovisionar el PDP local
  (`provision_asistencias.py`, sin `--prune`).

## Archivos principales

- Application: `features/docente/consultargrupospaginados`, `features/estudiante/consultarmateriaspaginadas`,
  `features/estudiante/consultarmaterias/usecase/impl/IndicadoresMateriasEstudiante`.
- Puertos: `AsignaturaDocenteQueryPort.consultarAsignaturasDocentePaginadas`, `MateriaEstudianteQueryPort.consultarMateriasEstudiantePaginadas`.
- Infraestructura: `AsignaturaDocenteJpaRepository`, `MateriaEstudianteJpaRepository` (EXEC de los SP), `DocenteGruposPaginadosController`,
  `EstudianteMateriasPaginadasController`, wiring de docente y estudiante.
