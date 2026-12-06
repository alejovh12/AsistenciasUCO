# DEUDA-001 P3 (Backend) - Fase 03 RED

Rama `fix/deuda-001-p3-backend` (base `develop`). Comando general (PowerShell, desde la raiz del worktree):

```powershell
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\jtmp -Djdk.net.hosts.file=C:\jtmp\hosts'
.\mvnw.cmd test -Dtest='<Clase1>,<Clase2>' -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```

Resumen:

| TD | Prueba | Estado hoy |
| :--- | :--- | :--- |
| TD-125 | evidencia de inestabilidad (sin archivo nuevo) | REPRODUCIDA: 1 fallo en 500 repeticiones bajo carga |
| TD-105 | `architecture/SinAssumptionsEnPruebasArchitectureTest` | ROJA: 73 lineas (imports incluidos) |
| TD-069 | `CierreMasivoRcn012IT` | Compila; se ejecuta en el gate de integracion |
| TD-034 | `architecture/CodigoDescripcionSesionRetiradoTest` | ROJA (2 de 2) |
| TD-CULM001-A-03 / TD-076 | `architecture/GoldenPathContractRevisionP3Test` | ROJA 2 de 3 (la tercera, de hash, pasa y debe seguir pasando) |
| TD-CULM001-D-04 | 3 clases nuevas + 2 entradas en `SqlStoredProcedureContractIT` | ROJA por compilacion (clases inexistentes) |
| TD-083 | `CancelarSesionCoordinadorEventoDuenoTest`, `CrearRecesoEventoDuenoTest` | ROJAS (2 de 2) |

## 1. TD-125 (inestabilidad de `fallo_sincrono_al_lanzar_el_refresco_conserva_los_valores_y_libera_el_siguiente_intento`)

Evidencia: se cambio TEMPORALMENTE `@Test` por `@RepeatedTest(n)` (no commiteado, revertido) en
`CatalogoParametrosHttpParameterCatalogAdapterTest`.

- 100 repeticiones sin carga: 0 fallos.
- 500 repeticiones con 16 procesos de CPU en paralelo: **1 fallo** (repeticion 62):
  `TooManyActualInvocations: httpClient.sendAsync(...) Wanted 2 times ... at ...Test.java:389`.

Causa: el adaptador lanza el refresco en `Executors.newVirtualThreadPerTaskExecutor()` (`HILOS_VIRTUALES`) y la prueba usa
`Thread.sleep(10)` y `times(2)`; un refresco previo todavia vivo hace una tercera llamada a `sendAsync` cuando la maquina esta cargada.

Criterio para el implementador: la asercion `verify(http, times(2)).sendAsync(...)` NO cambia. Corregir con ejecutor sincrono
(inyectable en el adaptador, cambio de produccion) o con sincronizacion explicita (latch/`timeout`) esperando el fin de cada refresco
antes de la siguiente accion. Esta correccion toca la prueba existente: la hace el orquestador/implementador con nota en
`DECISIONES.md`; el tester no la aplico. Aceptacion (PLAN 3.1): 50 repeticiones seguidas sin fallo, tambien bajo carga.

## 1b. Decision 2026-12-05 sobre TD-125 (ver `DECISIONES.md`)

La prueba existente ahora construye el adaptador con `new CatalogoParametrosHttpParameterCatalogAdapter(http, props, tokens, Clock.systemUTC(),
Runnable::run)`. RED valido: no compila hasta que exista el constructor
(`no suitable constructor found for CatalogoParametrosHttpParameterCatalogAdapter(HttpClient, ..., Clock, Runnable::run)`).
El implementador agrega el constructor con `Executor` y lo usa en lugar de `HILOS_VIRTUALES`.

## 2. TD-105 (cero `assume*` en `src/test`)

Prueba: `architecture/SinAssumptionsEnPruebasArchitectureTest` (escaneo de fuentes de `src/test/java`, sin comentarios ni literales;
excluye solo su propio archivo). Comando:

```powershell
.\mvnw.cmd test -Dtest=SinAssumptionsEnPruebasArchitectureTest -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```

