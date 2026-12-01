package com.curso.services;

import com.curso.cotacao.BrapiCatalogoClient;
import com.curso.services.exceptions.CatalogoIndisponivelException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.*;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogoFronteirasUnitTest {
    private final BrapiCatalogoClient fonte = mock(BrapiCatalogoClient.class);
    private final Clock clock = mock(Clock.class);
    private final CatalogoAtivosService service = new CatalogoAtivosService(fonte, clock);
    private static final Instant INICIO = Instant.parse("2026-11-17T12:00:00Z");

    @Test
    void buscaAusenteListaTodosEIndiceMuitoAltoNaoEstouraPaginacao() {
        when(clock.instant()).thenReturn(INICIO); when(fonte.buscar()).thenReturn(List.of("VALE3", "PETR4"));
        var primeira = service.listar(null, 0, 1);
        assertThat(primeira.total()).isEqualTo(2); assertThat(primeira.itens()).extracting(a -> a.simbolo()).containsExactly("PETR4");
        var distante = service.listar(null, Integer.MAX_VALUE, 100);
        assertThat(distante.itens()).isEmpty(); assertThat(distante.total()).isEqualTo(2);
        verify(fonte, times(1)).buscar();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void tamanhoNaoPositivoEhRecusadoAntesDaConsulta(int tamanho) {
        assertThatThrownBy(() -> service.listar("PETR", 0, tamanho)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(fonte, clock);
    }

    @Test
    void fontePodeSerConsultadaNovamenteAoFimDoBackoff() {
        when(clock.instant()).thenReturn(INICIO);
        when(fonte.buscar()).thenThrow(new IllegalStateException("indisponivel"));
        assertThatThrownBy(() -> service.listar("", 0, 20)).isInstanceOf(CatalogoIndisponivelException.class);
        when(clock.instant()).thenReturn(INICIO.plusSeconds(59));
        assertThatThrownBy(() -> service.listar("", 0, 20)).isInstanceOf(CatalogoIndisponivelException.class);
        verify(fonte, times(1)).buscar();
        when(clock.instant()).thenReturn(INICIO.plusSeconds(60)); doReturn(List.of("PETR4")).when(fonte).buscar();
        var recuperado = service.listar("", 0, 20);
        assertThat(recuperado.total()).isEqualTo(1); assertThat(recuperado.desatualizado()).isFalse();
        assertThat(recuperado.atualizadoEm()).isEqualTo(INICIO.plusSeconds(60)); verify(fonte, times(2)).buscar();
    }
}
