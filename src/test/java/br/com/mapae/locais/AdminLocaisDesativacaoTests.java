package br.com.mapae.locais;

import static br.com.mapae.locais.ApoioAdminLocais.ADMIN_ID;
import static br.com.mapae.locais.ApoioAdminLocais.ROTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** POST e DELETE /api/v1/admin/locais/{id}/desativacao (spec gestao-de-locais: GLOC-30 a GLOC-34). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class AdminLocaisDesativacaoTests {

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

    ResultActions desativar(long id, String token) throws Exception {
        return mvc.perform(post(ROTA + "/" + id + "/desativacao").header("Authorization", token));
    }

    ResultActions reativar(long id, String token) throws Exception {
        return mvc.perform(delete(ROTA + "/" + id + "/desativacao").header("Authorization", token));
    }

    String outroAdmin() {
        return "Bearer " + emissor.emitir(OUTRO_ADMIN, TipoPerfil.ADMIN).token();
    }

    /** A linha do local, os horários e as fotos, para comparar antes e depois. */
    Map<String, Object> retrato(long id) {
        em.flush();
        em.clear();
        Map<String, Object> linha = new HashMap<>(jdbc.queryForMap(
                "SELECT *, extensions.ST_AsText(posicao) AS ponto FROM local WHERE id = ?", id));
        linha.remove("posicao");
        linha.put("horarios", jdbc.queryForList(
                "SELECT dia_semana, abre::text, fecha::text FROM local_horario WHERE local_id = ? ORDER BY id", id));
        linha.put("fotos", jdbc.queryForList(
                "SELECT ordem, chave FROM local_foto WHERE local_id = ? ORDER BY ordem", id));
        return linha;
    }

    // GLOC-30
    @Test
    void desativarDa204EGravaQuemEQuando() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        Instant antes = Instant.now().minusSeconds(1);
        desativar(id, apoio.admin()).andExpect(status().isNoContent());
        Map<String, Object> depois = retrato(id);
        assertThat(depois).containsEntry("situacao", "DESATIVADO").containsEntry("desativado_por", ADMIN_ID);
        assertThat(((Timestamp) depois.get("desativado_em")).toInstant()).isAfter(antes)
                .isBefore(Instant.now().plusSeconds(1));
        mvc.perform(get(ROTA + "/" + id).header("Authorization", apoio.admin()))
                .andExpect(jsonPath("$.situacao").value("DESATIVADO"))
                .andExpect(jsonPath("$.desativadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.desativadoEm").isNotEmpty());
    }

    // GLOC-30: repetir, mesmo por outro admin, não muda quem desativou nem quando
    @Test
    void desativarDeNovoNaoAlteraNada() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        desativar(id, apoio.admin()).andExpect(status().isNoContent());
        Map<String, Object> antes = retrato(id);
        desativar(id, outroAdmin()).andExpect(status().isNoContent());
        assertThat(retrato(id)).isEqualTo(antes);
    }

    // GLOC-31
    @Test
    void reativarDa204ELimpaOHistoricoDeDesativacao() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        desativar(id, apoio.admin()).andExpect(status().isNoContent());
        reativar(id, outroAdmin()).andExpect(status().isNoContent());
        assertThat(retrato(id)).containsEntry("situacao", "ATIVO").containsEntry("desativado_por", null)
                .containsEntry("desativado_em", null);
        mvc.perform(get(ROTA + "/" + id).header("Authorization", apoio.admin()))
                .andExpect(jsonPath("$.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.desativadoPor").doesNotExist())
                .andExpect(jsonPath("$.desativadoEm").doesNotExist());
    }

    // GLOC-31: reativar um local ativo não altera nada
    @Test
    void reativarDeNovoNaoAlteraNada() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        Map<String, Object> antes = retrato(id);
        reativar(id, apoio.admin()).andExpect(status().isNoContent());
        reativar(id, apoio.admin()).andExpect(status().isNoContent());
        assertThat(retrato(id)).isEqualTo(antes);
    }

    // GLOC-32: só a situação e o histórico de desativação mudam; o resto continua no banco
    @Test
    void naoApagaOLocalOsHorariosNemAsFotos() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        Map<String, Object> antes = retrato(id);
        desativar(id, apoio.admin()).andExpect(status().isNoContent());
        Map<String, Object> depois = retrato(id);
        assertThat((java.util.List<?>) depois.get("horarios")).hasSize(2);
        assertThat((java.util.List<?>) depois.get("fotos")).hasSize(2);
        for (String coluna : new String[] {"situacao", "desativado_por", "desativado_em"}) {
            antes.remove(coluna);
            depois.remove(coluna);
        }
        assertThat(depois).isEqualTo(antes);
        mvc.perform(get(ROTA).header("Authorization", apoio.admin()))
                .andExpect(jsonPath("$.itens[0].id").value(id))
                .andExpect(jsonPath("$.itens[0].situacao").value("DESATIVADO"));
    }

    // GLOC-33
    @Test
    void lojaDesativadaContinuaLogando() throws Exception {
        String senha = "senha-da-loja-1";
        String resposta = mvc.perform(post("/api/v1/lojas").contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"bar.do.ze","nome":"Bar do Zé","email":"contato@bardoze.com","cep":"49010000",
                         "senha":"%s"}""".formatted(senha)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(resposta, "$.id")).longValue();

        desativar(id, apoio.admin()).andExpect(status().isNoContent());

        assertThat(retrato(id)).containsEntry("situacao", "DESATIVADO").containsEntry("status", "ATIVO");
        mvc.perform(post("/api/v1/auth/lojas/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"bar.do.ze\",\"senha\":\"%s\"}".formatted(senha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVO"));
    }

    // GLOC-34
    @ParameterizedTest
    @ValueSource(strings = {"desativar", "reativar"})
    void idInexistenteDa404(String operacao) throws Exception {
        (operacao.equals("desativar") ? desativar(999999, apoio.admin()) : reativar(999999, apoio.admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // Permissões (BACK-012): só o admin desativa e reativa, e nada muda
    @ParameterizedTest
    @EnumSource(value = TipoPerfil.class, names = {"USUARIO", "LOJA"})
    void tokenSemPerfilAdminNaoDesativaNemReativa(TipoPerfil perfil) throws Exception {
        long ativo = apoio.idCadastrado(apoio.corpoValido());
        long desativado = apoio.idCadastrado(apoio.corpoValido());
        desativar(desativado, apoio.admin()).andExpect(status().isNoContent());
        Map<String, Object> ativoAntes = retrato(ativo);
        Map<String, Object> desativadoAntes = retrato(desativado);
        desativar(ativo, apoio.token(perfil)).andExpect(status().isForbidden());
        reativar(desativado, apoio.token(perfil)).andExpect(status().isForbidden());
        assertThat(retrato(ativo)).isEqualTo(ativoAntes);
        assertThat(retrato(desativado)).isEqualTo(desativadoAntes);
    }
}