Salida: `73 uso(s) de Assumptions/assume* en src/test` (18 imports + 55 llamadas), p. ej.
`...secondary\calendar\CalendarioFestivosContrasteIT.java:17`, `:42`.

Inventario (todas son `*IT`, rutas bajo `src/test/java/co/edu/uco/asistenciasuco/infrastructure/adapter/secondary/`). Propuesta general:
una condicion de datos sembrados se resuelve con fixture propio (patron `AttendanceCommandParityFixture`, prefijo y cleanup) o, si el dato
es de catalogo que el esquema siembra siempre, con `fail("...")`/`assertFalse(lista.isEmpty(), "...")`.

| Clase | Lineas (llamada) | Condicion que omite | Propuesta |
| :--- | :--- | :--- | :--- |
| `calendar/CalendarioFestivosContrasteIT` | 42 | sin red hacia calendariosnacionales.com | Es verificacion manual de red externa: sacarla del gate (`@Tag("manual")` excluido o eliminar) o simular el origen con un servidor local; no omitir en silencio |
| `catalog/messageucolab/MessageUcoLabLiveIT` | 65 | faltan variables `APP`/`ENV` | `@EnabledIfEnvironmentVariable` esta tambien prohibido por la regla de omision; pasar a perfil Maven `-Plive` fuera del gate o fallar explicito |
| `persistence/sqlserver/core/EstudianteRepositorySqlServerIT` | 59, 80, 105 | no hay estudiantes / detalle / administrador | fixture propio de estudiante y usuario administrador; administrador sembrado: `fail` |
| `persistence/sqlserver/core/GrupoRepositorySqlServerIT` | 61, 62, 116, 117 | tipos de identificacion, docente, grupo y titular | catalogo de tipos: `fail`; docente/grupo: fixture propio |
| `persistence/sqlserver/jpa/EstudianteAcademicFilterJpaParityIT` | 57, 102 | administrador, contexto academico de estudiantes | administrador: `fail`; contexto: fixture propio |
| `.../jpa/repository/AcademicQueryJpaParityIT` | 98, 112, 126, 136, 152, 158, 171, 180, 201 | periodos, facultades, planes, semestres, horarios, estudiantes en grupo, asignaciones y sesiones "vivas" | un fixture academico propio (periodo, grupo, docente, matricula, sesion) que garantice cada dato; no depender de datos del laboratorio |
| `.../jpa/repository/AsistenciaSesionEstudianteJpaParityIT` | 58, 84, 97 | asistencia con detalle, cabeceras sin detalle, asignaturas vivas | fixture de asistencia propio (replicar `AttendanceCommandParityFixture`) |
| `.../jpa/repository/AuthorizationReportJpaParityIT` | 64, 83, 104, 158 | usuarios, grupos y sesiones vivos | fixture propio de grupo con sesion y usuario |
| `.../jpa/repository/CatalogJpaParityIT` | 93, 174 | mensaje de usuario y parametro vivos | catalogos sembrados por el esquema: `fail` explicito |
| `.../jpa/repository/CoreViewQueriesJpaParityIT` | 69, 100, 124, 253, 401 | sesiones, grupos, usuarios, estudiantes, administrador | fixture propio; administrador: `fail` |
| `.../jpa/repository/EstudianteProgramaJpaParityIT` | 49 | estudiante y programa vivos | fixture propio |
| `.../jpa/repository/ExternalIdentityLinkJpaRepositoryIT` | 48, 53 | `EXTERNAL_IDENTITY_IT_ALLOW_WRITES` y dos usuarios activos | crear los dos usuarios del fixture; la bandera de escritura se reemplaza por BD desechable (el gate ya lo es) o se retira la prueba de escritura del gate |
| `.../jpa/repository/SesionCalendarioSqlServerIT` | 163 | programa del grupo sin coordinador | el fixture asigna coordinador propio o `fail` |
| `.../jpa/repository/SesionCancelacionFestivosSqlServerIT` | 122, 140, 167, 198 | estudiantes activos, perfil DOCENTE en RBAC, administrador | estudiantes: fixture; RBAC: `fail` con mensaje (H-03: depende de Seguridad); administrador: `fail` |
| `.../jpa/repository/SesionGrupoCommandsSpParityIT` | 190, 207, 210, 227, 240, 255 | asignatura/periodo, coordinador, tipo de identificacion | catalogos: `fail`; coordinador: fixture |
| `.../jpa/repository/SesionSolicitudSqlServerIT` | 140, 201 | motivos de cancelacion, programa con coordinador | catalogo: `fail`; coordinador: fixture |
| `.../jpa/repository/SesionesEstudianteAcotadasSqlServerIT` | 53, 106, 119 | estudiante con 2+ sesiones, sesiones ajenas, grupo con 3+ sesiones | fixture propio con las sesiones |
| `.../jpa/repository/SesionesProcedenciaPaginaMultigrupoSqlServerIT` | 48, 83 | dos grupos con sesiones, sesiones canceladas | fixture propio (dos grupos y una sesion cancelada) |

