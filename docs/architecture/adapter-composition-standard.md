---
status: active
type: normative
scope: backend
owner: backend-team
last-reviewed: 2026-12-10
---

# Estándar de Composition Root y selección de adapters

## 1. Propósito

AsistenciasUCO usa Clean Architecture / Ports & Adapters. Domain y Application expresan
**capacidades** mediante contratos neutrales; Infrastructure decide **qué tecnología** satisface
cada capacidad.

La selección tecnológica ocurre una sola vez al construir el contexto de Spring:

```text
Domain
  ↑
Application
  |
  +--> Secondary Port
           |
           v
      Composition Root
           |
    +------+------+
    |             |
 Adapter A     Adapter B
```

Regla principal:

```text
PROFILE  = entorno
PROVIDER = tecnología
```

Los perfiles (`dev`, `local`, `test`, `staging`, `prod`) no seleccionan tecnologías. Los providers sí. Los valores por defecto reales viven en `src/main/resources/application.yml`; este bloque es ilustrativo:

```yaml
app:
  adapters:
    identity:
      provider: ${APP_ADAPTERS_IDENTITY_PROVIDER:${APP_ADAPTERS_SECURITY_PROVIDER:baseline}}   # baseline | legacy
    security:
      provider: ${APP_ADAPTERS_SECURITY_PROVIDER:baseline}    # baseline (Security Baseline) | legacy (Keycloak propio, contingencia)
    storage:
      provider: ${APP_ADAPTERS_STORAGE_PROVIDER:minio}        # minio es el único provider soportado
    realtime:
      provider: ${APP_ADAPTERS_REALTIME_PROVIDER:local-sse}   # local-sse | redis-sse (REDIS-001)
    cache:
      provider: ${APP_ADAPTERS_CACHE_PROVIDER:local}          # local | redis | none (REDIS-001)
    audit:
      provider: ${APP_ADAPTERS_AUDIT_PROVIDER:logging}
    notification:
      provider: ${APP_ADAPTERS_NOTIFICATION_PROVIDER:log}     # log | outbox | composite
      composite:
        targets: ${APP_ADAPTERS_NOTIFICATION_COMPOSITE_TARGETS:log,outbox}
    vault:
      provider: ${APP_ADAPTERS_VAULT_PROVIDER:azure_keyvault}
    parameter-catalog:
      provider: ${APP_ADAPTERS_PARAMETER_CATALOG_PROVIDER:sqlserver}   # sqlserver | azure_appconfig | catalogoparametros
    message-catalog:
      provider: ${APP_ADAPTERS_MESSAGE_CATALOG_PROVIDER:sqlserver}     # sqlserver | azure | messageucolab
```

---

## 2. Reglas obligatorias

### 2.1 Dirección de dependencias

```text
Primary Adapter -> InputPort
Application UseCase -> SecondaryPort
Secondary Adapter -> SecondaryPort
Composition Root -> adapters concretos
```

Nunca:

```text
Application -> Infrastructure
Application -> Keycloak
Application -> Reactor
Application -> RabbitMQ
Application -> Redis
Application -> MinIO
```

### 2.2 Ports neutrales

Un Port representa una capacidad del sistema, no una herramienta.

Correcto:

```text
IdentityProviderPort
RealtimePublisherPort
FileStoragePort
EventPublisherPort
```

Incorrecto:

```text
KeycloakPort
ReactorPort
RabbitMqPort
MinioPort
```

### 2.3 El adapter concreto no se autoregistra

Cuando una capability tiene provider seleccionable, el adapter tecnológico no debe usar:

```java
@Component
@Service
@Repository
```

para decidir por sí mismo que debe existir.

El registro pertenece al Composition Root:

```java
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
    prefix = "app.adapters.realtime",
    name = "provider",
    havingValue = "local-sse"
)
class LocalSseRealtimeAdapterConfiguration {
    // @Bean ...
}
```

Así cambiar un provider no exige tocar Domain, Application ni Controllers.

