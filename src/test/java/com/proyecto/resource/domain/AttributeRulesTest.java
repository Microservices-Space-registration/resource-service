package com.proyecto.resource.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AttributeRulesTest {

    @Nested
    class Claves {

        @ParameterizedTest
        @ValueSource(strings = {"a", "proyector", "Pizarra_2", "con-guion", "123", "_", "-"})
        void clavesSeguras(String key) {
            assertThat(AttributeRules.isValidKey(key)).isTrue();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "con espacio", "a.b", ".", "$ne", "$where", "a$b", "$", "a\nb", "a\n", "ñandú",
                "x/y", "x[0]", "x\u0000y", "{\"$gt\":1}", "__proto__ ", "\\"})
        void clavesQuePodrianInyectarOperadoresORutasSonInvalidas(String key) {
            assertThat(AttributeRules.isValidKey(key)).isFalse();
        }

        @Test
        void borde_cincuentaCaracteresSiYCincuentaYUnoNo() {
            assertThat(AttributeRules.isValidKey("A".repeat(50))).isTrue();
            assertThat(AttributeRules.isValidKey("A".repeat(51))).isFalse();
        }
    }

    @Nested
    class Valores {

        @Test
        void booleanoNumeroYTextoSonValidos() {
            Map<String, Object> attributes = new LinkedHashMap<>();
            attributes.put("proyector", true);
            attributes.put("pizarra", false);
            attributes.put("pisos", 3);
            attributes.put("metros", 4_000_000_000L);
            attributes.put("area", 12.5);
            attributes.put("sede", "Norte");
            attributes.put("vacio", "");

            assertThat(AttributeRules.firstError(attributes)).isEmpty();
        }

        @Test
        void sinAtributosEsValido() {
            assertThat(AttributeRules.firstError(null)).isEmpty();
            assertThat(AttributeRules.firstError(Map.of())).isEmpty();
        }

        @Test
        void borde_texto200CaracteresSiYDe201No() {
            assertThat(AttributeRules.firstError(Map.of("nota", "x".repeat(200)))).isEmpty();
            assertThat(AttributeRules.firstError(Map.of("nota", "x".repeat(201))))
                    .hasValueSatisfying(error -> assertThat(error).contains("'nota'", "200"));
        }

        @Test
        void borde_treintaAtributosSiYTreintaYUnoNo() {
            Map<String, Object> attributes = new LinkedHashMap<>();
            for (int i = 0; i < 30; i++) {
                attributes.put("k" + i, i);
            }
            assertThat(AttributeRules.firstError(attributes)).isEmpty();

            attributes.put("k30", 30);
            assertThat(AttributeRules.firstError(attributes)).hasValueSatisfying(error -> assertThat(error).contains("30"));
        }

        @Test
        void unObjetoUnArregloOUnNuloNoSonValoresValidos() {
            Map<String, Object> withNull = new HashMap<>();
            withNull.put("nulo", null);

            assertThat(AttributeRules.firstError(Map.of("obj", Map.of("a", 1)))).hasValueSatisfying(e -> assertThat(e).contains("'obj'", "objetos"));
            assertThat(AttributeRules.firstError(Map.of("lista", List.of(1, 2)))).hasValueSatisfying(e -> assertThat(e).contains("'lista'"));
            assertThat(AttributeRules.firstError(Map.of("vacia", new ArrayList<>()))).isPresent();
            assertThat(AttributeRules.firstError(withNull)).hasValueSatisfying(e -> assertThat(e).contains("'nulo'"));
        }

        @Test
        void unNumeroFueraDelRangoDeLongOUnTipoRaroSeRechaza() {
            assertThat(AttributeRules.firstError(Map.of("grande", new BigInteger("99999999999999999999999"))))
                    .hasValueSatisfying(e -> assertThat(e).contains("'grande'", "fuera de rango"));
            assertThat(AttributeRules.firstError(Map.of("exacto", new BigDecimal("1.5")))).isPresent();
            assertThat(AttributeRules.firstError(Map.of("fecha", new java.util.Date()))).isPresent();
        }

        @Test
        void unaClaveInvalidaSeRechazaSinRepetirla() {
            assertThat(AttributeRules.firstError(Map.of("$where", true)))
                    .hasValueSatisfying(error -> assertThat(error).doesNotContain("$where").contains("claves"));
            assertThat(AttributeRules.firstError(Map.of("a.b", 1))).isPresent();
        }
    }

    @Nested
    class ValorDeUnFiltro {

        @ParameterizedTest
        @ValueSource(strings = {"true"})
        void trueEsBooleano(String raw) {
            assertThat(AttributeRules.parseFilterValue(raw)).isEqualTo(Boolean.TRUE);
        }

        @Test
        void falseEsBooleano() {
            assertThat(AttributeRules.parseFilterValue("false")).isEqualTo(Boolean.FALSE);
        }

        @ParameterizedTest
        @ValueSource(strings = {"TRUE", "True", "yes", "1 ", " true", "falso"})
        void soloTrueYFalseExactosSonBooleanos(String raw) {
            assertThat(AttributeRules.parseFilterValue(raw)).isEqualTo(raw);
        }

        @Test
        void losEnterosSonNumerosLong() {
            assertThat(AttributeRules.parseFilterValue("10")).isEqualTo(10L);
            assertThat(AttributeRules.parseFilterValue("0")).isEqualTo(0L);
            assertThat(AttributeRules.parseFilterValue("-3")).isEqualTo(-3L);
            assertThat(AttributeRules.parseFilterValue("9223372036854775807")).isEqualTo(Long.MAX_VALUE);
        }

        @Test
        void losDecimalesSonNumerosDouble() {
            assertThat(AttributeRules.parseFilterValue("1.5")).isEqualTo(1.5);
            assertThat(AttributeRules.parseFilterValue("-0.25")).isEqualTo(-0.25);
            assertThat(AttributeRules.parseFilterValue("0.0")).isEqualTo(0.0);
        }

        @Test
        void borde_unEnteroMasGrandeQueLongSeConvierteEnDouble() {
            assertThat(AttributeRules.parseFilterValue("99999999999999999999")).isEqualTo(1e20);
        }

        @ParameterizedTest
        @ValueSource(strings = {"007", "1e5", "+1", ".5", "1.", "1,5", " 1", "1 ", "0x10", "NaN", "Infinity", "-", "--1",
                "1.2.3", "abc", "Norte", "$ne", "{\"$gt\":1}", "٣"})
        void loQueNoEsUnNumeroCanonicoNiUnBooleanoEsTexto(String raw) {
            assertThat(AttributeRules.parseFilterValue(raw)).isEqualTo(raw);
        }

        @Test
        void elTextoVacioEsTexto() {
            assertThat(AttributeRules.parseFilterValue("")).isEqualTo("");
        }
    }
}