Nota para el implementador: agregar fixtures propios reutilizables a `src/test` es codigo de prueba nuevo y esta permitido; lo que
queda prohibido es modificar las pruebas congeladas de esta fase.

### 2b. Clases `live` (decision 2026-12-05)

Prueba: `architecture/PruebasLiveEtiquetadasArchitectureTest` (toda clase `*IT` que lea `System.getenv` o cree `HttpClient`, y las tres del
inventario, debe llevar `@Tag("live")` y contener `fail(`). RED hoy:
`AzureCloudIntegrationIT: falta @Tag("live")`, `CalendarioFestivosContrasteIT: falta @Tag("live")` y sin `fail(`,
`MessageUcoLabLiveIT: falta @Tag("live")`. Quedan como `live`: `CalendarioFestivosContrasteIT`, `MessageUcoLabLiveIT`, `AzureCloudIntegrationIT`.
El implementador: etiquetar, cambiar su `assume*` por `fail(...)` y excluir `live` por defecto de failsafe en el `pom.xml`.
`ExternalIdentityLinkJpaRepositoryIT` no es live: su bandera de escritura se retira y se crean los dos usuarios del fixture.

## 3. TD-069 (`CierreMasivoRcn012IT`)

Archivo: `.../sqlserver/jpa/repository/CierreMasivoRcn012IT.java` (`@Tag("integration")`, perfil `-Pintegration`). Fixture propio por
`JdbcTemplate` (replica de `GestioAsistenciaDB/test/fixtures/culm001_c_cierre_fixture.sql`): periodo terminado (fin = hoy - 2), grupo,
docente, tres matriculas activas, tres sesiones con toma cerrada y falta SJC para dos matriculas (100 % por horas). Llama
`CierrePeriodoCommandPort.ejecutarCierreMasivoPeriodo` y exige `ConflictException` con codigo `RCN_012`, matriculas siguen activas,
periodo sin `fechaCierreUtc` y cero revisiones creadas. Sin `assume*`: datos sembrados que falten hacen `fail(...)`. Limpieza en `@AfterEach`.

Estado: COMPILA (`.\mvnw.cmd test-compile`). NO se ejecuto contra BD: no hay una BD desechable lista para esta rama (no se tocaron
contenedores del laboratorio). Se ejecutara en el gate de integracion (`mvnw clean verify -Pintegration` contra BD desechable con el
esquema de la rama de BD, motor de alertas habilitado `ALERTA_INASISTENCIA/HABILITADA=true`). Riesgo: las columnas del fixture se
copiaron del fixture SQL de BD sin ejecutarlas desde Java; un desajuste se vera como error de SQL en `@BeforeEach` y se corrige en la
prueba (error tecnico genuino) con nota en `DECISIONES.md`.

## 4. TD-034

Prueba: `architecture/CodigoDescripcionSesionRetiradoTest` (2 metodos).

```powershell
.\mvnw.cmd test -Dtest=CodigoDescripcionSesionRetiradoTest -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```

Salida: `ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA debe retirarse de SesionErrorCode` y
`Referencias ... en src/main: SesionErrorCode.java:13, application.yml:405`.

