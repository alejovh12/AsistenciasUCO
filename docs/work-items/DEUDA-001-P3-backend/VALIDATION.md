# DEUDA-001 P3 (Backend) - Validacion fase 04 GREEN

Fecha: 2026-12-05. Rama `fix/deuda-001-p3-backend`.

## Compuertas
1. `mvnw clean verify` (unitarias + ArchUnit + JaCoCo): BUILD SUCCESS. 5574 pruebas, 0 fallos, 0 errores, 5 omitidas (`RedisRealIntegrationTest`,
   preexistentes y sin relacion). JaCoCo: LINE 96,61 %, BRANCH 87,72 % (minimos 80/70).
2. `it-deuda.ps1 ... -Sufijo p3 -Bangkok` (`clean verify -Pintegration`, BD desechable con el esquema de P1): BUILD SUCCESS. 376 IT, 0 fallos,
   0 errores, 0 omitidas. Incluye `CierreMasivoRcn012IT` (TD-069), `SqlStoredProcedureContractIT` (SP de D-04) y las IT sin `assume*`.
   Las IT `@Tag("live")` quedan fuera del gate por el pom.
3. `sha256sum -c TESTS_FROZEN.sha256`: 13 de 13 archivos OK (ningun archivo congelado modificado).
- Hash del contrato `BACKEND_GOLDEN_PATH_CONTRACT.md`: e11315aadabe7de8... (sin cambios, ya firmado en la fase 02).

## Notas
- La primera corrida de integracion mostro que, al convertir `assume*` en fallo, 9 casos de 4 IT no tenian datos en la BD del gate; se resolvio con
  `DatosAcademicosFixture` (fixture propio con limpieza), no relajando aserciones.
- El wiring de la depuracion de soportes va en `DepuracionSoportesBorradorWiringConfiguration`: `ArchivoUploadDownloadFlowIT` solo importa
  `ArchivoWiringConfiguration` y no tiene el puerto de depuracion.
- Sin rutas HTTP nuevas (no cambia access-catalog ni HTTP_AS_IS_MATRIX).
