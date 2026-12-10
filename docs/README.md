---
status: active
type: active
scope: backend
owner: backend-team
last-reviewed: 2026-12-10
---

# Mapa del conocimiento del backend

Entrada operativa: [AGENTS](../AGENTS.md). **NORMATIVE** significa regla activa; AS-IS es evidencia del comportamiento actual; histórico no rige tareas nuevas. Precedencia en [SOURCE_OF_TRUTH](../../AsistenciasUCO-Infra/docs/governance/SOURCE_OF_TRUTH.md). Las copias de gobernanza que tenía este repositorio (API_DESIGN_RULES, DEFINITION_OF_READY, SOURCE_OF_TRUTH, LINEA_BASE) se archivaron en [archive](archive/README.md): la fuente única está en `AsistenciasUCO-Infra/docs/`.

## Governance

- **NORMATIVE:** [fuentes de verdad](../../AsistenciasUCO-Infra/docs/governance/SOURCE_OF_TRUTH.md), [reglas de diseño API](../../AsistenciasUCO-Infra/docs/governance/API_DESIGN_RULES.md), [Definition of Ready](../../AsistenciasUCO-Infra/docs/governance/DEFINITION_OF_READY.md), [política documental](governance/DOCUMENTATION_POLICY.md), [higiene del repositorio](governance/REPOSITORY_HYGIENE.md).
- Contexto metodológico: [adaptación de Arquisoft](governance/REFERENCE_ADAPTATION.md).

## Baseline

- **NORMATIVE:** [LINEA_BASE](../../AsistenciasUCO-Infra/docs/baseline/LINEA_BASE.md), [Golden Path](baseline/GOLDEN_PATH_ASISTENCIA.md), [Definition of Done única](baseline/DEFINITION_OF_DONE.md).
- Ledgers: [validación manual](baseline/MANUAL_VALIDATION_LEDGER.md). La deuda técnica vigente es única y vive en [Infra](../../AsistenciasUCO-Infra/docs/baseline/TECHNICAL_DEBT.md); [esta copia](baseline/TECHNICAL_DEBT.md) es histórica.

## Architecture

- **NORMATIVE:** [vista de paquetes](architecture/backend-package-structure.md), [estructura detallada](architecture/infrastructure-structure.md), [Composition Root](architecture/adapter-composition-standard.md), [servicios externos](architecture/external-services.md).
- **NORMATIVE:** [entrada/JSON estricto](architecture/input-validation.md), [respuestas de éxito](architecture/http-success-responses.md), [guía command/query](architecture/http-command-query-guidelines.md) (CF-001 explícito).

## Contracts

- **NORMATIVE:** [OpenAPI](contracts/OPENAPI_STANDARD.md), [eventos realtime](contracts/REALTIME_EVENT_STANDARD.md).
- AS-IS general: [matriz HTTP](contracts/HTTP_AS_IS_MATRIX.md). Contrato aprobado del Golden Path:
  [OpenAPI 3.1.2](contracts/openapi/openapi-golden-path.yaml) y
  [SHA-256](contracts/openapi/openapi-golden-path.sha256).

## Persistence

- **NORMATIVE VIGENTE:** persistencia solo con Spring Data JPA ([JPA-only / ADR-003](adr/ADR-003-jpa-only-persistence.md), [arquitectura JPA / ADR-004](adr/ADR-004-jpa-repository-architecture.md)); ya no queda JDBC en `src/main`. [JDBC → JPA incremental](persistence/JDBC_TO_JPA.md) y [LB-008](work-items/LB-008-jpa-only-persistence-migration/PLAN.md) documentan la migración, histórica.
- AS-IS histórico: [inventario JDBC/test doubles](integration/repository-mock-inventory.md).

## Testing

- **NORMATIVE:** [TESTING_STANDARD](testing/TESTING_STANDARD.md).
- Runbooks: [VALIDATION_RUNBOOK](testing/VALIDATION_RUNBOOK.md), [guía de validación backend](testing/backend-validation-guide.md), [CI](../.github/CI.md).

## Security

- **NORMATIVE:** [runtime provider-neutral](security/runtime-security-provider-architecture.md) (proveedor vigente: Security Baseline, `security.provider=baseline`). Keycloak propio solo en contingencia (`legacy`): [provisioning de identidad](security/keycloak-identity-provider.md).
- Runbooks: [inventario de secretos](security/SECRETS_INVENTORY.md), [rotación de secretos](security/SECRETS_ROTATION_RUNBOOK.md); contingencia Keycloak: [service account](security/keycloak-service-account.md), [infraestructura Keycloak LOCAL/DEV](../infra/keycloak/README.md).

## Observability

- **NORMATIVE:** [rutas de observabilidad](observability/README.md); enlaza arquitectura/config de logs, metrics, traces y correlation.

## Realtime

- **NORMATIVE:** [arquitectura Reactor/SSE](architecture/reactive-realtime.md), [contrato de eventos](contracts/REALTIME_EVENT_STANDARD.md), [caché y tiempo real entre réplicas (REDIS-001, ADR-007)](architecture/cache-y-tiempo-real.md).
- No se crea docs/realtime vacío: las fuentes actuales se mantienen en esas ubicaciones.

## Integration