Implementador: quitar la constante de `SesionErrorCode` y la entrada `"[ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA]": ERR037` de
`application.yml`. Tambien existe la fila de datos `ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA|ERR037|...` en
`src/test/resources/messageucolab/catalogo-mensajes-usuario.psv:410` (dato de fixture del catalogo, no una prueba): retirarla con la
constante si alguna paridad catalogo/enum la exige; ese `.psv` NO debe incluirse en `TESTS_FROZEN.sha256`.

## 5. TD-CULM001-A-03 y TD-076 (contrato congelado)

Prueba: `architecture/GoldenPathContractRevisionP3Test` (3 metodos): fila de `VALIDATION_ERROR` 400 con `SES_017` en la seccion G;
una linea que nombre `horasDictadas`, el consolidado y "horas dictadas por grupo"; el `.sha256` coincide con el contrato.
RED previo al cambio (2 de 3 fallan, el de hash pasa). Fase 02 aplicada en un commit aparte `docs(contracts)`; ver el hash nuevo al final.

Comando: `.\mvnw.cmd test -Dtest=GoldenPathContractRevisionP3Test -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true`.

Hallazgo para Infra: la copia congelada en `AsistenciasUCO-Infra/docs/contracts/openapi/BACKEND_GOLDEN_PATH_CONTRACT.md` (+ `.sha256`)
debe actualizarse con el contenido y el hash nuevos.

## 6. TD-CULM001-D-04 (depuracion de soportes en borrador)

Pruebas (no compilan hasta que existan las clases; RED valido). Salida de `.\mvnw.cmd test-compile`:
`package ...archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort does not exist`,
`package ...secondaryports.storage.SoporteBorradorDepuracionPort does not exist`,
`DepuracionSoportesBorradorScheduler cannot find symbol`, `SpSoporteBorradorVencidoEntity cannot find symbol`.

Clases/puertos que debe crear el implementador (arquitectura hexagonal):

| Capa | Clase | Contrato fijado por las pruebas |
| :--- | :--- | :--- |
| application primary | `application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort extends InteractorWithoutInputWithReturn<Resultado>` | `record Resultado(int vencidos, int depurados, int fallidos)` anidado |
| application | `...depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase` (interfaz) y `...usecase.impl.DepurarSoportesBorradorUseCaseImpl(SoporteBorradorDepuracionPort, FileStoragePort, int maximoPorCorrida)` | `maximoPorCorrida` fuera de 1..1000 -> `IllegalArgumentException`; puertos nulos -> `NullPointerException`; una consulta por corrida con `consultarVencidos(maximo)`; por cada vencido (maximo `maximoPorCorrida` aunque el puerto devuelva mas) `marcarHuerfano(id)` PRIMERO y, solo si tuvo exito, `FileStoragePort.delete(id.toString())` SIEMPRE (sin `exists`); `ObjectNotFoundException` al borrar = borrado; otro `StorageException` tras marcar = ERROR (objeto huerfano en MinIO), `fallidos++`, sigue; un fallo al marcar = no borra, `fallidos++`, sigue |
| application secondary | `application.secondaryports.storage.SoporteBorradorDepuracionPort` | `List<SoporteBorradorVencido> consultarVencidos(int maximoRegistros)`; `void marcarHuerfano(UUID idArchivoSoporte)`; `record SoporteBorradorVencido(UUID idArchivoSoporte, UUID usuarioPropietario, Instant fechaRegistroUtc)` anidado |
| infrastructure secondary | `SoporteArchivoJpaRepository implements SoporteBorradorDepuracionPort` (mismo repositorio existente: no agregar un `*JpaRepository` nuevo, para no alterar `JpaRepositoryBeanUniquenessTest`) | `EXEC dbo.usp_consultar_soportes_borrador_vencidos @idCorrelacion, @fechaReferenciaUtc (null), @maximoRegistros` via `createNativeQuery(sql, SpSoporteBorradorVencidoEntity.class)`; `EXEC dbo.usp_marcar_soporte_huerfano @idArchivoSoporte, @idCorrelacion, @fechaReferenciaUtc (null)` via `JpaProcedureExecutor`; rechazo de negocio (`ARC_007`, `ARC_001`) -> `SoporteMetadataRechazadaException`; fallo tecnico -> `SoporteMetadataNoDisponibleException` (mismo criterio que `registrarBorrador`) |
| infrastructure entity | `infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteBorradorVencidoEntity` | campos `UUID idArchivoSoporte`, `UUID usuarioPropietario`, `LocalDateTime fechaRegistroUtc` (se convierte a `Instant` UTC sin perder `DATETIME2(7)`); constructor sin argumentos |
| infrastructure primary | `infrastructure.adapter.primary.scheduler.DepuracionSoportesBorradorScheduler extends AbstractDaemonScheduler(DepurarSoportesBorradorInputPort, Duration retardoInicial, Duration tick)` | patron de `EvaluacionAlertasInasistenciaScheduler` (correlacion propia por pasada, sin propagar excepciones); `tick` cero o negativo -> `IllegalArgumentException`; argumentos nulos -> NPE |
| wiring | bean del caso de uso y del scheduler (configuracion de `infrastructure/config`), parametros: maximo por corrida y periodicidad; el plazo de 7 dias vive en la BD (`ARCHIVO/DIAS_DEPURACION_BORRADOR`) | fuera de las pruebas; ArchUnit: `application` sin dependencias de `infrastructure` ni de `primaryports.dto` en los casos de uso; si se agregan puertos nuevos a `@MockitoBean`, usar `extraInterfaces` |

