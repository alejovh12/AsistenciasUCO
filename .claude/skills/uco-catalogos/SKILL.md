---
name: uco-catalogos
description: Revisar o cambiar catálogos de mensajes y parámetros (MessageCatalogPort, ParameterCatalogPort) y sus providers sin acoplar capas.
---

# uco-catalogos

## Cuándo usar

Revisar o modificar `MessageCatalogPort`, `ParameterCatalogPort`, sus providers (Azure App Configuration, SQL Server y los componentes externos), su wiring, caché, fallback o consumo de mensajes/parámetros desde cualquier capa.

## Fuentes autoritativas

Lee [AGENTS](../../../AGENTS.md) y la [precedencia](../../../../AsistenciasUCO-Infra/docs/governance/SOURCE_OF_TRUTH.md). Luego carga solo lo pertinente:

- [adapter-composition-standard.md](../../../docs/architecture/adapter-composition-standard.md): matriz de capabilities, selectores y Composition Root.
- [external-services.md](../../../docs/architecture/external-services.md): servicios externos y providers.
- [azure-runtime-integration.md](../../../docs/integration/azure-runtime-integration.md) y [uco-azure](../uco-azure/SKILL.md): provider Azure, caches e invalidación.
- [TECHNICAL_DEBT.md](../../../../AsistenciasUCO-Infra/docs/baseline/TECHNICAL_DEBT.md) (registro único y vigente, en Infra): TD-027 (evidencia operacional Azure) y deudas provider relacionadas.
- Código AS-IS: `application/secondaryports/catalog/`, `infrastructure/adapter/secondary/catalog/**` y `infrastructure/config/adapters/catalog/**`. Selectores en `application.yml`: `app.adapters.message-catalog.provider` y `app.adapters.parameter-catalog.provider`.

## Reglas obligatorias

- Los puertos son neutrales: ningún tipo de Azure/SQL/Spring en la firma. La selección de provider vive solo en Composition Root, con `@ConditionalOnProperty`; no Service Locator ni condicionales de provider en Application.
- Un Primary Adapter (controller, filtro, handler HTTP) no depende directamente de un Secondary Port. Si necesita un mensaje, lo obtiene por un InputPort/servicio de Application; no ocultar la violación editando ArchUnit.
- Providers y valores por defecto (`application.yml`): mensajes `app.adapters.message-catalog.provider` = `azure` (predeterminado) | `messageucolab` (componente del equipo de mensajería; starter 0.1.3 del `pom.xml`, no confundir con la versión del componente MessageUcoLab) | `sqlserver`; parámetros `app.adapters.parameter-catalog.provider` = `azure_appconfig` (predeterminado) | `sqlserver` | `catalogoparametros` (componente del equipo de parámetros). `dev` y `local` usan `sqlserver` para ambos. Comprobar selector y fallback en el Composition Root.
- Caché Azure AS-IS: Caffeine local al proceso. Parámetros: máximo 1000 y TTL 10 minutos. Mensajes: dos caches (usuario/técnico), máximo 2000 por cache y TTL 30 minutos. No presentarla como cache distribuida.
- Invalidación AS-IS: Event Grid entra por el InputPort Azure y usa `CatalogInvalidationPort`; validar clave/código, invalidación específica o global y fallback observado. TTL no sustituye la invalidación push.
- Formato de clave por proveedor: con `azure`, mensajes de usuario `messages:user:<CODIGO>` (label `es`, con fallback sin label) y técnicos `messages:technical:<CODIGO>` sin label, parámetros `<grupo>:<clave>`; con `messageucolab`, mensajes `MSG_<SUFIJO>` (solo letras y dígitos, máximo 10 tras el prefijo, sin etiqueta de idioma); con `catalogoparametros`, parámetros `GRUPO.CLAVE` (p. ej. `RED.PROXIES_CONFIABLES`). No inventar otra convención.
- Ausencia de código/parámetro/mensaje: comportamiento explícito y observable; no devolver texto inventado ni exponer detalles técnicos o secretos al usuario.
- Sin secretos en catálogos, logs ni evidencia. Credenciales del provider vía vault/identidad gestionada. Una validación mock no certifica Azure operacional.

## Archivos y cambios prohibidos

No cambiar contratos HTTP ni códigos/mensajes públicos sin decisión contractual. No crear providers, puertos ni caché distribuida especulativos. No modificar catálogo SQL/App Configuration desplegado desde este repositorio.

## Quality gates

ArchUnit (dirección de dependencias y controllers), tests de wiring por provider, tests de fallback/caché/ausencia, `verify` y cobertura según [DoD](../../../docs/baseline/DEFINITION_OF_DONE.md). Un mock no certifica el provider real; la evidencia operacional Azure sigue en TD-027.

## Evidencia esperada

Provider/selector afectado, archivo/símbolo de puerto y adapter, comportamiento de caché/fallback comprobado, resultado de wiring y ArchUnit, observabilidad preservada (logs/correlation) y referencia a TD abierta.

Registrar resultados en el [work item](../../../docs/work-items/README.md). Ante evidencia necesaria ausente o contradicción autoritativa, aplicar los protocolos de AGENTS y no implementar el alcance bloqueado.
