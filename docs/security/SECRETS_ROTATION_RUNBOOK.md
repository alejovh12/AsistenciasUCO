---
status: active
type: runbook
scope: backend
owner: backend-team
last-reviewed: 2026-11-13
---

# Runbook de rotación de secretos

Origen: SEC-10 de `informes/LISTA_CHEQUEO_VALIDACION_2026-11-12.md`, work item
[VAL-oleada3-baul-secretos](../work-items/VAL-oleada3-baul-secretos/PLAN.md). Los secretos, sus nombres en Key Vault y
sus dueños están en el [inventario](SECRETS_INVENTORY.md). Este runbook nunca lleva valores: ni en comandos, ni en
tickets, ni en evidencias.

## 1. Calendario

| Secreto | Cada cuánto | Quién rota | Reinicio |
|---|---|---|---|
| Contraseña de BD | 90 días | Dueño de BD | Reinicio escalonado |
| Secretos de cliente de Keycloak (legacy y baseline) | 90 días | Dueño de seguridad | Reinicio escalonado |
| Secreto de cliente del PDP y credencial del PEP | 90 días o la política del PDP | Dueño de seguridad, con Security Baseline | Reinicio escalonado |
| Claves de aplicación de MinIO | 90 días | Dueño de Infra | Reinicio escalonado |
| Clave de API del servicio de notificaciones (`NOTIFICACIONES_API_KEY`, cabecera `X-Api-Key`) | Con la rotación acordada con el dueño de notificaciones | Dueño de notificaciones | Reinicio escalonado |
| Clave de enlace de verificación de correo (`VERIFICACION_CORREO_CLAVE_ENLACE`, mínimo 32 caracteres, TD-126) | Cada 12 meses o si se expone | Dueño de notificaciones | Reinicio escalonado, con el outbox vacío (los enlaces aún no usados de avisos pendientes se reemiten) |

> La contraseña SMTP ya no es un secreto del backend: pertenece al `.env` del servicio `notificaciones-uco`.
| Token del webhook de Event Grid | 90 días | Dueño de Azure | Reinicio escalonado |
| Secreto del token de consulta del Catálogo de Parámetros | 90 días o la política del Catálogo | Dueño de la integración del Catálogo, con el equipo del Catálogo | Reinicio escalonado |
| API key de festivos | Según el proveedor | Dueño de Azure | No (se lee en caliente) |

Además, **cualquier secreto se rota de inmediato** si aparece en un log, un commit, una captura o un ticket, o si se va
del equipo alguien que lo conocía. El dueño de Azure revisa el calendario al inicio de cada mes; las fechas de
expiración se ponen en el propio secreto de Key Vault (`--expires`) para que Key Vault emita `SecretNearExpiry`.

## 2. Qué pasa en el backend cuando cambia un secreto

1. Se crea una versión nueva del secreto en Key Vault. Los consumidores siempre leen la versión vigente (sin número de
   versión).
2. Key Vault publica `Microsoft.KeyVault.SecretNewVersionCreated` en Event Grid.
3. Event Grid llama al webhook `POST /api/v1/internal/azure-events` con el header `aeg-sas-token`.
   `AzureEventGridWebhookController` pasa el evento a `ProcesarEventoAzureInputPort`; el caso de uso toma el nombre del
   secreto (`data.ObjectName` o el `subject`) y llama a `CatalogInvalidationPort.invalidateSecret`.
4. `CompositeCatalogInvalidationAdapter` invalida esa entrada en la caché de `AzureKeyVaultAdapter` (Caffeine, 50
   entradas, 5 minutos). La lectura siguiente va a Key Vault y trae la versión nueva. Lo prueba
   `RotacionSecretoInvalidacionCacheTest` (con `SecretClient` simulado). `SecretExpired` también invalida.
5. Si el evento no llega, la caché expira sola a los 5 minutos.

Alcance de la invalidación:

- **Secretos en caliente** (API key de festivos): toman la versión nueva tras el paso 4, sin reinicio.
- **Secretos de arranque** (BD, Keycloak, PDP/PEP, MinIO, clave del servicio de notificaciones, webhook): se leen una vez al iniciar la instancia y
  quedan enlazados al pool de conexiones o a los clientes. La invalidación no los cambia: **hay que reiniciar las
  instancias de forma escalonada** (una réplica a la vez, esperando que `/actuator/health/readiness` responda `UP`).
- La caché es local de cada instancia. Event Grid debe entregar a cada instancia o, si no, basta el reinicio escalonado.
  No hay invalidación distribuida.

## 3. Procedimiento general

Requisitos: `az login` con permiso de escritura de secretos sobre el baúl (rol *Key Vault Secrets Officer*), acceso al
sistema dueño de la credencial y una ventana acordada.

1. **Generar** la credencial nueva en el sistema dueño (BD, Keycloak, PDP, MinIO o servicio de notificaciones) **sin retirar la
   anterior**, cuando el sistema permite dos credenciales a la vez.
2. **Guardar** la versión nueva en Key Vault, leyendo el valor desde un archivo temporal y no desde la línea de comandos:
   `az keyvault secret set --vault-name <baul> --name <nombre-del-inventario> --file <archivo-temporal> --expires <fecha>`.
   Borrar el archivo temporal.
