package com.curso.infra;

import com.curso.domains.enums.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.*;

class StatusConverterUnitTest {
    private final StatusConverter converter = new StatusConverter();
    @ParameterizedTest
    @CsvSource({"INATIVO,0", "ATIVO,1"})
    void estadoPersistidoUsaCodigoPrevisto(Status estado, int codigo) {
        assertThat(converter.convertToDatabaseColumn(estado)).isEqualTo(codigo);
        assertThat(converter.convertToEntityAttribute(codigo)).isEqualTo(estado);
    }

    @Test
    void estadoAusentePermaneceAusenteEValorDesconhecidoEhRecusado() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThatThrownBy(() -> converter.convertToEntityAttribute(99)).isInstanceOf(IllegalArgumentException.class);
    }
}
