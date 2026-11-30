package br.com.mapae.administracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.administracao.dominio.Administrador;
import br.com.mapae.administracao.dominio.AdministradorRepository;
import br.com.mapae.compartilhado.seguranca.CredenciaisInvalidasException;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** POST /api/v1/auth/admins/login (spec gestao-de-locais: GLOC-04 e GLOC-05). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class LoginAdminTests {

    static final String ROTA = "/api/v1/auth/admins/login";
    static final String SENHA = "senha-do-admin-1";

    @Autowired
    MockMvc mvc;

    @Autowired
    AdministradorRepository administradores;

    @Autowired
    PasswordEncoder senhas;

    @Autowired
    JwtDecoder decoder;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    long criarAdmin() {
        return administradores.saveAndFlush(
                new Administrador("admin", "Administrador", "equipe@mapae.com.br", senhas.encode(SENHA))).getId();
    }

    ResultActions entrar(String login, String senha) throws Exception {
        return mvc.perform(post(ROTA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"%s\",\"senha\":\"%s\"}".formatted(login, senha)));
    }

    // GLOC-04
    @ParameterizedTest
    @ValueSource(strings = {"admin", "ADMIN", "equipe@mapae.com.br", "Equipe@Mapae.com.br"})
    void loginValidoPorUsernameOuEmailDevolveTokenDeAdmin(String login) throws Exception {
        long id = criarAdmin();
        String resposta = entrar(login, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoToken").value("Bearer"))
                .andExpect(jsonPath("$.tipoPerfil").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.primeiroAcesso").value(true))
                .andReturn().getResponse().getContentAsString();

        Jwt token = decoder.decode(JsonPath.read(resposta, "$.token"));
        assertThat(token.getSubject()).isEqualTo(String.valueOf(id));
        assertThat(token.getClaimAsString("perfil")).isEqualTo("ADMIN");
    }

    // GLOC-05: login inexistente e senha errada têm a mesma resposta
    @Test
    void loginOuSenhaErradosDaoOMesmo401() throws Exception {
        criarAdmin();
        String senhaErrada = entrar("admin", "senha-errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(CredenciaisInvalidasException.MENSAGEM))
                .andExpect(jsonPath("$", not(hasKey("token"))))
                .andReturn().getResponse().getContentAsString();
        String loginInexistente = entrar("ninguem", SENHA)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(CredenciaisInvalidasException.MENSAGEM))
                .andExpect(jsonPath("$", not(hasKey("token"))))
                .andReturn().getResponse().getContentAsString();
        assertThat(loginInexistente).isEqualTo(senhaErrada);
    }

    // GLOC-05: senha certa, conta não ATIVO
    @ParameterizedTest
    @ValueSource(strings = {"INATIVO", "BLOQUEADO"})
    void contaNaoAtivaComSenhaCertaDa403SemToken(String situacao) throws Exception {
        criarAdmin();
        jdbc.update("UPDATE administrador SET status = ?", situacao);
        em.clear();
        entrar("admin", SENHA)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusConta").value(situacao))
                .andExpect(jsonPath("$", not(hasKey("token"))));
    }
}