La regla anterior no aplica a los repositories JPA productivos definidos por [ADR-004](../adr/ADR-004-jpa-repository-architecture.md).
Esos componentes llevan obligatoriamente `@Repository`, implementan el secondary port directamente y pueden
declarar la condición del provider en la propia clase. No se registran mediante `@Bean` manual.

### 2.4 No Service Locator

Prohibido:

```java
Map<String, IdentityProviderPort> providers;
AdapterFactory.get(provider);
applicationContext.getBean(provider);
```

También está prohibido leer `Environment`, `@ConfigurationProperties` o hacer `switch(provider)`
desde un UseCase.

---

## 3. `app.adapters.*` vs `app.providers.*`

`app.adapters.*` selecciona **qué implementación** se usa.

```yaml
app:
  adapters:
    realtime:
      provider: local-sse
```

`app.providers.*` contiene **cómo se configura** una tecnología ya seleccionada.

```yaml
app:
  providers:
    security-baseline:            # proveedor vigente (Security Baseline)
      ...
    keycloak-identity:            # solo con provider=legacy (contingencia)
      server-url: ...
      realm: ...
      admin-client-id: ...
    keycloak-security:            # solo con provider=legacy (contingencia)
      issuer-uri: ...
      expected-audience: ...
    minio:
      ...
    outbox-notification:
      sender: ...
```

No deben mezclarse.

---

## 4. Properties tipadas

Las selectors están representadas mediante `@ConfigurationProperties` bajo:

```text
infrastructure.config.properties.adapters
```

Por ejemplo:

```text
RealtimeAdapterProperties.Provider.LOCAL_SSE
IdentityAdapterProperties.Provider.BASELINE
```

Las properties específicas de tecnología viven bajo:

```text
infrastructure.config.properties.providers
```

El objetivo es fallar temprano ante configuración inválida y evitar strings tecnológicos
dispersos por Application.

---

## 5. Patrón de Composition Root

Estructura esperada:

```text
infrastructure/config/adapters/
├── identity/        baseline/ (vigente) · keycloak/ (legacy)
├── persistence/     sqlserver/
├── security/        baseline/ (vigente) · keycloak/ (legacy)
├── notification/    log/ · outbox/ · composite/ · servicio/
├── realtime/        localsse/ · redis/
├── storage/         minio/
└── ...              vault/, catalog/, cache/, audit/, malwarescan/
```

Cada provider implementado debe tener:

1. adapter concreto;
2. properties específicas si las necesita;
3. configuración `@ConditionalOnProperty`;
4. tests de wiring con `ApplicationContextRunner`;
5. documentación de reemplazo y limitaciones.

Ejemplo ya existente:

```text
IdentityProviderPort
  -> adaptador de identidad del proveedor activo
  -> BaselineIdentityAdapterConfiguration     (provider=baseline, predeterminado)
  -> KeycloakIdentityAdapterConfiguration     (provider=legacy, contingencia)
```

Ejemplo realtime:

```text
RealtimePublisherPort
  -> ReactorRealtimeAdapter
  -> LocalSseRealtimeAdapterConfiguration
```

---

## 6. Fail-fast

Para providers actuales se mantiene `matchIfMissing = true` cuando existe un default explícito en
`application.yml`, por compatibilidad con ambientes existentes.

Si se configura un provider distinto sin Composition Root compatible, el sistema debe fallar al
crear las dependencias requeridas; no debe existir fallback silencioso a otra tecnología.

Antes de incorporar providers alternativos en producción debe evaluarse eliminar gradualmente
`matchIfMissing` cuando todos los ambientes declaren explícitamente su provider.

---

## 7. Realtime

### 7.1 Contrato

Application define:

```text
application.secondaryports.realtime.RealtimePublisherPort
application.secondaryports.realtime.RealtimeEvent
```

El puerto no expone Reactor ni SSE.

### 7.2 Providers implementados

```text
app.adapters.realtime.provider=local-sse   (predeterminado en application.yml; el mismo valor para todos los perfiles)
app.adapters.realtime.provider=redis-sse   (REDIS-001: el mismo SSE más relevo entre réplicas por Redis Pub/Sub)
```

