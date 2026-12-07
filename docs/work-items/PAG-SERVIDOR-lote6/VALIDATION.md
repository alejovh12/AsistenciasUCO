# PAG-SERVIDOR lote 6: validación

| Prueba | Qué comprueba |
| --- | --- |
| `TomaPaginadaLote6ControllerTest` | toma filtrada con página y `conteos`, página vacía que conserva los conteos, filtro inválido 400, acción masiva (respuesta y 400 sin `accion`), resumen paginado con `tomas[]` (estado nulo sin registro), detalle de la sesión con documento y 403 |
| `TomaPaginadaLote6UseCasesTest` | normalización de estado, búsqueda y acción; valores por defecto de la paginación; rechazos (estado desconocido, búsqueda larga, toma o sesión ajena) sin consultar; acción masiva que publica y evalúa alertas solo si cambió a alguien |
| `PaginacionServidorLote6JpaRepositoryTest` | parámetros de los cuatro EXEC, filas y conteos por nombre de columna, fila sin estudiante de la página vacía, cuatro columnas extra del comando, JSON de estados por toma, `SEC_002` → 403 |
| `TomaAsistenciaControllersTest`, `BeanValidationControllersTest` | los controladores existentes siguen respondiendo igual con los puertos nuevos |
| `CleanArchitectureRulesTest` | los casos de uso nuevos siguen la estructura `primaryports` / `usecase` / `usecase.impl` |
| `AccessCatalogConsistencyTest` | las cuatro rutas están en el catálogo, en la matriz HTTP y cubiertas por `SecurityConfig` |
| `SqlStoredProcedureContractIT` | firma de los cuatro SP nuevos contra la BD de la rama (migración 111) |
| BD (`test/test_pag_servidor_lote6.sql`) | conteos y filtros de la toma, página vacía, FALTANTES y PRESENTES (respeta la excusa, repetir no cambia), rechazos del comando, paridad del resumen con el SP anterior y JSON por toma, detalle con documento y último estado, rechazos de lectura y permisos |

Resultado local (2026-12-07): `mvn verify -DskipITs` verde, 6769 pruebas unitarias sin fallos, JaCoCo 96.1 % de líneas y 87.5 % de ramas; matriz HU regenerada. `SqlStoredProcedureContractIT` corre en CI contra la BD de la rama.