`SqlStoredProcedureContractIT`: se agregaron las entradas de `usp_consultar_soportes_borrador_vencidos`
(`@idCorrelacion uniqueidentifier`, `@fechaReferenciaUtc datetime2`, `@maximoRegistros int`) y `usp_marcar_soporte_huerfano`
(`@idArchivoSoporte uniqueidentifier`, `@idCorrelacion uniqueidentifier`, `@fechaReferenciaUtc datetime2`), tomadas de los SP en la rama
de BD (P1). Se verifican en el gate de integracion contra una BD con el esquema de P1. Rutas/access-catalog: no hay endpoint nuevo.

## 7. TD-083 (eventos SSE al usuario dueno)

Mecanismo: el canal SSE del usuario (`LocalSseRealtimeStreamGateway.subscribeUsuario`) entrega a un usuario que solo es estudiante
unicamente eventos que lo nombran en `destinatariosUsuario` y cuyo tipo admite `Audiencia.DESTINATARIO` (`RealtimeAudienciaPolicy`). Es
el canal del toast global (en cualquier pantalla). El canal de grupo solo llega a quien tiene abierta la pantalla de ese grupo.

| Evento del brief | Se emite | Llega al dueno | Evidencia |
| :--- | :--- | :--- | :--- |
| `RECLAMO_ASISTENCIA_RESUELTO` | si (`ResolverSolicitudRevisionAsistenciaUseCaseImpl`) | SI: destinatarios = estudiante y docente | `ResolverSolicitudRevisionAsistenciaEventoTest.publica_el_evento_al_estudiante_y_al_docente_con_solo_ids`; `RealtimeAudienciaPolicyH39Test` |
| `ESTUDIANTE_RETIRADO` | si (`RetirarEstudianteGrupoUseCaseImpl`) | SI: estudiante y titular | `RetirarEstudianteGrupoEventoTest`; `RealtimeAudienciaPolicyH39Test` |
| `ALERTA_RIESGO_INASISTENCIA` / `ALERTA_PERDIDA_INASISTENCIA` | NO existen como eventos SSE: son tipos de CORREO (`Notificacion.TIPO_*`). El evento SSE es `ALERTA_INASISTENCIA` con `payload.tipo` = codigo del tipo (riesgo/perdida) y `porcentajeInasistencia`/`umbral` | SI: `RealtimeEvent.paraDestinatarios(..., Set.of(idUsuarioEstudiante))` (`AvisoAlertasInasistenciaService`) | `AlertaInasistenciaUseCasesTest` (lineas 96-119), `RealtimeAudienciaPolicyAmbitoTest`, `CanalUsuarioRealtimeTest:100` |
| `SESION_CANCELADA` cancelada por el docente | si | SI: `paraDestinatarios(..., usuarios)` (`CancelarSesionUseCaseImpl:176`) | `CancelarSesionUseCaseImplTest`, `RealtimeAudienciaPolicyH39Test` |
| `SESION_CANCELADA` por el coordinador (`CancelarSesionCoordinadorUseCaseImpl:133`) | si | **NO**: `RealtimeEvent.of(...)` sin destinatarios | RED: `CancelarSesionCoordinadorEventoDuenoTest` (`destinatarios actuales: []`) |
| `SESION_CANCELADA` por receso (`CrearRecesoAcademicoUseCaseImpl:195`) | si | **NO**: `RealtimeEvent.of(...)` | RED: `CrearRecesoEventoDuenoTest` (`Debe nombrar al estudiante del grupo`) |
| `SESION_CANCELADA` al rechazar una solicitud de sesion (`RechazarSolicitudSesionUseCaseImpl:135`) | si | NO, pero no aplica: la sesion nunca estuvo visible para estudiantes (solicitud pendiente) y sus correos solo van al docente | sin prueba |

