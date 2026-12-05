# TD-007 backend (DEUDA-001 P3b): validacion (fase 04 GREEN)

- `.\mvnw.cmd -B -ntp clean verify`: BUILD SUCCESS. 6114 pruebas, 0 fallos, 0 errores, 5 omitidas (preexistentes). ArchUnit y compuerta JaCoCo en verde.
- Cobertura del bundle (jacoco.csv): LINE 96,0 %, BRANCH 87,4 %.
- Pruebas congeladas (`TESTS_FROZEN.sha256`): `sha256sum -c` OK en los 3 archivos; ninguna editada.
- Perfil `-Pintegration` no ejecutado (lo hace el orquestador al combinar con P3).
- Suite dirigida (clasificador, traductores, DbTechnicalError, SoporteArchivoJpaRepositoryTest): 970 pruebas, 0 fallos.
- Pruebas no congeladas adaptadas y razones: ver DECISIONES.md (puntos 6 a 9).

## Despliegue y alcance (revision independiente)

- **El backend de P3b y la BD de P2 deben desplegarse juntos.** Sin el DBCODE al inicio de todo rechazo (P2) el backend ya no clasifica por texto: un backend nuevo con una BD vieja responde 500 `ERR_DB_UNCLASSIFIED` donde antes daba 409/400.
- Fuera de alcance (menores de la revision): 6 (regex del DBCODE mas estricta), 8 (`JpaQueryExecutor` de 3 argumentos) y 10 (textos de respaldo en el enum de infraestructura `DatabaseErrorCode`).
- Contrato Golden Path actualizado (nuevo sha256 en DECISIONES.md, punto 14).
