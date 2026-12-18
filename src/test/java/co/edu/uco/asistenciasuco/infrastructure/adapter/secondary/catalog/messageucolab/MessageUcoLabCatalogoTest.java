package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.messageucolab;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Consistencia entre el catalogo de usuario (fixture generado desde el seed), los alias de {@code application.yml} y los
 * limites vigentes de MessageUcoLab (codigo 1..10 alfanumerico, titulo 10..50). No necesita el componente levantado.
 */
class MessageUcoLabCatalogoTest {

    private record Fila(String canonico, String remoto, String tipo, String categoria, String titulo, String contenido) { }

    private static List<Fila> catalogo() throws Exception {
        try (var in = MessageUcoLabCatalogoTest.class.getResourceAsStream("/messageucolab/catalogo-mensajes-usuario.psv")) {
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                    .filter(l -> !l.isBlank() && !l.startsWith("#"))
                    .map(l -> l.split("\\|", 6))
                    .map(c -> new Fila(c[0], c[1], c[2], c[3], c[4], c[5]))
                    .toList();
        }
    }

    static Map<String, String> aliasesDeApplicationYml() {
        final YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));
        final Properties props = yaml.getObject();
        final Pattern clave = Pattern.compile("^app\\.providers\\.messageucolab\\.code-aliases\\.?\\[(.+)]$");
        final Map<String, String> aliases = new TreeMap<>();
        for (final String name : props.stringPropertyNames()) {
            final Matcher m = clave.matcher(name);
            if (m.matches()) {
                aliases.put(m.group(1), props.getProperty(name));
            }
        }
        return aliases;
    }

    private static String sinSimbolos(final String canonico) {
        return canonico.replaceAll("[^A-Za-z0-9]", "");
    }

    @Test
    void el_catalogo_trae_los_590_codigos_de_usuario_de_los_seeds() throws Exception {
        // SES-GEN-01: + HOR_006..HOR_014, ASI_013, ASI_014, PER_010, PER_011 y VAL_APP_076 (migraciones 57 y 59 de BD).
        // HU074: + ASI_011 y ASI_012 de confirmacion; ASI_009/ASI_010 conservan el codigo con el significado de migracion 58.
        // CULM-001 A.1: - SIG_001..SIG_015 y ERR_SOLICITUD_MATRICULA_NO_IMPLEMENTADA (seeds 23 y 04 retirados).
        // CULM-001 A.2: + SES_017, REV_006, REV_007, REV_008, DEC_002 y DEC_003 (seed 33_culm001_a_mensajes).
        // VAL-oleada3 MSG-03: regenerado desde todos los seeds (291 que ya estaban en la BD) + 107 de MSG-05 (seed 62).
        // VAL-pendientes-rea-msg: + 94 ERR_* (93 de la deuda MSG-03 + ERR_ANTIVIRUS_NO_DISPONIBLE, seed 63 / migracion 42).
        // DEC-073: + VCE_008, SES_028, ASI_008, ERR_CODIGO_GRUPO_INVALIDO y ERR_RESPUESTA_RECLAMO_LONGITUD_INVALIDA (seed 64 / migracion 43).
        // DEC-074: - CMA_001..CMA_015 (se retiro la carga masiva, migracion 44 de BD).
        // IDENT-002: + VCE_009, ACT_001 y ACT_002 (seed 65 / migracion 46; el fixture se regenero en VAL-oleada9).
        // VAL-oleada9 REA-02: + ERR_ALMACENAMIENTO_NO_DISPONIBLE (seed 63 / migracion 47).
        // FIX-CIERRE-002: + PER_007 (seed 17 / migracion 48 de BD; el fixture se regenero con build-message-catalog.py).
        // VAL-pendientes-john PRU-15: + PER_008 y PER_009 (seed 17 / migracion 49 de BD; filas con el formato de build-message-catalog.py).
        // ATA D7: + CAL_001 (seed 68 / migracion 52 de BD: rango invalido del calendario de sesiones).
        // MEJORAS-SERGIO-2026-11-18: - DOC_004 y ERR_TIPO_VINCULACION_INVALIDO (se retiro el tipo de vinculacion, migracion 56 de BD).
        // HU074: + ASI_009, ASI_010, ASI_011 y ASI_012 (migracion 58 de BD; filas con el formato de build-message-catalog.py).
        // DEC-076: + PER_010 (seed 17 / migracion 61 de BD: grupo nuevo en un periodo que ya termino).
        // Migracion 63 de BD: + EST_007, EST_008 y EST_009 (semestre actual del estudiante en el programa).
        // SES-GEN-01 (migracion 64 de BD): + ASI_013, ASI_014, PER_011, VAL_APP_076 y HOR_006 a HOR_014; PER_010 sigue siendo un solo codigo.
        // REA-02 (revision final P3, migracion 67 de BD): + ERR_BD_NO_DISPONIBLE (ERR122).
        // DEC-081 (migracion 68 de BD): + REC_001..REC_011 (receso academico; todos caben en 10 caracteres, sin alias).
        // Revision final P3 (seed 73 de BD): + PER_012 (periodos solapados), EST_010 y EST_011 (matricula manual con programa comun).
        // P3 F5 (migracion 71 y seed 74 de BD): - NTF_006, NTF_007 y NTF_009 (plantillas y cola salen al Servicio de Notificaciones);
        // + ERR_NOTIFICACIONES_NO_DISPONIBLE (ERR123), OK_* de confirmacion y RPT_ASISTENCIA_* (rotulos del Excel).
        // E2E paquete B (seed 77 / migracion 78 de BD): + SES_029, SES_030 y SES_031 (sesion extraordinaria pasada, demasiado larga o solicitud vencida).
        // Ademas el fixture quedo al dia con los seeds: MQR_008 (DEC-078), HOR_* y ERR_BD_NO_DISPONIBLE ya existian en la BD.
        // E2E 2026-11-30 paquete A (seed 79 de BD): + GRUP_004 (codigo de grupo repetido) y MQR_009 (matricula por codigo apagada).
        // E2E-C (H-41, seed 82 de BD): + MQR_010 (bloqueo del PIN de matricula).
        // E2E paquete G (H-53, seed 85 de BD): + CTA_001, CTA_002 y CTA_003 (etiqueta institucional del estado de la cuenta).
        // E2E Medias (H-31, seed 87 / migracion 87 de BD): + PLA_007 (INP del plan fuera de formato o de rango).
        // E2E 2026-12-10 P1 (seed 92 / migracion 112 de BD): + PER_013, FAC_003, FAC_004 y PROG_009.
        // Cierre pre-pruebas 2026-12-04 (seed 88 / migracion 96 de BD): + DEC_021, COO_004, COO_005 (TD-093) y RTM_001 (TD-104);
        // el fixture quedo al dia con los seeds: PRM_013 a PRM_017 (INT-004) ya existian en la BD.
        // E2E P2 (seed 92 / migraciones 116 y 117 de BD): + TOM_013, SES_034 a SES_038 y REV_030 a REV_032.
        // Catalogo completo 2026-12-17 (fixture al dia con los seeds de develop): + ARC_007, ARC_008, CAT_001 a CAT_009, SES_032 y
        // SES_033. ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA sigue en el seed 63 pero el generador la omite (retirada en TD-034).
        assertEquals(590, catalogo().size());
    }

    @Test
    void todo_codigo_remoto_cumple_el_limite_y_es_unico() throws Exception {
        final Set<String> vistos = new HashSet<>();
        for (final Fila f : catalogo()) {
            assertTrue(f.remoto().matches("[A-Za-z0-9]{1,10}"), f.canonico() + " -> " + f.remoto());
            assertTrue(vistos.add(f.remoto()), "codigo remoto repetido: " + f.remoto());
        }
    }

    @Test
    void todo_titulo_cumple_10_a_50_y_conserva_el_nombre_canonico() throws Exception {
        for (final Fila f : catalogo()) {
            assertTrue(f.titulo().length() >= 10 && f.titulo().length() <= 50, f.canonico() + ": " + f.titulo().length());
            assertTrue(f.titulo().startsWith(f.canonico()), f.canonico() + " no esta en el titulo: " + f.titulo());
        }
    }

    @Test
    void los_alias_de_application_yml_son_exactamente_los_codigos_que_no_caben_en_diez_caracteres() throws Exception {
        final Map<String, String> esperados = new TreeMap<>();
        for (final Fila f : catalogo()) {
            if (sinSimbolos(f.canonico()).length() > 10) {
                esperados.put(f.canonico(), f.remoto());
            }
        }

        // CULM-001 A.1: - ERR_SOLICITUD_MATRICULA_NO_IMPLEMENTADA (ERR021 queda libre, no se renumera).
        // VAL-pendientes-rea-msg: + 94 ERR_* (ERR025..ERR118; los 26 anteriores conservan su codigo remoto).
        // DEC-073: + ERR_CODIGO_GRUPO_INVALIDO (ERR119) y ERR_RESPUESTA_RECLAMO_LONGITUD_INVALIDA (ERR120).
        // VAL-oleada9 REA-02: + ERR_ALMACENAMIENTO_NO_DISPONIBLE (ERR121).
        // MEJORAS-SERGIO-2026-11-18: - ERR_TIPO_VINCULACION_INVALIDO (ERR109 queda libre, no se renumera).
        // REA-02 (revision final P3): + ERR_BD_NO_DISPONIBLE (ERR122).
        // P3 F5 (seed 74): + ERR_NOTIFICACIONES_NO_DISPONIBLE (ERR123), OK_* con codigo largo (SUC004..SUC009) y RPT_ASISTENCIA_* (INF001..INF014).
        // P3 regresion D2 (seed 74, migracion 72): + RPT_ASISTENCIA_ESTADO_CANCELADA (INF015).
        assertEquals(145, esperados.size());
        assertEquals(esperados, aliasesDeApplicationYml());
    }

    @Test
    void el_mapeador_con_los_alias_reales_resuelve_cada_codigo_al_remoto_del_catalogo() throws Exception {
        final MessageUcoLabCodeMapper mapper = new MessageUcoLabCodeMapper("MSG_", aliasesDeApplicationYml());

        for (final Fila f : catalogo()) {
            assertEquals(Optional.of("MSG_" + f.remoto()), mapper.toRemoteCode(f.canonico()), f.canonico());
        }
    }
}