- **NORMATIVE:** [protocolo de alineación contractual DB ↔ backend ↔ frontend](integration/CONTRACT_ALIGNMENT_PROTOCOL.md); plantilla [CONTRACT_MATRIX](../.claude/templates/CONTRACT_MATRIX.md).
- **NORMATIVE / AS-IS:** [Azure Runtime Integration](integration/azure-runtime-integration.md): Key Vault, App Configuration, Event Grid, caché local e invalidación.
- Notificaciones: el backend conserva la outbox y entrega por HTTP al servicio propio `notificaciones-uco` (código en `servicios/notificaciones`); ver [Composition Root §13](architecture/adapter-composition-standard.md).
- [SQL Server local](integration/sqlserver-connection.md), [alineación frontend pendiente de evidencia externa](integration/frontend-contract-alignment.md).

## ADR

- [ADR-001 Golden Path](adr/ADR-001-golden-path-asistencia.md).
- [ADR-002 incrementalidad JPA](adr/ADR-002-jpa-incremental.md) (histórico; vigente: [ADR-003](adr/ADR-003-jpa-only-persistence.md) y [ADR-004](adr/ADR-004-jpa-repository-architecture.md)).
- [ADR-005 selector de proveedor de notificaciones](adr/ADR-005-notification-provider-switch.md); [ADR-006 correo y plantillas](adr/ADR-006-notification-email-and-templates.md) (*superseded*: el correo vive en el servicio `notificaciones-uco`).
- [ADR-007 Redis para caché y relevo realtime](adr/ADR-007-redis-cache-y-relevo-realtime.md).

## Work Items

- [Convención y artefactos](work-items/README.md), [LB-000](work-items/LB-000-gobernanza-documentacion/PLAN.md), [informe de consolidación](work-items/LB-000-gobernanza-documentacion/REPORT.md).
- [.claude/agents](../.claude/agents), [.claude/skills](../.claude/skills), [.claude/templates](../.claude/templates) son versionables; worktrees son locales.
- Skills: uco-arquitectura, uco-baseline, uco-contratos, [uco-catalogos](../.claude/skills/uco-catalogos/SKILL.md) (catálogos de mensajes/parámetros), [uco-azure](../.claude/skills/uco-azure/SKILL.md), uco-observabilidad, uco-persistencia, uco-realtime, uco-seguridad, uco-testing.

## Archive

- [Históricos y reemplazos](archive/README.md). Roadmaps, prompts y mapas de refactor sustituidos no autorizan implementación.

Azure Key Vault, App Configuration y Event Grid ya son capabilities implementadas y se documentan como AS-IS. Eso no prueba despliegue, IaC, CD ni validación cloud; esas evidencias y evoluciones siguen gobernadas por la línea base y MV-003.

## Estado actualizado (2026-10-08)
La frase histórica anterior «JDBC → JPA incremental; no implementada» en este índice describe LB-002, **no** el TARGET vigente. TARGET JPA-only: [ADR-003](adr/ADR-003-jpa-only-persistence.md), [ADR-004](adr/ADR-004-jpa-repository-architecture.md), [LB-008](work-items/LB-008-jpa-only-persistence-migration/PLAN.md). El merge sigue condicionado por PR #15. Recuperación: [QUALITY-PR15](work-items/QUALITY-PR15-recovery/PLAN.md), [matriz](work-items/QUALITY-PR15-recovery/COVERAGE_MATRIX.md), [triage](work-items/QUALITY-PR15-recovery/SONAR_TRIAGE.md), [handoff](work-items/QUALITY-PR15-recovery/HANDOFF.md). LB-004 conserva [PAUSE](work-items/LB-004-stateless-serverless-readiness/PAUSE.md), binding DB y E2E pendientes. Skills: [uco-quality-gate](../.claude/skills/uco-quality-gate/SKILL.md) y [uco-files](../.claude/skills/uco-files/SKILL.md).

## Auditoría de salida PR #15 y continuación LB-004 (2026-10-08)

- [Revisión independiente de lectura del HEAD 2554312](work-items/QUALITY-PR15-recovery/INDEPENDENT_REVIEW_2026-10-08.md): CI verde, riesgos no bloqueantes por definir, un IT omitido y revisión humana pendiente.
- [Plan contractual de reanudación LB-004](work-items/LB-004-stateless-serverless-readiness/RESUMPTION_CONTRACT_PLAN_2026-10-08.md): primero DB y ownership, después backend JPA, Angular y E2E; no constituye aprobación de cambio de esquema.

## Seguridad adicional postmerge PR #15

El profesor solicita Trivy + ArchUnit tras Sonar. [Runbook de escaneos](testing/TRIVY_ARCHUNIT_RUNBOOK.md), [SEC-001](work-items/SEC-001-trivy-archunit/PLAN.md) y [evidencia pendiente](work-items/SEC-001-trivy-archunit/VALIDATION.md). La ejecución inicial es inventario, no certificación sin CVE; cambios de infraestructura de seguridad se integran por PR separado.

## Mantenibilidad y triage de dependencias (2026-10-08)

- [MAINT-001 — plan de mantenibilidad](work-items/MAINT-001-maintainability-audit/PLAN.md) y [matriz de comportamiento](work-items/MAINT-001-maintainability-audit/TEST_PLAN.md). Candidatos de code review != issues Sonar confirmados.
- [SEC-001 — triage CVE/Trivy](work-items/SEC-001-trivy-archunit/TRIAGE-2026-10-08.md): remediación de dependencias por evidencia; workflow scan FS con cache Maven; no cambia runtime.
