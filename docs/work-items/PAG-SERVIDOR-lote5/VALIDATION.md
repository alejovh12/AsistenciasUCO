# PAG-SERVIDOR lote 5: validación

| Prueba | Qué comprueba |
| --- | --- |
| `ComparativasPaginadasLote5ControllerTest` | página pedida con el mismo orden y el total, última página incompleta, página fuera de rango vacía, valores por defecto, comparativa nula, 400 `PAG_001` sin consultar |
| `CleanArchitectureRulesTest` | el interactor nuevo vive en `primaryports.interactor` y el DTO de página en `application.features.common.dto` |
| `AccessCatalogConsistencyTest` | las dos rutas están en el catálogo, en la matriz HTTP y cubiertas por `SecurityConfig` |

Resultado local (2026-12-07): `mvn verify -DskipITs` verde, 6773 pruebas, JaCoCo 96.1 % de líneas y 87.5 % de ramas; matriz HU regenerada.
Sin cambios en la BD: el lote reutiliza los SP de comparativa (cacheados) y pagina en memoria.
