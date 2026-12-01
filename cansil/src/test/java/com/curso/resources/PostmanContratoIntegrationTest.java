package com.curso.resources;

import com.curso.cansil.CansilApplication;
import com.curso.domains.*;
import com.curso.domains.enums.Status;
import com.curso.repositories.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes=CansilApplication.class, properties={
        "spring.datasource.url=jdbc:h2:mem:postman-regressao;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@WithMockUser(roles="ADMIN")
class PostmanContratoIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired GrupoProdutoRepository grupos;
    @Autowired ProdutoRepository produtos;
    GrupoProduto grupo;
    Produto produto;

    @BeforeEach void preparar() {
        grupo=grupos.saveAndFlush(new GrupoProduto(null,"Grupo da regressao",Status.ATIVO));
        produto=produtos.saveAndFlush(new Produto(null,"pm-"+UUID.randomUUID(),"Original",new BigDecimal("4"),
                new BigDecimal("12.50"),LocalDate.of(2020,1,1),grupo,Status.ATIVO));
    }

    @Test
    void respostaDaAtualizacaoJaContemEstoqueRecalculadoEPreservaDataCadastro() throws Exception {
        var body=dados();body.put("idProduto",produto.getIdProduto());body.put("valorUnitario",15);
        mvc.perform(put("/api/produto/"+produto.getIdProduto()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valorEstoque").value(60));
        mvc.perform(get("/api/produto/"+produto.getIdProduto())).andExpect(status().isOk())
                .andExpect(jsonPath("$.valorEstoque").value(60));
        var salvo=produtos.findById(produto.getIdProduto()).orElseThrow();
        assertThat(salvo.getDataCadastro()).isEqualTo(LocalDate.of(2020,1,1));
    }

    @ParameterizedTest
    @ValueSource(strings={"valorUnitario","saldoEstoque"})
    void numerosNegativosNaCriacaoSao400SemPersistir(String campo) throws Exception {
        long antes=produtos.count();var body=dados();body.put(campo,-1);
        mvc.perform(post("/api/produto").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        assertThat(produtos.count()).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings={"","   "})
    void descricaoVaziaNoGrupoRetorna400EmVezDe500(String descricao) throws Exception {
        long antes=grupos.count();
        mvc.perform(post("/api/grupoproduto").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("descricao",descricao,"status",1))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        assertThat(grupos.count()).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings={"descricao","codigoBarra"})
    void textosObrigatoriosVaziosNoProdutoSao400(String campo) throws Exception {
        long antes=produtos.count();var body=dados();body.put(campo,"");
        mvc.perform(post("/api/produto").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
        assertThat(produtos.count()).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings={"valorUnitario","saldoEstoque"})
    void atualizacaoInvalidaPreservaValoresOriginais(String campo) throws Exception {
        var body=dados();body.put("idProduto",produto.getIdProduto());body.put(campo,-1);
        mvc.perform(put("/api/produto/"+produto.getIdProduto()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
        var salvo=produtos.findById(produto.getIdProduto()).orElseThrow();
        assertThat(salvo.getValorUnitario()).isEqualByComparingTo("12.50");
        assertThat(salvo.getSaldoEstoque()).isEqualByComparingTo("4");
        assertThat(salvo.getValorEstoque()).isEqualByComparingTo("50");
    }

    private Map<String,Object> dados() {
        var body=new LinkedHashMap<String,Object>();body.put("descricao","Atualizado");
        body.put("codigoBarra","novo-"+UUID.randomUUID());body.put("grupoProdutoId",grupo.getId());
        body.put("status",1);body.put("valorUnitario",12.5);body.put("saldoEstoque",4);return body;
    }
}
