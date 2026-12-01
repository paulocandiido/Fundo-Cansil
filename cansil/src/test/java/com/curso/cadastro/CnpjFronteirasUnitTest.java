package com.curso.cadastro;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import static org.assertj.core.api.Assertions.*;

class CnpjFronteirasUnitTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "19131243000187", "19131243000198", "11111111111111", "12ABC34501DE34"})
    void cnpjAusenteOuComDigitosInvalidosEhRecusado(String entrada) {
        assertThatThrownBy(() -> Cnpj.normalizar(entrada)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"19.131.243/0001-97,19131243000197", "12.abc.345/01de-35,12ABC34501DE35", "00000000000191,00000000000191", "04.252.011/0001-10,04252011000110"})
    void identidadeValidaEhPreservadaNaNormalizacao(String entrada, String esperado) {
        assertThat(Cnpj.normalizar(entrada)).isEqualTo(esperado);
    }
}
