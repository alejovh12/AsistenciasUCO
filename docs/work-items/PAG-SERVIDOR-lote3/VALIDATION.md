# PAG-SERVIDOR lote 3: validación

| Prueba | Qué comprueba |
| --- | --- |
| `ListadosAdminPaginadosTest` | filtros normalizados a la base, página por defecto, ítem igual a la lista completa, página vacía, usuario obligatorio |
| `AdminListadosPaginadosControllerTest` | sobre `ApiPageResponse` de las tres rutas, valores por defecto, 400 `PAG_001`, búsqueda larga y estado inválido, 403 |
| `PaginacionServidorLote3JpaRepositoryTest` | parámetros del EXEC, mapeo de 11, 14 y 5 columnas, columnas inesperadas, SEC_001 → 403 y PAG_001 → 400 |
| `SqlStoredProcedureContractIT` | firma de los tres SP nuevos contra la BD de la rama (migración 109) |
| `AccessCatalogConsistencyTest` | las tres rutas están en el catálogo y en la matriz HTTP |
| BD (`test/test_pag_servidor_lote3.sql`) | paridad con las vistas, búsqueda sin tildes, estado, página y total, rechazos y permisos |


Resultado local (2026-12-07): `mvn verify -DskipITs` verde (6697 pruebas, JaCoCo líneas 96.11 %, ramas 87.49 %). Suite BD de la rama con la migración 109: ver PR de BD.
