package com.curso.services;

import com.curso.domains.*;
import com.curso.domains.dtos.ProdutoDTO;
import com.curso.domains.enums.Status;
import com.curso.repositories.*;
import com.curso.services.exceptions.ObjectNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProdutoFronteirasUnitTest {
    private final ProdutoRepository produtos = mock(ProdutoRepository.class);
    private final GrupoProdutoRepository grupos = mock(GrupoProdutoRepository.class);
    private final ProdutoService service = new ProdutoService(produtos, grupos);
    private final GrupoProduto grupo = new GrupoProduto(3, "Grupo", Status.ATIVO);

    @Test
    void paginacaoAusenteEOuUnpagedMantemConsultaSemPagina() {
        when(produtos.findAll(any(Pageable.class))).thenAnswer(i -> Page.empty(i.getArgument(0)));
        assertThat(service.findAll((Pageable) null).getPageable().isUnpaged()).isTrue();
        assertThat(service.findAll(Pageable.unpaged()).getPageable().isUnpaged()).isTrue();
        verify(produtos, times(2)).findAll(argThat((Pageable p) -> p.isUnpaged()));
    }

    @Test
    void filtroPorGrupoComPaginaAusentePreservaConsultaSemPagina() {
        when(grupos.existsById(3)).thenReturn(true);
        when(produtos.findByGrupoProduto_Id(eq(3), any(Pageable.class))).thenAnswer(i -> Page.empty(i.getArgument(1)));
        assertThat(service.findAllByGrupo(3, null).getPageable().isUnpaged()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 200, 201, 1000})
    void tamanhoDePaginaEOrdenacaoSaoLimitadosSemPerderFiltro(int tamanho) {
        var ordem = Sort.by(Sort.Direction.DESC, "descricao");
        when(produtos.findAll(any(Pageable.class))).thenAnswer(i -> Page.empty(i.getArgument(0)));
        when(grupos.existsById(3)).thenReturn(true);
        when(produtos.findByGrupoProduto_Id(eq(3), any(Pageable.class))).thenAnswer(i -> Page.empty(i.getArgument(1)));
        var pedido = PageRequest.of(2, tamanho, ordem);
        int esperado = tamanho > 200 ? 200 : tamanho;
        var todos = service.findAll(pedido); var filtrados = service.findAllByGrupo(3, pedido);
        assertThat(todos.getSize()).isEqualTo(esperado); assertThat(filtrados.getSize()).isEqualTo(esperado);
        assertThat(todos.getNumber()).isEqualTo(2); assertThat(filtrados.getSort()).isEqualTo(ordem);
    }

    @Test
    void consultasSemIdentificadorNaoAcessamBanco() {
        assertBadRequest(() -> service.findById(null)); assertBadRequest(() -> service.findByCodigoBarra(null));
        verifyNoInteractions(produtos, grupos);
    }

    @Test
    void codigoDeBarrasInexistenteRetornaErroAposNormalizarEntrada() {
        assertThatThrownBy(() -> service.findByCodigoBarra(" 123 ")).isInstanceOf(ObjectNotFoundException.class)
                .hasMessageContaining("codigoBarra=123");
        verify(produtos).findByCodigoBarra("123");
    }

    @Test
    void criacaoOuEdicaoSemGrupoOuDadosNaoGrava() {
        var dto = dto(); dto.setGrupoProdutoId(null);
        assertBadRequest(() -> service.create(dto)); assertBadRequest(() -> service.update(5L, dto));
        assertBadRequest(() -> service.update(5L, null)); verifyNoInteractions(produtos, grupos);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 2, 99})
    void statusInvalidoNaCriacaoOuEdicaoRetorna400SemAlterarProduto(int status) {
        var dto = dto(); dto.setStatus(status);
        when(grupos.findById(3)).thenReturn(Optional.of(grupo));
        var existente = new Produto(); existente.setIdProduto(5L); existente.setDescricao("Original");
        when(produtos.findById(5L)).thenReturn(Optional.of(existente));
        assertBadRequest(() -> service.create(dto)); assertBadRequest(() -> service.update(5L, dto));
        assertThat(existente.getDescricao()).isEqualTo("Original"); verify(produtos, never()).save(any());
    }

    @Test
    void grupoInexistenteImpedeCriacaoEEdicao() {
        assertThatThrownBy(() -> service.create(dto())).isInstanceOf(ObjectNotFoundException.class);
        assertThatThrownBy(() -> service.update(5L, dto())).isInstanceOf(ObjectNotFoundException.class);
        verifyNoInteractions(produtos);
    }

    @Test
    void produtoInexistenteNaEdicaoNaoCriaOutroRegistro() {
        when(grupos.findById(3)).thenReturn(Optional.of(grupo));
        assertThatThrownBy(() -> service.update(404L, dto())).isInstanceOf(ObjectNotFoundException.class)
                .hasMessageContaining("id=404"); verify(produtos, never()).save(any());
    }

    private void assertBadRequest(org.assertj.core.api.ThrowableAssert.ThrowingCallable chamada) {
        var erro = catchThrowableOfType(chamada, ResponseStatusException.class);
        assertThat(erro).isNotNull(); assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
    private ProdutoDTO dto() {
        return new ProdutoDTO(null, "Produto", "123", 3, 1, BigDecimal.TEN, BigDecimal.ONE, null);
    }
}
