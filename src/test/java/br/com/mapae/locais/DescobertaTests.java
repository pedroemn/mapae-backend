package br.com.mapae.locais;

import static br.com.mapae.locais.ApoioAdminLocais.ROTA;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** O mapa só mostra locais ativos e eventos não encerrados (spec gestao-de-locais: GLOC-35 e GLOC-36). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class DescobertaTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EmissorDeToken emissor;

    ApoioAdminLocais apoio;

    long ativo;
    long desativado;
    long eventoEncerrado;
    long eventoFuturo;
    long eventoEmAndamento;

    @BeforeEach
    void preparar() {
        apoio = new ApoioAdminLocais(mvc, emissor, jdbc);
        ativo = inserir("Ativo", "ATIVO", null, null);
        desativado = inserir("Desativado", "DESATIVADO", null, null);
        eventoEncerrado = inserir("Encerrado", "ATIVO", "2020-01-01T10:00Z", "2020-01-01T20:00Z");
        eventoFuturo = inserir("Futuro", "ATIVO", "2099-01-01T10:00Z", "2099-01-01T20:00Z");
        eventoEmAndamento = inserir("Em andamento", "ATIVO", "2020-01-01T10:00Z", "2099-01-01T20:00Z");
    }

    /** Todos no mesmo bairro, para caberem na caixa e no raio. */
    long inserir(String nome, String situacao, String inicio, String fim) {
        return jdbc.queryForObject("""
                INSERT INTO local (nome, posicao, situacao, categoria_id, inicio, fim)
                VALUES (?, extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)'), ?,
                        CASE WHEN CAST(? AS text) IS NULL THEN NULL ELSE (SELECT id FROM categoria WHERE slug = 'evento') END,
                        CAST(? AS timestamptz), CAST(? AS timestamptz))
                RETURNING id""", Long.class, nome, situacao, inicio, inicio, fim);
    }

    static Stream<MockHttpServletRequestBuilder> consultasDoMapa() {
        return Stream.of(
                get("/api/v1/locais/area").param("oeste", "-38").param("sul", "-11").param("leste", "-37")
                        .param("norte", "-10"),
                get("/api/v1/locais/proximos"),
                get("/api/v1/locais/proximos").param("latitude", "-10.9").param("longitude", "-37.05"),
                get("/api/v1/locais/proximos").param("latitude", "-10.9").param("longitude", "-37.05")
                        .param("raioMetros", "5000"));
    }

    // GLOC-35
    @ParameterizedTest
    @MethodSource("consultasDoMapa")
    void foraDoMapaFicamDesativadoEEventoEncerrado(MockHttpServletRequestBuilder consulta) throws Exception {
        mvc.perform(consulta)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].id").value(containsInAnyOrder(
                        (int) ativo, (int) eventoFuturo, (int) eventoEmAndamento)));
    }

    // GLOC-36
    @Test
    void eventoFuturoApareceNoMapaDesdeOCadastro() throws Exception {
        long cadastrado = apoio.idCadastrado(ApoioAdminLocais.com(ApoioAdminLocais.com(apoio.corpoDeEvento(),
                "inicio", "2099-11-30T16:00:00-03:00"), "fim", "2099-11-30T22:00:00-03:00"));
        mvc.perform(get("/api/v1/locais/proximos"))
                .andExpect(jsonPath("$.itens[*].id").value(containsInAnyOrder((int) ativo, (int) eventoFuturo,
                        (int) eventoEmAndamento, (int) cadastrado)));
    }

    // Done when da T8: desativado pelo admin sai do mapa; reativado volta
    @Test
    void desativadoPeloAdminSaiDoMapaEReativadoVolta() throws Exception {
        mvc.perform(post(ROTA + "/" + ativo + "/desativacao").header("Authorization", apoio.admin()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/locais/proximos"))
                .andExpect(jsonPath("$.itens[*].id").value(containsInAnyOrder((int) eventoFuturo,
                        (int) eventoEmAndamento)));
        mvc.perform(delete(ROTA + "/" + ativo + "/desativacao").header("Authorization", apoio.admin()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/locais/proximos"))
                .andExpect(jsonPath("$.itens[*].id").value(containsInAnyOrder((int) ativo, (int) eventoFuturo,
                        (int) eventoEmAndamento)));
    }
}
