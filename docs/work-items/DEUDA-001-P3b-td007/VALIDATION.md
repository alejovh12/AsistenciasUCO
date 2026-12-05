# TD-007 backend (DEUDA-001 P3b): validacion (fase 04 GREEN)

- `.\mvnw.cmd -B -ntp clean verify`: BUILD SUCCESS. 6114 pruebas, 0 fallos, 0 errores, 5 omitidas (preexistentes). ArchUnit y compuerta JaCoCo en verde.
- Cobertura del bundle (jacoco.csv): LINE 96,0 %, BRANCH 87,4 %.
- Pruebas congeladas (`TESTS_FROZEN.sha256`): `sha256sum -c` OK en los 3 archivos; ninguna editada.
- Perfil `-Pintegration` no ejecutado (lo hace el orquestador al combinar con P3).
- Suite dirigida (clasificador, traductores, DbTechnicalError, SoporteArchivoJpaRepositoryTest): 970 pruebas, 0 fallos.
- Pruebas no congeladas adaptadas y razones: ver DECISIONES.md (puntos 6 a 9).
