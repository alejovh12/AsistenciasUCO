# Decisiones del orquestador, TD-007 backend (2026-12-05)

1. **DBCODE no al inicio: se retira el criterio.** Razón: la BD de P2 garantiza un único `DBCODE=` al inicio del mensaje técnico (pruebas de BD `DEUDA001_P2_TD007_*` y `AUD_I1_01/02`); el patrón anclado con `^` es más estricto. Las pruebas exigen ahora que `"prefijo DBCODE=SES_001|detalle"` NO se reconozca (coherente con `DbTechnicalErrorTest`, que no se toca).
2. **GEN_001 sin `operation` => recurso no encontrado (`CommonErrorCode.RESOURCE_NOT_FOUND`, 404); VAL_007 sin `operation` => `CommonErrorCode.VALIDATION_ERROR` (400).** Razón: son códigos genéricos de existencia y de validación; el comportamiento por operación existente se conserva.
3. **SYS_001:** el implementador elige el nombre del código del enum; las pruebas solo exigen técnico y distinto de `ERR_DB_UNCLASSIFIED`.
4. **Divergencias catálogo/clasificador (CORR_001, KPI_002, FES_003, FES_009, AQR_006):** se conserva la clasificación vigente. Razón: alinearlas queda fuera del alcance de TD-007 (pendiente fuera de alcance).
5. **Tabla de errores nativos** (2627/2601 y 547 => 409, 1205 => 503, 9820 => técnico, 8152 => 400): aprobada.
