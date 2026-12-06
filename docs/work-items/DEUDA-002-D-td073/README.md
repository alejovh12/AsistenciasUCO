# DEUDA-002 paquete D: TD-073 (recursos huérfanos en el PDP) y verify-decisions

Fecha: 2026-12-05. Rama `fix/deuda-002-td073-pdp`. Alcance: `infra/security-baseline/scripts/` y su documentación.

## 1. Borrado de recursos huérfanos

- **La API del PDP sí permite borrar recursos:** `DELETE /api/v1/applications/{applicationId}/resources/{resourceId}`.
  Evidencia: el contrato que consume la consola oficial del componente
  (`Complementos/Seguridad/security-ui/src/security-api.ts`, método `deleteResource`; README de `security-ui`: "Recursos:
  crear, editar ruta/método y eliminar"; `securityBaseline-vue/src/api/index.ts` y su prueba). La respuesta real en el
  laboratorio fue 200/204 en los 56 borrados; el PDP puede rechazar el borrado de un recurso con roles asociados, y el
  comando lo informa sin abortar.
- **Comando nuevo:** `provision_asistencias.py prune-resources [--apply]`. Sin `--apply` solo lista (`BORRARIA ...`).
  Selección (función pura `select_prunable_resources`): recursos de `asistencias-uco` que no están en
  `access-catalog.json` y que ningún rol conocido tiene concedidos. Con `--apply` borra y relee el PDP.
- **Cifras en el laboratorio (PDP de Seguridad):**

| Momento | Recursos huérfanos | missing_resources | extra_grants | clean |
| :--- | ---: | ---: | ---: | :--- |
| Antes (`verify`) | 56 | 0 | 0 | true |
| `prune-resources` (lista) | 56 candidatos | | | |
| `prune-resources --apply` | 56 borrados, 0 rechazados | | | |
| Después (`verify`) | 0 | 0 | 0 | true |

## 2. Causa y arreglo de `verify-decisions`

- **Síntoma:** `RuntimeError: login sin código de autorización (HTTP 200)` al pedir tokens de `TEST_USERS`.
- **Causa:** el flujo PKCE de `spa_token.py` es correcto (mismo cliente `asistencias-uco-spa` y mismos usuarios que
  `Get-SpaToken.ps1`). Fallaba la **contraseña**: `lab.env` guarda por usuario (`LAB_USER_UCO_*_PASSWORD`) la que dejó
  `users`, pero `dataset-users` restableció después las cuentas `uco-*` a la contraseña común del conjunto de datos
  (la que usa la suite E2E vía `E2E_PASSWORD`). Con `uco-decano`, `uco-coordinador` y `uco-estudiante` la de `lab.env`
  estaba obsoleta; Keycloak devuelve de nuevo el formulario de login (HTTP 200, sin `code`). `uco-administrador` y
  `uco-docente` aceptaban ambas.
- **Arreglo:** `password_candidates`/`user_access_token` prueban primero la contraseña común (variable de entorno
  `ASISTENCIAS_DATASET_PASSWORD`, nunca literal en el código) y después la de `lab.env`; si ninguna sirve, el error
  nombra al usuario. Además `pep_decision` reintenta hasta 3 veces ante timeout del PEP.
- **Resultado:** `verify-decisions` con `ASISTENCIAS_DATASET_PASSWORD` definida: 1267 decisiones, 0 fallos, clean=true.
  Ninguna decisión ALLOW/DENY discrepó del catálogo; el catálogo no se tocó.
- Nota operativa: durante la verificación el laboratorio estuvo pausado (contenedores `Paused`, por otro paquete) y
  Keycloak dio timeouts; se esperó a que volviera. No es causa del HTTP 200.

## 3. Pruebas

`python -X utf8 -I -m unittest discover -s infra/security-baseline/scripts -p "test_*.py"` (75 pruebas, OK), con
`test_provision_asistencias.py` nuevo (selección de recursos y orden de contraseñas).
