---
name: uco-seguridad
description: Revisar JWT, roles, scopes institucionales, ownership, secretos e independencia del proveedor de identidad.
---

# uco-seguridad

## Cuándo usar

Revisar JWT, roles, scopes institucionales, ownership, secretos e independencia del proveedor de identidad.

## Fuentes autoritativas

Lee [AGENTS](../../../AGENTS.md) y la [precedencia](../../../../AsistenciasUCO-Infra/docs/governance/SOURCE_OF_TRUTH.md). Luego carga solo las fuentes pertinentes:

- [runtime-security-provider-architecture.md](../../../docs/security/runtime-security-provider-architecture.md)
- [keycloak-identity-provider.md](../../../docs/security/keycloak-identity-provider.md)
- [keycloak-service-account.md](../../../docs/security/keycloak-service-account.md)
- [README.md](../../../infra/keycloak/README.md) (Keycloak propio: solo contingencia)
- [TECHNICAL_DEBT.md](../../../../AsistenciasUCO-Infra/docs/baseline/TECHNICAL_DEBT.md) (registro único y vigente, en Infra)
- [azure-runtime-integration.md](../../../docs/integration/azure-runtime-integration.md) cuando aplique webhook/provider Azure.

## Reglas obligatorias

Seguridad es capacidad; el provider vigente es Security Baseline (`security.provider=baseline`, PEP/PDP; versión en la documentación de Infra), predeterminado en `application.yml`. Keycloak propio solo con `legacy` (contingencia): una configuración incompleta de `baseline` hace fallar el arranque, nunca degrada a `legacy`. Separar runtime JWT de provisioning. Preservar issuer/audience/idUsuario, roles y 401/403. Layer 1 HTTP y ownership/InstitutionalScope son distintos; no inventar permisos ni confundir scope de token y alcance institucional. Secretos nunca en evidencia/logs/URLs.

La autenticación de un webhook externo no equivale a Bearer JWT de la API de negocio. Sus credenciales MUST NOT tener defaults funcionales inseguros, aceptarse por query parameter, aparecer en logs ni en evidencia. El hardening técnico del webhook Azure está planificado en LB-001D.2; esta regla no cambia RBAC ni roles.

## Archivos y cambios prohibidos

El alcance institucional lo da `InstitutionalScopePort`. No lógica Keycloak/JWT en Domain/Application, no tokens por query, no ampliar RBAC/CORS ni modificar .env, realm, bootstrap o DB sin alcance autorizado. No imprimir ni rotar secretos al inspeccionar.

## Quality gates

Tests negativos JWT/RBAC/ownership y separación de provider; un rechazo de autorización es `ForbiddenException` (403), no `UnauthorizedException`; ArchUnit/verify y checks de seguridad CI aplicables.

## Evidencia esperada

Matriz de acceso y consumidores, pruebas 401/403 y titularidad, SECURITY_FINDING solo con archivo/tipo; MV-002 si E2E externo.

Registrar resultados en el [work item](../../../docs/work-items/README.md). Ante evidencia necesaria ausente o contradicción autoritativa, aplicar los protocolos de AGENTS y no implementar el alcance bloqueado.
