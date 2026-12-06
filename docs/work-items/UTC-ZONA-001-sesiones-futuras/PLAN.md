# PLAN — UTC-ZONA-001: hora local y zona IANA de las sesiones futuras

## Origen y decisión

- Video del asesor (2026-12-06): los eventos pasados se guardan como instante UTC y se muestran en la zona del usuario; los
  eventos **futuros con lugar** se guardan como **hora local + nombre de zona IANA** (nunca un desfase), para recalcular el
  instante si cambian las reglas de la zona; las horas que no existen o se repiten (DST) se detectan.
- John eligió el 2026-12-06 la opción "Corregir pantalla UTC + zona en futuras" (BD + backend + frontend).
- Informe de partida: `informes/AUDITORIA_FILTROS_PAGINACION_UTC_2026-12-06.md` (carpeta del proyecto).

## Alcance backend

- Sin cambios de contrato HTTP ni de SP existentes. `dbo.Sesion` y sus SP siguen congelados (DB-GP-001).
- Nuevo job diario del servidor `RecalculoSesionesFuturasZonaScheduler` (patrón `AbstractDaemonScheduler`, como
  `CargaFestivosScheduler`): cada pasada abre su correlación y llama a `dbo.usp_recalcular_sesiones_futuras_zona`
  (BD, migración 107, rama homónima `feat/utc-zona-sesiones-futuras`).
- Arquitectura hexagonal: `RecalcularSesionesFuturasZonaInputPort` → `RecalcularSesionesFuturasZonaUseCaseImpl` →
  `SesionHorarioLocalRepositoryPort` → `SesionHorarioLocalJpaRepository` (EXEC nativo, columnas por nombre).
- Propiedades: `app.sesiones.recalculo-zona.retardo-inicial` (`PT10M`) y `app.sesiones.recalculo-zona.tick` (`PT24H`),
  variables `SESIONES_RECALCULO_ZONA_RETARDO_INICIAL` y `SESIONES_RECALCULO_ZONA_TICK`.

## Qué hace la BD (resumen; detalle en el CONTRACT del repo de BD)

1. Captura, para cada sesión futura sin tomas, asistencias ni cancelación, su hora local y la zona institucional
   (`TIEMPO/ZONA_HORARIA_IANA` y `TIEMPO/ZONA_HORARIA_SQLSERVER`) en `dbo.SesionHorarioLocal`.
2. Si la sesión se reprogramó, vuelve a capturar la hora local desde el instante nuevo.
3. Recalcula el instante UTC desde la hora local con las reglas vigentes de la zona; si cambió, actualiza `dbo.Sesion`
   (reafirmando `procedenciaTemporal`) y audita `SESION_RECALCULADA_ZONA`. Una hora local que no existe (salto DST) no se
   aplica.
4. Devuelve las sesiones recalculadas; el backend solo registra cuántas fueron.

## Fuera de alcance

- Pantallas de creación de sesión (siguen enviando el instante UTC, como hoy).
- Paginación en servidor (decisión D2 pendiente de John).
