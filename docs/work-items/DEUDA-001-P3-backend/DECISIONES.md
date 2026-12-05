# DEUDA-001 P3 - Decisiones del orquestador

Fecha: 2026-12-05.

1. **TD-125.** La correccion va en produccion: `CatalogoParametrosHttpParameterCatalogAdapter` recibe el ejecutor por constructor
   (constructor nuevo `(HttpClient, properties, tokenProvider, Clock, Executor)`; los constructores actuales delegan con el ejecutor de
   hilos virtuales como valor por defecto, que es el que usa Spring). Razon: la inestabilidad nace del refresco asincrono sobre un
   ejecutor estatico que la prueba no controla. Unico cambio permitido en la prueba existente: el test
   `fallo_sincrono_al_lanzar_el_refresco_conserva_los_valores_y_libera_el_siguiente_intento` construye el adaptador con
   `Runnable::run`. La asercion `times(2)` y las demas quedan identicas. Los dos `Thread.sleep(10)` de esa prueba NO se retiraron: no
   esperan al hilo asincrono sino que dejan vencer el TTL de 1 ms y la gracia de 1 ms del adaptador; quitarlos cambiaria el escenario.
   Si el orquestador quiere eliminarlos debe sustituirlos por un reloj controlable (`Clock`), que el constructor nuevo ya admite.
2. **Pruebas dependientes del entorno (TD-105).** `CalendarioFestivosContrasteIT`, `MessageUcoLabLiveIT` y `AzureCloudIntegrationIT`
   (red externa o variables de entorno sin fixture natural) pasan a `@Tag("live")`, con fallo explicito (`fail`) si falta el entorno, y el
   pom las excluye por defecto de failsafe (lo hace el implementador). `SinAssumptionsEnPruebasArchitectureTest` no tiene excepciones.
   Razon: son verificaciones contra servicios que el gate no controla; omitirlas en silencio oculta regresiones.
3. **Metrica realtime.** `ReactorRealtimeAdapter.TIPOS_NEGOCIO` debe incluir `ALERTA_INASISTENCIA` y no listar
   `ALERTA_RIESGO_INASISTENCIA` ni `ALERTA_PERDIDA_INASISTENCIA`. Razon: estos dos son tipos de correo (`Notificacion.TIPO_*`) y nunca se
   publican por SSE, de modo que la metrica no contaba las alertas. `MetricasNegocioRealtimeTest.la_lista_de_tipos_de_negocio_...`
   fijaba la lista equivocada (error tecnico genuino de la prueba) y se corrigio.
4. **Contrato de BD.** El snapshot `docs/contracts/external/db/DB_BASELINE_CONTRACT.md` se sincroniza con develop de BD (hash
   `384daa6a48c1722fa1d0fa6e19d5a4f1fbb38d37ac43ebff9544d7f6b34c361c`). Ninguna prueba del backend fija el hash anterior.
5. **SESION_CANCELADA al dueno.** Las pruebas de coordinador y receso quedan en el alcance: el implementador publica con los
   estudiantes del grupo como destinatarios.

## Cambios del implementador (fase 04) en pruebas NO congeladas

- `MessageUcoLabCatalogoTest`: los conteos fijos 563 -> 562 (codigos de usuario del catalogo) y 145 -> 144 (alias de `application.yml`) se
  actualizan porque TD-034 retira `ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA` (constante, alias ERR037 y fila del `.psv`). No se relaja ninguna aserción.
- 16 clases `*IT` de TD-105 (`assumeTrue/assumeFalse` -> `assertTrue/assertFalse` con el mismo mensaje): la condicion de datos que antes omitia
  el caso ahora lo hace fallar. Los datos los siembra el gate (`prepare_java_integration_fixture.ps1`: MAINT-003G/H y VAL-PRU-04); donde el gate
  no los tenga se ve como fallo y se corrige con fixture propio.
- `ExternalIdentityLinkJpaRepositoryIT`: se retira la bandera `EXTERNAL_IDENTITY_IT_ALLOW_WRITES` (la BD del gate es desechable).
- `CalendarioFestivosContrasteIT`, `MessageUcoLabLiveIT`, `AzureCloudIntegrationIT`: `@Tag("live")`, `fail(...)` sin entorno; el pom excluye
  `live` por defecto de failsafe (`failsafe.excludedGroups=cuarentena-oleada3,live`).