Correccion esperada (implementador): publicar con `RealtimeEvent.paraDestinatarios(...)` incluyendo los `idUsuario` de estudiantes ya
disponibles en cada caso de uso (coordinador: destinatarios de `consultarDestinatariosSolicitud` de tipo estudiante; receso: filas
`ROL_ESTUDIANTE` del grupo del evento). `RealtimeAudienciaPolicy` ya admite `DESTINATARIO` para `SESION_CANCELADA`.

Decision 2026-12-05 (en alcance, ROJA): `MetricasNegocioRealtimeTest.la_lista_de_tipos_de_negocio_cubre_tomas_qr_reclamos_sesiones_y_alertas` ahora exige `ALERTA_INASISTENCIA` en `TIPOS_NEGOCIO` y que no esten `ALERTA_RIESGO_INASISTENCIA`/`ALERTA_PERDIDA_INASISTENCIA`. Antecedente: `ReactorRealtimeAdapter.TIPOS_NEGOCIO` lista `ALERTA_RIESGO_INASISTENCIA` y
`ALERTA_PERDIDA_INASISTENCIA` (nombres que no se publican por SSE) y omite `ALERTA_INASISTENCIA`, por lo que la metrica
`asistencias_negocio_eventos_total` no cuenta las alertas. `MetricasNegocioRealtimeTest:55` fija la lista actual; corregirlo exige
decision del orquestador (la prueba existente tendria que cambiar).

## 8. Matriz HU

`python -X utf8 -I scripts/testing/matriz_hu_pruebas.py --write` ejecutado: `docs/testing/MATRIZ_HU_PRUEBAS_BACKEND.md` actualizada.
Si el implementador agrega pruebas, debe regenerarla.

## 9. Hash del contrato

`docs/contracts/BACKEND_GOLDEN_PATH_CONTRACT.md` actualizado (fila `SES_017` en la tabla G, nota "Nota Consolidado (TD-076)" y `last-reviewed` 2026-12-05).

- SHA-256 anterior: `5c0766555680eba1b87a8dd8b5f0b65f4cc641a9c43ec3a73d27f90cd45431c1`
- **SHA-256 nuevo: `e11315aadabe7de8d77e718f9befe04dc06c0f5db252c2ea3d5356f5b62a2c63`** (ya en `BACKEND_GOLDEN_PATH_CONTRACT.sha256`).
- Ningun otro archivo del repositorio fija el hash anterior. Infra debe copiar el contrato y la firma.

## 10. No hecho en esta fase

- `TESTS_FROZEN.sha256` (lo genera el orquestador).
- TD-007 (clasificador por codigo): va despues de P2.

## 11. Contrato de BD sincronizado

Commit `docs(contracts): sincronizar DB_BASELINE_CONTRACT con DEUDA-001 P1`: snapshot y `.sha256` con `384daa6a48c1722fa1d0fa6e19d5a4f1fbb38d37ac43ebff9544d7f6b34c361c`; PROVENANCE actualizado. Ninguna prueba ni script del backend fijaba el hash viejo (`45e48c5a...`), por lo que no hay prueba de contrato que ajustar.