3. **Confirmar** en el log del backend que llegó el evento (`Evento Azure recibido: eventType=Microsoft.KeyVault.SecretNewVersionCreated`); el log nunca muestra el valor.
4. **Reiniciar** las instancias de forma escalonada si es un secreto de arranque (tabla 1).
5. **Verificar** el uso real: readiness `UP` (BD), login y alta de usuario (Keycloak/PDP), subida y descarga de un
   soporte (MinIO), un correo de prueba por el servicio de notificaciones, una entrega de Event Grid aceptada (webhook).
6. **Retirar** la credencial anterior en el sistema dueño.
7. **Registrar** fecha, secreto (nombre), responsable y resultado, sin valores.

Rollback: mientras la credencial anterior no se haya retirado (paso 6), se publica otra vez el valor anterior como
versión nueva, sin mostrarlo: `az keyvault secret download --vault-name <baul> --name <nombre> --version <anterior> --file <archivo-temporal>`,
luego `az keyvault secret set ... --file <archivo-temporal>`, borrar el archivo y reiniciar. No sirve deshabilitar la
versión nueva: una lectura sin versión de un secreto cuya última versión está deshabilitada falla.

## 4. Particularidades

| Secreto | Nota |
|---|---|
| Contraseña de BD | SQL Server no admite dos contraseñas por login: crear un login nuevo con los mismos permisos, guardar usuario y contraseña nuevos en el baúl, reiniciar y luego deshabilitar el login anterior. En local la gestiona el repositorio DB. |
| Keycloak / PDP | Regenerar el secreto del cliente en la consola del realm. Si el realm no tiene rotación con secreto doble, la ventana entre el cambio y el reinicio produce fallos de aprovisionamiento (no de login de usuarios): hacerlo fuera de horario. |
| Credencial del PEP | La emite el PDP para la aplicación y ambiente; coordinar con Security Baseline. Con la credencial vieja inválida, el PEP responde 503 (fail-closed). |
| MinIO | Crear la clave de servicio nueva para la cuenta de aplicación, guardar las dos piezas en el baúl, reiniciar y borrar la clave anterior. Nunca usar las credenciales root. |
| Token del webhook | El filtro acepta un solo token. Orden: guardar el token nuevo en el baúl, reiniciar el backend y actualizar el header de entrega en la suscripción de Event Grid. Mientras tanto Event Grid recibe 401 y reintenta (hasta 24 h por defecto), así que no se pierden eventos; tras actualizar la suscripción, confirmar una entrega aceptada. |
| Catálogo de Parámetros | El secreto es el de la identidad de servicio M2M del backend en Security Baseline (`CATALOGO_PARAMETROS_M2M_CLIENT_ID`, INT-004). Generar el secreto nuevo en la consola de Seguridad, guardarlo en el baúl (`asistencias-catalogo-parametros-client-secret`), reiniciar y luego revocar el anterior. Sin secreto, el backend con `catalogoparametros` no arranca; con un secreto revocado o inválido el Catálogo responde error, el backend aplica los valores por defecto (DEC-018) y registra un WARN. |
| Local, test y CI | Usan `local_env`: los secretos vienen de `.env` (fuera de git) o de los secretos del CI. Rotar ahí es editar ese valor y reiniciar. |

## 5. Lo que este runbook no cubre

- Contraseñas de usuarios finales y su recuperación: son de Keycloak y Security Baseline.
- La prueba contra un Key Vault real (SEC-11): `.\mvnw.cmd -Pazure-integration verify` con `az login`; sigue pendiente.

## 6. Credencial de build: GitHub Packages (F12-02)

No es un secreto de ejecución (no está en `SECRETS_INVENTORY.md` ni en el Key Vault): solo se usa para descargar el starter de
MessageUcoLab, que se publica en GitHub Packages (`https://maven.pkg.github.com/CamiloGarcia09/MessageUcolab--Backend`,
servidor `github` del `pom.xml`).

| Dónde | Nombre | Uso |
| :--- | :--- | :--- |
| Secretos de Actions del repositorio | `MESSAGEUCOLAB_PACKAGES_USER`, `MESSAGEUCOLAB_PACKAGES_TOKEN` | `backend-ci.yml` e `integration.yml`: `setup-java` arma el `settings.xml`; el build de la imagen lo recibe como secreto de BuildKit (`--secret id=m2settings`) y no queda en ninguna capa. |
| Secretos de Dependabot del repositorio | `MESSAGEUCOLAB_PACKAGES_TOKEN` | Registro Maven de `.github/dependabot.yml`, para revisar versiones del starter. |
| Equipo de cada desarrollador | `~/.m2/settings.xml` con un servidor `github` | Build local. Nunca dentro del repositorio. |

- **Tipo de token:** personal access token clásico con **solo** `read:packages`, de una cuenta con acceso de lectura al
  repositorio de MessageUcoLab. Sin `repo` ni `write:packages`.
- **Rotación:** cada 90 días o al salir del equipo quien lo emitió. Crear el token nuevo, reemplazar los dos secretos de Actions y
  el de Dependabot, correr el `Backend CI` y revocar el anterior.
- **Si falta o vence:** el build solo falla cuando necesita el starter (`required=false` en el Dockerfile); el error es de
  resolución de la dependencia `messageucolab` (401 de `maven.pkg.github.com`).
