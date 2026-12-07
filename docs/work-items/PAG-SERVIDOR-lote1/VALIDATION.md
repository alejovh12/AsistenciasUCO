# PAG-SERVIDOR lote 1: validación

| Prueba | Qué comprueba |
| --- | --- |
| `ConsultarGruposDocentePaginadosTest` | filtros a la base, código y total en la página, 403 sin docente, criterios normalizados |
| `ConsultarMateriasEstudiantePaginadasTest` | código, docente, indicadores y horas en la página; 403 sin estudiante; página vacía sin consultar indicadores |
| `DocenteGruposPaginadosControllerTest`, `EstudianteMateriasPaginadasControllerTest` | sobre `ApiPageResponse`, valores por defecto, 400 `PAG_001` y búsqueda larga, 403 |
| `PaginacionServidorLote1JpaRepositoryTest` | parámetros del EXEC, mapeo de 16 y 11 columnas, columnas inesperadas, traducción SEC_001 → 403 y PAG_001 → 400 |
| `SqlStoredProcedureContractIT` | firma de los dos SP nuevos contra la BD de la rama (migración 108) |
| BD (`test/test_pag_servidor_lote1.sql`) | paridad con las listas completas, página y total, búsqueda sin tildes, nivel formativo, grupo por id, rechazos y permisos |

Resultado local (2026-12-06): `mvn verify -DskipITs` verde, 6713 pruebas (0 fallos), compuerta JaCoCo superada. Los IT (contrato de SP contra la BD de la rama) corren en CI.