Detalle de `redis-sse` y del relevo: [cache-y-tiempo-real](cache-y-tiempo-real.md) y [ADR-007](../adr/ADR-007-redis-cache-y-relevo-realtime.md).

Composition Root:

```text
infrastructure.config.adapters.realtime.localsse
└── LocalSseRealtimeAdapterConfiguration
```

Tecnología:

```text
Project Reactor
Sinks.Many<RealtimeEvent>
Spring MVC SSE
```

Adapter:

```text
ReactorRealtimeAdapter
```

El adapter no se autoregistra; el Composition Root crea la única instancia usada tanto por
Application (`RealtimePublisherPort`) como por la salida SSE local.

### 7.3 Capa HTTP

El controller no depende del adapter secundario concreto. Usa:

```text
RealtimeEventsController
  -> RealtimeStreamGateway
```

El gateway es una interfaz interna de Infrastructure para adaptar la salida reactiva al contrato
HTTP. El Composition Root registra su implementación para cada provider de realtime.

### 7.4 Semántica

El provider `local-sse` es:

- local a una JVM (con `redis-sse` los eventos se relevan entre réplicas, igualmente sin durabilidad);
- best-effort;
- sin durabilidad;
- sin replay;
- sin entrega garantizada a clientes desconectados;
- orientado a fan-out de eventos a conexiones SSE activas.

La fuente de verdad continúa siendo la API/DB, no SSE.

### 7.5 Evolución prevista

La distribución entre réplicas se resolvió con `redis-sse` ([ADR-007](../adr/ADR-007-redis-cache-y-relevo-realtime.md)). RabbitMQ no es un provider de realtime. Cualquier otro provider requiere ADR y mantiene neutralidad. Detalle: [reactive-realtime](reactive-realtime.md).

---

## 8. Identity Provisioning

Capability:

```text
IdentityProviderPort
```

Providers:

```text
app.adapters.identity.provider=baseline   (predeterminado; Security Baseline)
app.adapters.identity.provider=legacy     (Keycloak propio, solo contingencia)
```

Composition Root:

```text
BaselineIdentityAdapterConfiguration      (baseline)
KeycloakIdentityAdapterConfiguration      (legacy; KeycloakIdentityProviderAdapter)
```

Un solo selector (`APP_ADAPTERS_SECURITY_PROVIDER`) gobierna seguridad e identidad; si `APP_ADAPTERS_IDENTITY_PROVIDER` se define explícitamente debe coincidir o el arranque falla. Una configuración incompleta de `baseline` hace fallar el arranque: nunca degrada a `legacy`.

Identity provisioning administrativo y Runtime Security son capabilities separadas.

Contrato del adaptador legacy: [keycloak-identity-provider](../security/keycloak-identity-provider.md). Estado de deuda: [TECHNICAL_DEBT](../baseline/TECHNICAL_DEBT.md) (registro histórico; el vigente está en Infra).

---

## 9. Runtime Security

Runtime Security usa:

```text
JwtClaimsExtractor
JwtDecoder
InstitutionalJwtAuthenticationConverter
```

Providers:

```text
app.adapters.security.provider=baseline   (predeterminado: PEP/PDP de Security Baseline)
app.adapters.security.provider=legacy     (Keycloak propio, solo contingencia)
```

`SecurityConfig` mantiene reglas HTTP neutrales; el adapter del proveedor interpreta claims y autorización.

No se deben introducir ports por vendor en Application.

Ver:

```text
docs/security/runtime-security-provider-architecture.md
```

---

## 10. Persistence

SQL Server es el único provider implementado actualmente.

Application depende de:

```text
*RepositoryPort
*QueryPort
*CommandPort
InstitutionalScopePort
```

Adapters SQL viven bajo Infrastructure.

Antes de incorporar una segunda DB debe hacerse provider-specific también el ownership del
`DataSource`, de modo que un provider no JDBC no fuerce la creación de un datasource SQL Server.

No se modifica la regla contractual actual:

- Java productivo invoca procedimientos públicos `usp_*` y lee vistas `uv_*` de solo lectura; las escrituras van siempre por SP;
- no invoca `usp_*_interno` (ni `usp_internal_*`); lo hace cumplir `ProduccionSoloInvocaProcedimientosPublicosTest`
  (HEX-09, VAL-oleada8, 2026-11-15), que recorre `src/main/java` y `src/main/resources`;
- lecturas respetan las views/contratos definidos;
- la DB no se modifica desde esta fase de infraestructura.

**HISTÓRICO:** LB-002 introdujo selectores JDBC/JPA, adapter híbrido y fallback JDBC. Ya no existen.

**VIGENTE:** [ADR-003](../adr/ADR-003-jpa-only-persistence.md): `PERSISTENCE_PROVIDER = JPA_ONLY`. Toda la persistencia
es Spring Data JPA (`*JpaRepository`); `src/main` no contiene `JdbcTemplate` ni adaptadores JDBC (TD-094 cerrada) y
ArchUnit prohíbe los antiguos `*RepositorySqlServerAdapter`. No se crean selectores `jdbc|jpa`, adapters híbridos ni
fallback JDBC.

Desde JPA-06A, [ADR-004](../adr/ADR-004-jpa-repository-architecture.md) fija la forma:

```text
Application Port -> @Repository XxxJpaRepository -> EntityManager
```

No hay `*RepositorySqlServerAdapter` ni `JpaCommandPersistence/JpaQueryPersistence` delegadores entre el port y el
repository. El component scanning estándar reemplaza los beans manuales de repositorio; la configuración
técnica de Hibernate/JPA se conserva.

---

## 11. Storage

Estado actual: MinIO (compatible con S3) es el **único** provider soportado; no existe `LocalFileStorageAdapter` ni
fallback a disco local, y un valor no soportado falla el arranque (fail-closed).

```text
ArchivoController
  -> InputPort / UseCase
  -> FileStoragePort
  -> MinioFileStorageAdapter   (MinioStorageAdapterConfiguration)
```

Todo adjunto pasa antes por el escaneo antivirus (ClamAV, `malwarescan`) y el frontend nunca recibe URL directa del
almacenamiento. El controller nunca debe depender directamente de `FileStoragePort`.

---

## 12. Audit y observabilidad

Observabilidad utiliza estándares:

```text
OpenTelemetry
Micrometer
logging estructurado
OTLP
```

No se crean ports como:

```text
GrafanaPort
TempoPort
LokiPort
PrometheusPort
```

porque esos backends se seleccionan externamente mediante collectors/configuración.

Realtime usa el mismo contexto de observabilidad sin introducir OpenTelemetry dentro de
Application.

---

## 13. Notification

AsistenciasUCO desacopla el despacho de notificaciones académicas mediante el puerto secundario `NotificacionPort` (`application/secondaryports/notification`).

La capacidad soporta tres Composition Roots vía `app.adapters.notification.provider`:

1. `log` (`LogNotificacionAdapterConfiguration`, predeterminado): registra las notificaciones en el logger institucional sin mutación de BD.
2. `outbox` (`OutboxNotificacionAdapterConfiguration`): persiste en `dbo.NotificacionSaliente` mediante `usp_registrar_notificacion_saliente`; un despachador en segundo plano (`NotificacionOutboxDispatcher`) verifica `sender.disponible()`, reserva lotes (`usp_reservar_notificaciones_salientes`), entrega por el SPI `NotificacionChannelSender` y reporta éxito o fallo reintentable/definitivo.
3. `composite` (`CompositeNotificacionAdapterConfiguration`): *fan-out* a los destinos de `app.adapters.notification.composite.targets` (p. ej. `log,outbox`), con aislamiento ante fallos parciales.

### 13.1 Canal del outbox: servicio de notificaciones

El backend **no envía correo**: conserva solo la outbox y entrega por HTTP, con `idempotencyKey`, al servicio propio `notificaciones-uco` (código en `servicios/notificaciones`, contrato en `servicios/notificaciones/contrato/`). Las plantillas, el renderizado y la cola SMTP viven en ese servicio. Decisión vigente: [ADR-006](../adr/ADR-006-notification-email-and-templates.md) (superseded) y [notification-email-integration](notification-email-integration.md).

