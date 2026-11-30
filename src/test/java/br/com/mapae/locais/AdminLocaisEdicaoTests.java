package br.com.mapae.locais;

import static br.com.mapae.locais.ApoioAdminLocais.ADMIN_ID;
import static br.com.mapae.locais.ApoioAdminLocais.ROTA;
import static br.com.mapae.locais.ApoioAdminLocais.com;
import static br.com.mapae.locais.ApoioAdminLocais.horario;
import static br.com.mapae.locais.ApoioAdminLocais.json;
import static br.com.mapae.locais.ApoioAdminLocais.sem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** PUT /api/v1/admin/locais/{id} (spec gestao-de-locais: GLOC-25 a GLOC-29). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class AdminLocaisEdicaoTests {

    /** Outro admin, para provar que atualizadoPor muda e criadoPor não. */
    static final long OUTRO_ADMIN = 77L;

    @Autowired
    MockMvc mvc;

    @Autowired
    EmissorDeToken emissor;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    ApoioAdminLocais apoio;

    @BeforeEach
    void preparar() {
        apoio = new ApoioAdminLocais(mvc, emissor, jdbc);
    }

    String outroAdmin() {
        return "Bearer " + emissor.emitir(OUTRO_ADMIN, TipoPerfil.ADMIN).token();
    }

    ResultActions editar(long id, Object corpo, String token) throws Exception {
        return mvc.perform(put(ROTA + "/" + id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json(corpo)));
    }

    /** O local, os horários e as fotos como estão no banco, para comparar antes e depois. */
    Map<String, Object> retrato(long id) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            em.flush();
            em.clear();
        }
        Map<String, Object> linha = new java.util.HashMap<>(jdbc.queryForMap(
                "SELECT *, extensions.ST_AsText(posicao) AS ponto FROM local WHERE id = ?", id));
        linha.remove("posicao");
        linha.put("horarios", jdbc.queryForList(
                "SELECT dia_semana, abre::text, fecha::text FROM local_horario WHERE local_id = ? ORDER BY id", id));
        linha.put("fotos", jdbc.queryForList(
                "SELECT ordem, chave FROM local_foto WHERE local_id = ? ORDER BY ordem", id));
        return linha;
    }

    Map<String, Object> corpoEditado() {
        Map<String, Object> corpo = apoio.corpoValido();
        corpo.put("nome", "Café da Praça");
        corpo.put("descricao", "Café com pão de queijo.");
        corpo.put("categoriaId", apoio.categoria("cafe"));
        com(corpo, "endereco.logradouro", "Praça Fausto Cardoso");
        com(corpo, "endereco.numero", null);
        com(corpo, "endereco.complemento", null);
        com(corpo, "endereco.bairro", "Centro Histórico");
        com(corpo, "endereco.cidade", "São Cristóvão");
        com(corpo, "endereco.uf", "SE");
        com(corpo, "endereco.cep", "49100-000");
        corpo.put("latitude", -11.01);
        corpo.put("longitude", -37.2);
        corpo.put("horarios", List.of(horario("SEGUNDA", "08:00", "12:00")));
        corpo.put("faixaPreco", "ALTO");
        corpo.put("fotos", List.of("locais/bar-do-ze/salao.jpg", "locais/cafe/nova.jpg"));
        return corpo;
    }

    // GLOC-25
    @Test
    void edicaoValidaSubstituiOsDadosEGravaQuemEQuando() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        em.flush();
        jdbc.update("UPDATE local SET local_criado_em = '2020-01-01T00:00Z', local_atualizado_em = '2020-01-01T00:00Z'"
                + " WHERE id = ?", id);
        em.clear();

        editar(id, corpoEditado(), outroAdmin())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Café da Praça"))
                .andExpect(jsonPath("$.descricao").value("Café com pão de queijo."))
                .andExpect(jsonPath("$.categoria.slug").value("cafe"))
                .andExpect(jsonPath("$.endereco.logradouro").value("Praça Fausto Cardoso"))
                .andExpect(jsonPath("$.endereco.numero").doesNotExist())
                .andExpect(jsonPath("$.endereco.complemento").doesNotExist())
                .andExpect(jsonPath("$.endereco.bairro").value("Centro Histórico"))
                .andExpect(jsonPath("$.endereco.cidade").value("São Cristóvão"))
                .andExpect(jsonPath("$.endereco.cep").value("49100000"))
                .andExpect(jsonPath("$.latitude").value(-11.01))
                .andExpect(jsonPath("$.longitude").value(-37.2))
                .andExpect(jsonPath("$.horarios.length()").value(1))
                .andExpect(jsonPath("$.horarios[0].diaSemana").value("SEGUNDA"))
                .andExpect(jsonPath("$.faixaPreco").value("ALTO"))
                .andExpect(jsonPath("$.fotos[*].chave").value(contains("locais/bar-do-ze/salao.jpg",
                        "locais/cafe/nova.jpg")))
                .andExpect(jsonPath("$.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.criadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.criadoEm").value("2020-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.atualizadoPor").value(OUTRO_ADMIN));

        Map<String, Object> depois = retrato(id);
        assertThat(depois).containsEntry("nome", "Café da Praça").containsEntry("cidade", "São Cristóvão")
                .containsEntry("ponto", "POINT(-37.2 -11.01)").containsEntry("criado_por", ADMIN_ID)
                .containsEntry("atualizado_por", OUTRO_ADMIN).containsEntry("numero", null);
        assertThat(((Timestamp) depois.get("local_atualizado_em")).toInstant())
                .isAfter(Instant.now().minusSeconds(60));
        assertThat(depois.get("horarios")).asString().contains("SEGUNDA").doesNotContain("SEXTA");
        assertThat((List<?>) depois.get("fotos")).hasSize(2);
        assertThat(jdbc.queryForList("SELECT chave FROM local_foto WHERE local_id = ? ORDER BY ordem", String.class,
                id)).containsExactly("locais/bar-do-ze/salao.jpg", "locais/cafe/nova.jpg");
    }

    // GLOC-25: tirar os opcionais limpa horários, fotos, faixa de preço, número e complemento.
    // Com commit de verdade: cada requisição na sua transação, como em produção.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void edicaoValidaSemOsOpcionaisLimpaOsDados() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        try {
            Map<String, Object> corpo = apoio.corpoValido();
            for (String opcional : List.of("endereco.numero", "endereco.complemento", "horarios", "faixaPreco",
                    "fotos")) {
                sem(corpo, opcional);
            }
            editar(id, corpo, apoio.admin()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.horarios.length()").value(0))
                    .andExpect(jsonPath("$.fotos.length()").value(0))
                    .andExpect(jsonPath("$.faixaPreco").doesNotExist());
            Map<String, Object> depois = retrato(id);
            assertThat(depois).containsEntry("faixa_preco", null).containsEntry("numero", null)
                    .containsEntry("complemento", null).containsEntry("horarios", List.of())
                    .containsEntry("fotos", List.of());
        } finally {
            jdbc.update("DELETE FROM local WHERE id = ?", id);
        }
    }

    // GLOC-25: um bar pode virar evento, trocando os horários pelo período
    @Test
    void edicaoValidaDeLocalParaEvento() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        editar(id, apoio.corpoDeEvento(), apoio.admin()).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoria.slug").value("evento"))
                .andExpect(jsonPath("$.inicio").value("2026-11-30T19:00:00Z"))
                .andExpect(jsonPath("$.horarios.length()").value(0));
    }

    // GLOC-25: reordenar as fotos, com commit de verdade, porque a unicidade de local_foto é conferida no commit
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void edicaoValidaReordenaAsFotosAteOCommit() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        try {
            editar(id, com(apoio.corpoValido(), "fotos", List.of("locais/bar-do-ze/salao.jpg",
                    "locais/bar-do-ze/capa.jpg")), apoio.admin())
                    .andExpect(status().isOk());
            assertThat(jdbc.queryForList("SELECT chave FROM local_foto WHERE local_id = ? ORDER BY ordem",
                    String.class, id)).containsExactly("locais/bar-do-ze/salao.jpg", "locais/bar-do-ze/capa.jpg");
            List<String> dez = IntStream.rangeClosed(1, 10).mapToObj(i -> "locais/x/" + i + ".jpg").toList();
            editar(id, com(apoio.corpoValido(), "fotos", dez), apoio.admin()).andExpect(status().isOk());
            editar(id, com(apoio.corpoValido(), "fotos", dez.reversed()), apoio.admin()).andExpect(status().isOk());
            assertThat(jdbc.queryForList("SELECT chave FROM local_foto WHERE local_id = ? ORDER BY ordem",
                    String.class, id)).containsExactlyElementsOf(dez.reversed());
        } finally {
            jdbc.update("DELETE FROM local WHERE id = ?", id);
        }
    }

    static Stream<Arguments> corposInvalidos() {
        return Stream.of(
                Arguments.of("nome", (UnaryOperator<Map<String, Object>>) c -> sem(c, "nome")),
                Arguments.of("endereco.cep", (UnaryOperator<Map<String, Object>>) c -> com(c, "endereco.cep", "1")),
                Arguments.of("latitude", (UnaryOperator<Map<String, Object>>) c -> com(c, "latitude", 91)),
                Arguments.of("categoriaId", (UnaryOperator<Map<String, Object>>) c -> com(c, "categoriaId", 999999)),
                Arguments.of("horarios", (UnaryOperator<Map<String, Object>>) c -> com(c, "horarios",
                        List.of(horario("SEXTA", "22:00", "02:00"), horario("SABADO", "01:00", "03:00")))),
                Arguments.of("fotos", (UnaryOperator<Map<String, Object>>) c -> com(c, "fotos",
                        IntStream.rangeClosed(1, 11).mapToObj(i -> "f" + i).toList())),
                Arguments.of("inicio", (UnaryOperator<Map<String, Object>>) c -> com(c, "inicio",
                        "2026-11-30T16:00:00-03:00")));
    }

    // GLOC-26
    @ParameterizedTest(name = "{0}")
    @MethodSource("corposInvalidos")
    void edicaoInvalidaDa400SemAlterarNada(String campo, UnaryOperator<Map<String, Object>> estragar)
            throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        Map<String, Object> antes = retrato(id);
        editar(id, estragar.apply(corpoEditado()), outroAdmin())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['" + campo + "']").isNotEmpty());
        assertThat(retrato(id)).isEqualTo(antes);
    }

    // GLOC-26: evento sem período, no PUT
    @Test
    void edicaoInvalidaDeEventoSemFimDa400SemAlterarNada() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoDeEvento());
        Map<String, Object> antes = retrato(id);
        editar(id, sem(apoio.corpoDeEvento(), "fim"), outroAdmin())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fim").isNotEmpty());
        assertThat(retrato(id)).isEqualTo(antes);
    }

    // GLOC-27
    @Test
    void edicaoDeIdInexistenteDa404() throws Exception {
        editar(999999, apoio.corpoValido(), apoio.admin()).andExpect(status().isNotFound());
        em.flush();
        assertThat(apoio.totalDeLocais()).isZero();
    }

    // GLOC-28
    @Test
    void editarDesativadoMantemODesativado() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        em.flush();
        jdbc.update("UPDATE local SET situacao = 'DESATIVADO', desativado_por = 7, "
                + "desativado_em = '2026-11-28T12:00Z' WHERE id = ?", id);
        em.clear();
        editar(id, corpoEditado(), outroAdmin())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Café da Praça"))
                .andExpect(jsonPath("$.situacao").value("DESATIVADO"))
                .andExpect(jsonPath("$.desativadoPor").value(7))
                .andExpect(jsonPath("$.desativadoEm").value("2026-11-28T12:00:00Z"));
        assertThat(retrato(id)).containsEntry("situacao", "DESATIVADO").containsEntry("nome", "Café da Praça");
    }

    // GLOC-29
    @Test
    void editarLojaNaoMexeNoLoginDela() throws Exception {
        String senha = "senha-da-loja-1";
        String resposta = mvc.perform(post("/api/v1/lojas").contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"bar.do.ze","nome":"Bar do Zé","email":"contato@bardoze.com","cep":"49010000",
                         "tipo":"bar","senha":"%s"}""".formatted(senha)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(resposta, "$.id")).longValue();
        String login = """
                SELECT username, email, senha_hash, primeiro_acesso, status, tipo_perfil, criado_em, atualizado_em, tipo
                FROM local WHERE id = ?""";
        em.flush();
        Map<String, Object> antes = jdbc.queryForMap(login, id);

        editar(id, corpoEditado(), apoio.admin())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loja").value(true))
                .andExpect(jsonPath("$.nome").value("Café da Praça"))
                .andExpect(jsonPath("$.latitude").value(-11.01));

        em.flush();
        assertThat(jdbc.queryForMap(login, id)).isEqualTo(antes);
        mvc.perform(post("/api/v1/auth/lojas/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"bar.do.ze\",\"senha\":\"%s\"}".formatted(senha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoPerfil").value("LOJA"));
    }

    // Permissões (BACK-012): só o admin edita, e nada muda
    @ParameterizedTest
    @EnumSource(value = TipoPerfil.class, names = {"USUARIO", "LOJA"})
    void tokenSemPerfilAdminNaoEdita(TipoPerfil perfil) throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        Map<String, Object> antes = retrato(id);
        editar(id, corpoEditado(), apoio.token(perfil)).andExpect(status().isForbidden());
        assertThat(retrato(id)).isEqualTo(antes);
    }
}
