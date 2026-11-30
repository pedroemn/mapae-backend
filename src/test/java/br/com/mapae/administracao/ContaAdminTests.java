package br.com.mapae.administracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.administracao.dominio.Administrador;
import br.com.mapae.administracao.dominio.AdministradorRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** /api/v1/contas/eu atende o admin pelo ProvedorDeConta de administracao (spec gestao-de-locais: GLOC-06). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class ContaAdminTests {

    static final String SENHA = "senha-do-admin-1";
    static final String NOVA = "outra-senha-do-admin-2";

    @Autowired
    MockMvc mvc;

    @Autowired
    AdministradorRepository administradores;

    @Autowired
    PasswordEncoder senhas;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    long id;

    String tokenDeAdmin() throws Exception {
        id = administradores.saveAndFlush(
                new Administrador("admin", "Administrador", "equipe@mapae.com.br", senhas.encode(SENHA))).getId();
        return "Bearer " + JsonPath.read(entrar("admin", SENHA).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    ResultActions entrar(String login, String senha) throws Exception {
        return mvc.perform(post("/api/v1/auth/admins/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"%s\",\"senha\":\"%s\"}".formatted(login, senha)));
    }

    ResultActions trocar(String token, String atual, String nova) throws Exception {
        return mvc.perform(put("/api/v1/contas/eu/senha").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"%s\",\"novaSenha\":\"%s\"}".formatted(atual, nova)));
    }

    @Test
    void contasEuDevolveOsDadosDoAdmin() throws Exception {
        String token = tokenDeAdmin();
        mvc.perform(get("/api/v1/contas/eu").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.nome").value("Administrador"))
                .andExpect(jsonPath("$.email").value("equipe@mapae.com.br"))
                .andExpect(jsonPath("$.tipoPerfil").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.primeiroAcesso").value(true))
                .andExpect(jsonPath("$.criadoEm").exists())
                .andExpect(jsonPath("$", not(hasKey("senhaHash"))))
                .andExpect(jsonPath("$", not(hasKey("cep"))))
                .andExpect(jsonPath("$", not(hasKey("dataNascimento"))));
    }

    @Test
    void conclusaoDoPrimeiroAcessoDoAdmin() throws Exception {
        String token = tokenDeAdmin();
        mvc.perform(post("/api/v1/contas/eu/primeiro-acesso/conclusao").header("Authorization", token))
                .andExpect(status().isNoContent());
        em.flush();
        assertThat(jdbc.queryForObject("SELECT primeiro_acesso FROM administrador WHERE id = ?", Boolean.class, id))
                .isFalse();
        mvc.perform(post("/api/v1/contas/eu/primeiro-acesso/conclusao").header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/contas/eu").header("Authorization", token))
                .andExpect(jsonPath("$.primeiroAcesso").value(false));
    }

    @Test
    void trocaDeSenhaDoAdmin() throws Exception {
        String token = tokenDeAdmin();
        trocar(token, SENHA, NOVA).andExpect(status().isNoContent());
        em.flush();
        String hash = jdbc.queryForObject("SELECT senha_hash FROM administrador WHERE id = ?", String.class, id);
        assertThat(senhas.matches(NOVA, hash)).isTrue();
        entrar("admin", NOVA).andExpect(status().isOk());
        entrar("admin", SENHA).andExpect(status().isUnauthorized());
    }

    @Test
    void trocaDeSenhaDoAdminComSenhaAtualErradaDa400() throws Exception {
        String token = tokenDeAdmin();
        trocar(token, "senha-errada", NOVA).andExpect(status().isBadRequest());
        entrar("admin", SENHA).andExpect(status().isOk());
    }
}
