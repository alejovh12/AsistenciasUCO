# VALIDATION — UTC-ZONA-001

| Prueba | Resultado (2026-12-06, local) |
|---|---|
| `RecalcularSesionesFuturasZonaUseCaseImplTest` (2) | PASS |
| `RecalculoSesionesFuturasZonaSchedulerTest` (4) | PASS |
| `SesionHorarioLocalJpaRepositoryTest` (4) | PASS |
| `SesionHorarioLocalWiringConfigurationTest` (1) | PASS |
| `JpaRepositoryBeanUniquenessTest` (79 repositorios) | PASS |
| `codigos_dbcode_bd.txt` regenerado desde la rama de BD | sin cambios (el SP reutiliza `GEN_001` y `SYS_001`) |
| `SqlStoredProcedureContractIT` (`usp_recalcular_sesiones_futuras_zona`) | queda para CI de integración (usa la rama homónima de BD) |
| BD: `test_usp_recalcular_sesiones_futuras_zona.sql` (UTCZ_S01..S09) | PASS (ver repo de BD) |
