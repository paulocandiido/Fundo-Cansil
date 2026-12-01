package com.curso.mappers;

import com.curso.domains.GrupoProduto;
import com.curso.domains.Produto;
import com.curso.domains.dtos.GrupoProdutoDTO;
import com.curso.domains.dtos.ProdutoDTO;
import com.curso.domains.enums.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.*;

class MapeamentoUnitTest {
    private final GrupoProduto grupo = new GrupoProduto(3, "Grupo", Status.ATIVO);

    @Test
    void produtoNuloEOuColecaoNulaSaoRepresentadosComoAusencia() {
        assertThat(ProdutoMapper.toDto(null)).isNull();
        assertThat(ProdutoMapper.toDtoList(null)).isEmpty();
        assertThat(ProdutoMapper.toEntity(null, grupo)).isNull();
        assertThat(ProdutoMapper.toEntity(null, (Function<Integer, GrupoProduto>) id -> grupo)).isNull();
    }

    @Test
    void colecaoDeProdutosIgnoraNulosEPreservaIdentidadeEValorCalculado() {
        Produto produto = produto();
        var resultado = ProdutoMapper.toDtoList(Arrays.asList(null, produto));
        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).getIdProduto()).isEqualTo(5L);
        assertThat(resultado.get(0).getGrupoProdutoId()).isEqualTo(3);
        assertThat(resultado.get(0).getValorEstoque()).isEqualByComparingTo("31.00");
    }

    @Test
    void produtoSemGrupoOuStatusTemRepresentacaoOpcionalSegura() {
        Produto produto = produto(); produto.setGrupoProduto(null); produto.setStatus(null);
        var dto = ProdutoMapper.toDto(produto);
        assertThat(dto.getGrupoProdutoId()).isNull();
        assertThat(dto.getStatus()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"0,INATIVO", "1,ATIVO"})
    void produtoResolveGrupoNormalizaTextosEPreservaStatus(int codigo, Status status) {
        ProdutoDTO dto = dto(); dto.setStatus(codigo);
        var entidade = ProdutoMapper.toEntity(dto, id -> {
            assertThat(id).isEqualTo(3); return grupo;
        });
        assertThat(entidade.getDescricao()).isEqualTo("Produto");
        assertThat(entidade.getCodigoBarra()).isEqualTo("123");
        assertThat(entidade.getGrupoProduto()).isSameAs(grupo);
        assertThat(entidade.getStatus()).isEqualTo(status);
        assertThat(entidade.getValorEstoque()).isNotEqualByComparingTo("99999.00");
    }

    @Test
    void produtoSemGrupoNoDtoNaoConsultaResolver() {
        ProdutoDTO dto = dto(); dto.setGrupoProdutoId(null); dto.setDescricao(null); dto.setCodigoBarra(null);
        Produto entidade = ProdutoMapper.toEntity(dto, id -> { throw new AssertionError("Não deve resolver grupo ausente"); });
        assertThat(entidade.getGrupoProduto()).isNull();
        assertThat(entidade.getDescricao()).isNull();
        assertThat(entidade.getCodigoBarra()).isNull();
    }

    @Test
    void edicaoDeProdutoMantemIdEValorDerivadoAteOPersistir() {
        Produto entidade = produto(); ProdutoDTO dto = dto(); dto.setIdProduto(999L);
        ProdutoMapper.copyToEntity(dto, entidade, id -> grupo);
        assertThat(entidade.getIdProduto()).isEqualTo(5L);
        assertThat(entidade.getValorEstoque()).isEqualByComparingTo("31.00");
        assertThat(entidade.getDescricao()).isEqualTo("Produto");
        dto.setGrupoProdutoId(null);
        ProdutoMapper.copyToEntity(dto, entidade, id -> { throw new AssertionError("Grupo ausente"); });
        assertThat(entidade.getGrupoProduto()).isNull();
    }

    @Test
    void copiaDeProdutoComEntradaOuDestinoAusenteNaoMudaEntidade() {
        Produto entidade = produto();
        ProdutoMapper.copyToEntity(null, entidade, grupo);
        ProdutoMapper.copyToEntity(dto(), null, grupo);
        ProdutoMapper.copyToEntity(null, entidade, id -> grupo);
        ProdutoMapper.copyToEntity(dto(), null, id -> grupo);
        assertThat(entidade.getIdProduto()).isEqualTo(5L);
        assertThat(entidade.getDescricao()).isEqualTo("Original");
    }

    @Test
    void paginasPreservamNumeroTamanhoETotal() {
        var pagina = PageRequest.of(1, 10);
        var produtos = ProdutoMapper.toDtoPage(new PageImpl<>(List.of(produto()), pagina, 31));
        var grupos = GrupoProdutoMapper.toDtoPage(new PageImpl<>(List.of(grupo), pagina, 31));
        assertThat(produtos.getTotalElements()).isEqualTo(31);
        assertThat(produtos.getNumber()).isEqualTo(1); assertThat(produtos.getSize()).isEqualTo(10);
        assertThat(produtos.getContent()).extracting(ProdutoDTO::getIdProduto).containsExactly(5L);
        assertThat(grupos.getTotalElements()).isEqualTo(31);
        assertThat(grupos.getPageable()).isEqualTo(pagina);
        assertThat(grupos.getContent()).extracting(GrupoProdutoDTO::getId).containsExactly(3);
    }

    @Test
    void gruposNulosEColecoesNulasSaoRepresentadosComoAusencia() {
        assertThat(GrupoProdutoMapper.toDto(null)).isNull();
        assertThat(GrupoProdutoMapper.toEntity(null)).isNull();
        assertThat(GrupoProdutoMapper.toDtoList(null)).isEmpty();
        assertThat(GrupoProdutoMapper.toEntityList(null)).isEmpty();
        assertThat(GrupoProdutoMapper.toDtoList(Arrays.asList(null, grupo))).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"0,INATIVO", "1,ATIVO"})
    void grupoMantemStatusENormalizaDescricao(int codigo, Status status) {
        var dto = new GrupoProdutoDTO(7, " Novo grupo ", codigo);
        var entidades = GrupoProdutoMapper.toEntityList(Arrays.asList(null, dto));
        assertThat(entidades).hasSize(1);
        assertThat(entidades.get(0).getDescricao()).isEqualTo("Novo grupo");
        assertThat(entidades.get(0).getStatus()).isEqualTo(status);
        GrupoProdutoMapper.copyToEntity(dto, grupo);
        assertThat(grupo.getId()).isEqualTo(3);
        assertThat(grupo.getDescricao()).isEqualTo("Novo grupo");
        assertThat(grupo.getStatus()).isEqualTo(status);
    }

    @Test
    void grupoTrataCamposOpcionaisSemTrocarIdentidade() {
        grupo.setStatus(null);
        assertThat(GrupoProdutoMapper.toDto(grupo).getStatus()).isZero();
        var dto = new GrupoProdutoDTO(99, null, 0);
        assertThat(GrupoProdutoMapper.toEntity(dto).getDescricao()).isNull();
        GrupoProdutoMapper.copyToEntity(dto, grupo);
        assertThat(grupo.getDescricao()).isNull();
        GrupoProdutoMapper.copyToEntity(null, grupo); GrupoProdutoMapper.copyToEntity(dto, null);
        assertThat(grupo.getId()).isEqualTo(3);
    }

    private Produto produto() {
        return new Produto(5L, "123", "Original", new BigDecimal("2"), new BigDecimal("15.50"),
                LocalDate.of(2026, 1, 1), grupo, Status.ATIVO);
    }
    private ProdutoDTO dto() {
        return new ProdutoDTO(5L, " Produto ", " 123 ", 3, 1, new BigDecimal("15.50"),
                new BigDecimal("2"), new BigDecimal("99999.00"));
    }
}
