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

## Correcciones de la revision independiente (2026-12-05)

Autorizadas por el orquestador sobre pruebas congeladas de TD-CULM001-D-04; se regeneran sus hashes en `TESTS_FROZEN.sha256`.

1. **Depuracion: marcar primero, borrar despues (media).** Hallazgo: con "borrar y luego marcar" un estudiante podia adjuntar el borrador
   entre la consulta y la marca; el objeto ya estaba borrado, el SP respondia `ARC_007` y la solicitud quedaba con un adjunto sin bytes
   (perdida irreversible de evidencia). `DepurarSoportesBorradorUseCaseImpl` ahora llama a `marcarHuerfano` (el SP revalida con UPDLOCK) y
   solo si tiene exito borra el objeto; si la marca se rechaza (`ARC_007`/`ARC_001`) o falla, no se borra nada y cuenta como `fallidos`.
   Si el borrado falla tras marcar se registra ERROR con el id (que es la clave del objeto) y cuenta como fallido; se sigue con el siguiente.
   Prueba `DepurarSoportesBorradorUseCaseImplTest` (congelada): solo cambian las aserciones de orden/efecto
   (`borra_el_objeto_y_luego_marca...` -> `marca_y_luego_borra...`; `si_el_borrado_falla_no_marca...` -> `si_el_borrado_falla_tras_marcar...`;
   en `si_marcar_falla...` el objeto de A ya no se borra) y se agrega `si_la_marca_se_rechaza_nunca_borra_el_objeto...`. Nada mas se relaja.
   **Deuda residual:** si el borrado falla tras marcar queda un objeto huerfano en MinIO (fuga de almacenamiento aceptada). Propuesta
   futura: un SP que liste los soportes `ORPHAN` pendientes de borrado para que el job los barra.
2. **`fechaReferenciaUtc` no se envia (baja).** `consultarVencidos` y `marcarHuerfano` enlazaban `null` sin tipo a un `DATETIME2`; ambos SP
   declaran `@fechaReferenciaUtc DATETIME2(7) = NULL`, asi que se retira el parametro de los `EXEC` y de los `setParameter`/mapa.
   `SoporteBorradorDepuracionJpaTest` (congelada): las dos aserciones `setParameter("fechaReferenciaUtc", null)` pasan a
   `never().setParameter(eq("fechaReferenciaUtc"), any())` (ajuste minimo equivalente); se renombran los dos metodos. `SqlStoredProcedureContractIT`
   (congelada) no se toca: lista los parametros del SP, que no cambian.
3. **Maximo fuera de rango (baja).** `DepuracionSoportesBorradorWiringConfiguration` acota `maximo-por-corrida` a 1..1000 con un WARN en vez de
   tumbar el arranque. El constructor de `DepurarSoportesBorradorUseCaseImpl` conserva su `IllegalArgumentException` porque la prueba
   congelada `valida_sus_argumentos` la exige (0 y 1001); el acotamiento ocurre antes, en el wiring. Prueba nueva
   `DepuracionSoportesBorradorWiringConfigurationTest`.
4. **Errores nativos transitorios (baja).** `registrarBorrador` y `marcarHuerfano` envolvian en `SoporteMetadataRechazadaException` todo
   `ApplicationException`, incluido el 1205/1222 que TD-007 traduce a `ERR_BD_NO_DISPONIBLE` (SERVICE_UNAVAILABLE -> 503 con Retry-After).
   Ahora esa clase (definicion de tipo `SERVICE_UNAVAILABLE`) se relanza sin envolver. Los conflictos nativos (2627/2601/547) siguen siendo
   rechazo definitivo. Pruebas nuevas en `SoporteArchivoJpaRepositoryTest`. Nota: al relanzarse el 503 en el registro, `SubirArchivoUseCaseImpl`
   no compensa el objeto subido (el interbloqueo revierte la fila); queda un objeto huerfano en MinIO, misma deuda residual del punto 1.


## Revisión del orquestador tras el hallazgo 4 (2026-12-05)

Al relanzar sin envolver el 503 transitorio en `registrarBorrador`, `SubirArchivoUseCaseImpl` dejaba de compensar el objeto recién
subido a MinIO (solo compensaba `SoporteMetadataRechazadaException`), lo que creaba huérfanos que antes no existían. Corrección:
el caso de uso captura también `ApplicationException` (el único caso que el adaptador deja pasar sin envolver es la
indisponibilidad transitoria, con ROLLBACK del SP), compensa el objeto y relanza la misma excepción (503 con Retry-After), tanto en
el primer intento como en el reintento. Pruebas nuevas (no congeladas) en `SubirArchivoUseCaseImplTest`, escritas en rojo primero.
El contrato del puerto documenta esta salida.
