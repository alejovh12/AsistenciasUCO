# DEUDA-002 C (TD-130, backend): pruebas en rojo

Estado: ROJO por compilacion. Las pruebas usan tipos que aun no existen (`SoporteHuerfanoBorradoPort`, `SpSoporteHuerfanoPendienteBorradoEntity`,
el constructor de cuatro argumentos del caso de uso, el `Resultado` de seis valores y el bean de cuatro argumentos), por lo que `mvnw test-compile` falla.

| Archivo | Cubre |
| --- | --- |
| `DepurarSoportesBorradorReintentoBorradoTest` | pasada: borrador depurado registra el borrado; reintento de huerfanos pendientes; objeto inexistente cuenta como borrado; fallos por elemento no detienen la pasada; sin repetir en la misma pasada; maximo; compatibilidad de 3 argumentos |
| `SoporteHuerfanoBorradoJpaTest` | adaptador JPA de los dos SP nuevos (parametros, mapeo UTC, rechazo, fallo tecnico) |
| `DepuracionSoportesBorradorReintentoWiringTest` | composicion con el puerto nuevo y maximo acotado |
| `SqlStoredProcedureContractIT` (dos entradas nuevas) | firma real de los dos SP contra SQL Server |

Hashes: `TESTS_FROZEN.sha256`. Las pruebas de DEUDA-001 P3 no se tocaron.
