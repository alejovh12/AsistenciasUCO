# PAG-SERVIDOR lote 2: validación

| Prueba | Qué comprueba |
| --- | --- |
| `ConsultarPadronGrupoFeatureTest` | coordinador con el grupo en su programa recibe la página; coordinador sin el grupo recibe 403 y no se consulta SQL; casos previos del docente |
| `DocentePadronGrupoControllerTest` | la ruta del coordinador usa la misma consulta paginada que la del docente |
| `AccessCatalogConsistencyTest` | la ruta nueva está en el catálogo y en la matriz HTTP |

Resultado local (2026-12-07): `mvn verify -DskipITs` verde, 6716 pruebas (0 fallos), compuerta JaCoCo superada.