El canal se selecciona con `app.providers.outbox-notification.sender` (`OUTBOX_NOTIFICATION_SENDER`):

- vacío (predeterminado): automático; `servicio` si hay `NOTIFICACIONES_SERVICE_URL`, si no `log`.
- `servicio` (`ServicioNotificacionChannelSender`, `ServicioNotificacionesAdapterConfiguration`): llama a `notificaciones-uco` con la cabecera `X-Api-Key` (`NOTIFICACIONES_API_KEY`, secreto), `X-Correlation-Id` y `traceparent`; configuración en `asistencias.notificaciones.service.*`. `smtp` es solo un alias heredado de `servicio`.
- `log`: `LogNotificacionChannelSender` registra el envío sin tráfico de red.

La resolución de contacto al entregar (`contact`, `usp_consultar_contacto_notificacion`) mantiene la minimización de PII en el outbox. Sin URL del servicio, el canal es el de log y la administración de plantillas responde 503.

Las properties tipadas residen en `NotificationAdapterProperties`, `OutboxNotificationProperties` y `NotificacionesServiceProperties`. Ninguna clase de Application o Domain conoce el provider ni el canal activo (`NotificationEmailModuleIsolationRulesTest`).

---

## 14. Source/package consistency

La ruta física debe coincidir con el package Java.

Ejemplo:

```java
package co.edu.uco.asistenciasuco.application.features.coordinador.common.dto;
```

debe vivir en:

```text
src/main/java/co/edu/uco/asistenciasuco/application/features/coordinador/common/dto/
```

`SourcePackageConsistencyTest` protege esta regla.

---

## 15. Matriz actual de capabilities

| Capability | Port / SPI | Adapter actual | Selector | Estado | Trabajo pendiente |
|---|---|---|---|---|---|
| Persistence | `*RepositoryPort`, `*QueryPort`, `*CommandPort`, `InstitutionalScopePort` | `*JpaRepository` (Spring Data JPA; sin JDBC) | Ninguno (JPA_ONLY, ADR-003/004) | Vigente en todas las verticales; ArchUnit prohíbe `*RepositorySqlServerAdapter` | DataSource provider-specific antes de otra DB |
| Secret Vault | `SecretVaultPort` | `AzureKeyVaultAdapter`, `LocalEnvSecretVaultAdapter` | `app.adapters.vault.provider=azure_keyvault` | Reemplazable; Azure usa `DefaultAzureCredential`; Caffeine local 50/5 min | Evidencia operacional MV-003; seguridad webhook en LB-001D.2 |
| Parameter Catalog | `ParameterCatalogPort` | `AzureAppConfigParameterCatalogAdapter`, `SqlServerParameterCatalogAdapter`, adaptador `catalogoparametros` | `app.adapters.parameter-catalog.provider=sqlserver` (`sqlserver` \| `azure_appconfig` \| `catalogoparametros`; en `prod` se declara siempre) | Reemplazable; Azure usa Caffeine local 1000/10 min | Evidencia operacional MV-003 |
| Message Catalog | `MessageCatalogPort` | `AzureAppConfigMessageCatalogAdapter`, `SqlServerMessageCatalogAdapter`, adaptador `messageucolab` | `app.adapters.message-catalog.provider=sqlserver` (`sqlserver` \| `azure` \| `messageucolab`; en `prod` se declara siempre) | Reemplazable; Azure usa dos caches locales 2000/30 min; label `es` para usuario | Evidencia operacional MV-003 |
| Catalog/Vault invalidation | `CatalogInvalidationPort` | `CompositeCatalogInvalidationAdapter` | input Event Grid | Invalida parámetros, mensajes, secretos o todo; Event Grid entra por InputPort | Decisión Azure→realtime DR-AZ-001; aislamiento cloud test LB-001D.2 |
| Identity Provisioning | `IdentityProviderPort` | Adaptador de Security Baseline; `KeycloakIdentityProviderAdapter` solo en `legacy` | `app.adapters.identity.provider=baseline` (`baseline` \| `legacy`) | Reemplazable por provider | Ver deuda vigente en Infra |
| Runtime Security | `JwtClaimsExtractor` | PEP/PDP de Security Baseline; Keycloak propio solo en `legacy` | `app.adapters.security.provider=baseline` (`baseline` \| `legacy`) | Reemplazable por SPI | Ver deuda vigente en Infra |
| Password Encoding | (retirado, SEG-11) | (retirado) | n/a | `Usuario.password` ya no existe; la clave vive en la identidad externa | Ninguna |
| Storage | `FileStoragePort` | `MinioFileStorageAdapter` (con escaneo ClamAV previo) | `app.adapters.storage.provider=minio` | Único provider soportado; sin fallback local | Ninguno |
| Realtime | `RealtimePublisherPort` | `ReactorRealtimeAdapter` + SSE gateway; relevo Redis con `redis-sse` | `app.adapters.realtime.provider=local-sse` (`local-sse` \| `redis-sse`) | Seleccionado por Composition Root | Ver `cache-y-tiempo-real.md` |
| Audit | `AuditEventPublisher` | logging + soporte SQL existente | `app.adapters.audit.provider=logging` | Parcialmente desacoplado | Durable provider si se requiere |
| Observability | APIs OTel/Micrometer/logging | OTel + Micrometer + logs estructurados | configuración externa | Provider-neutral | Validación operacional continua |
| Notification | `NotificacionPort` / `NotificacionChannelSender` | `LogNotificacionAdapter`, `OutboxNotificacionAdapter` (`LogNotificacionChannelSender`, `ServicioNotificacionChannelSender`), `CompositeNotificacionAdapter` | `app.adapters.notification.provider=log` (`log` \| `outbox` \| `composite`) y `app.providers.outbox-notification.sender` (`` \| `servicio` \| `log`) | Outbox durable y entrega HTTP a `notificaciones-uco` con `X-Api-Key`; plantillas y SMTP viven en el servicio | Otros canales (SMS, push) |

