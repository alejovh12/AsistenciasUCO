# DEUDA-002 C (TD-130, backend): decisiones

1. **Puerto nuevo `SoporteHuerfanoBorradoPort`** (en vez de ampliar `SoporteBorradorDepuracionPort`): las pruebas de DEUDA-001 P3 mockean el puerto existente y siguen intactas. Lo implementa el mismo `SoporteArchivoJpaRepository` (sin repositorio nuevo, para no alterar `JpaRepositoryBeanUniquenessTest`).
2. **Constructor de 3 argumentos conservado** (con un puerto nulo interno que no reintenta ni registra) y `Resultado` con constructor de 3 valores que pone en cero los de reintento. El bean de produccion usa el de 4 argumentos; `DepuracionSoportesBorradorWiringConfiguration` conserva la sobrecarga de 3 argumentos porque su prueba de DEUDA-001 la invoca (no es @Bean: Spring prohibe @Bean sobrecargados y la IT lo detecto; solo el de 4 argumentos es bean).
3. **Orden de la pasada**: borradores vencidos (marcar huerfano, borrar objeto, registrar borrado) y despues huerfanos pendientes que entrega la BD. Los ids ya intentados en la pasada se excluyen para no borrar dos veces. El objeto inexistente cuenta como borrado.
4. **Aislamiento de fallos**: cada elemento atrapa su `RuntimeException` (WARN al marcar o registrar, ERROR si falla el borrado, con id y clave del objeto, que es el id); un fallo de la consulta de pendientes se registra y no tumba la pasada. La consulta de vencidos conserva su comportamiento (propaga al scheduler).
5. **Duplicacion**: `marcarHuerfano` y `marcarObjetoBorrado` comparten el metodo privado `marcarSoporte`.
6. Contrato con hash: sin cambios en el backend (el contrato OpenAPI no cambia; son SP internos).
