# PAG-SERVIDOR lote 4: validación

| Prueba | Qué comprueba |
| --- | --- |
| `ListadosPaginadosLote4Test` | criterios normalizados (búsqueda y estado), página por defecto, mismo item que las listas completas, usuario obligatorio |
| `ListadosPaginadosLote4ControllerTest` | página, total y `totalPaginas`; 400 por página, tamaño o búsqueda inválidos sin consultar; 403 sin perfil |
| `AdminFestivoControllerTest`, `FestivosUseCasesTest` | festivos con `pagina`/`tamano` piden solo esa página y conservan el total del año; 400 sin consultar |
| `PaginacionServidorLote4JpaRepositoryTest` | parámetros del EXEC, mapeo de 10 y 7 columnas, metadato del cierre como la lista completa, columnas inesperadas, SEC_001 → 403 |
| `SqlStoredProcedureContractIT` | firma de los dos SP nuevos contra la BD de la rama (migración 110) |
| `AccessCatalogConsistencyTest` | las dos rutas están en el catálogo, en la matriz HTTP y en `SecurityConfig` |
| BD (`test/test_pag_servidor_lote4.sql`) | paridad con las vistas, orden, búsqueda, estado, página y total, historial en transacción revertida, rechazos y permisos |

Resultado local (2026-12-07): `mvn verify -DskipITs` verde, 6768 pruebas, JaCoCo 96.1 % de líneas y 87.5 % de ramas; matriz HU regenerada.
Las pruebas de integración (`*IT`) corren en el CI con la BD de la rama `feat/pag-servidor-lote4`.