---

## 16. Seguimiento de deuda

Única autoridad de estado/prioridad: el registro de deuda de [AsistenciasUCO-Infra](../../../AsistenciasUCO-Infra/docs/baseline/TECHNICAL_DEBT.md) (el de [docs/baseline](../baseline/TECHNICAL_DEBT.md) es histórico). Las limitaciones técnicas descritas arriba no son un segundo ledger.

---

## 17. Checklist para un nuevo provider

Antes de considerar integrado un provider nuevo (cumplido para Notification NOTIF-001):

```text
[x] existe un Port/SPI neutral (NotificacionPort / NotificacionChannelSender)
[x] el adapter concreto vive en Infrastructure
[x] el adapter no se autoregistra si la capability es seleccionable
[x] existe Composition Root con @ConditionalOnProperty
[x] existen properties tipadas cuando aplican (NotificationAdapterProperties, OutboxNotificationProperties)
[x] Application no conoce el provider
[x] no se usa @Profile para seleccionar tecnología
[x] no hay Service Locator
[x] existen tests ApplicationContextRunner del wiring (NotificationWiringTest WI-01..WI-12)
[x] ArchUnit sigue verde (MessagingIsolationArchitectureTest AR-01..AR-05)
[x] JaCoCo global sigue por encima del gate del `pom.xml` (LINE >= 80 %, BRANCH >= 70 %); la meta es 100 % en lógica nuclear
[x] Sonar New Code pasa
[x] CodeQL/Dependency Review pasan
[x] documentación y matriz de capabilities están actualizadas
```

Este documento debe actualizarse cada vez que una capability cambia de provider o se agrega uno nuevo.

Las caches Caffeine anteriores son por JVM/proceso. No ofrecen coherencia distribuida; Event Grid reduce la ventana de datos stale mediante invalidación push, sin convertirlas en cache compartida. Véase [Azure Runtime Integration](../integration/azure-runtime-integration.md).
