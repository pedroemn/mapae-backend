package br.com.mapae.compartilhado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.ContaAutenticada;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/v1/admin/** exige perfil ADMIN (spec gestao-de-locais: GLOC-07 a GLOC-09, AD-041).
 * Uma rota de teste sob /admin conta quantas vezes foi atendida, para provar que o 401 e o 403
 * não chegam a executar nada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({BancoDeTesteConfig.class, SegurancaAdminTests.RotaDeAdmin.class})
class SegurancaAdminTests {

    static final String ROTA = "/api/v1/admin/teste";
    static final String TOKEN_INVALIDO = "Token ausente, inválido ou expirado";

    @Autowired
    MockMvc mvc;

    @Autowired
    EmissorDeToken emissor;

    @Autowired
    JwtEncoder encoder;

    @Autowired
    ControllerDeAdmin rota;

    @BeforeEach
    void zerarChamadas() {
        rota.chamadas.set(0);
    }

    String bearer(TipoPerfil perfil) {
        return "Bearer " + emissor.emitir(1L, perfil).token();
    }

    static String assinar(JwtEncoder encoder, TipoPerfil perfil, Instant expiraEm) {
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("1").claim("perfil", perfil.name())
                .issuedAt(expiraEm.minusSeconds(3600)).expiresAt(expiraEm).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    ResultActions chamar(String autorizacao) throws Exception {
        var requisicao = post(ROTA).contentType(MediaType.APPLICATION_JSON).content("{}");
        return mvc.perform(autorizacao == null ? requisicao : requisicao.header("Authorization", autorizacao));
    }

    void esperar401(ResultActions resposta) throws Exception {
        resposta.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(TOKEN_INVALIDO));
        assertThat(rota.chamadas).hasValue(0);
    }

    // GLOC-07
    @Test
    void semTokenDa401EmProblemDetails() throws Exception {
        esperar401(chamar(null));
    }

    // GLOC-07
    @Test
    void semTokenValidoPorTokenMalformadoDa401() throws Exception {
        esperar401(chamar("Bearer nao-e-um-jwt"));
    }

    // GLOC-07: o mesmo perfil ADMIN, mas com o token expirado
    @Test
    void semTokenValidoPorTokenExpiradoDa401() throws Exception {
        esperar401(chamar("Bearer " + assinar(encoder, TipoPerfil.ADMIN, Instant.now().minusSeconds(120))));
    }

    // GLOC-07: perfil ADMIN assinado com outro segredo
    @Test
    void semTokenValidoPorOutroSegredoDa401() throws Exception {
        JwtEncoder outro = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                "outro-segredo-com-mais-de-32-caracteres".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        esperar401(chamar("Bearer " + assinar(outro, TipoPerfil.ADMIN, Instant.now().plusSeconds(3600))));
    }

    // GLOC-08
    @ParameterizedTest
    @EnumSource(value = TipoPerfil.class, names = {"USUARIO", "LOJA"})
    void tokenDeUsuarioOuLojaDa403(TipoPerfil perfil) throws Exception {
        chamar(bearer(perfil))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("O perfil do token não tem acesso a esta rota"));
        assertThat(rota.chamadas).hasValue(0);
    }

    // GLOC-08: a regra cobre qualquer caminho sob /admin, inclusive um que ainda não existe
    @Test
    void tokenDeUsuarioEmRotaDeAdminQueNaoExisteDa403() throws Exception {
        mvc.perform(get("/api/v1/admin/qualquer/coisa").header("Authorization", bearer(TipoPerfil.USUARIO)))
                .andExpect(status().isForbidden());
    }

    // GLOC-09
    @Test
    void tokenDeAdminEhAtendido() throws Exception {
        chamar(bearer(TipoPerfil.ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.perfil").value("ADMIN"));
        assertThat(rota.chamadas).hasValue(1);
    }

    /**
     * As 6 rotas reais de /admin/locais (Verificador: a matriz pede 401, 403 e atendimento em cada uma).
     * O status do admin mostra que a requisição passou da segurança e chegou ao controller:
     * a lista responde 200; id inexistente, 404; corpo vazio, 400 da validação.
     */
    static Stream<Arguments> rotasReaisDeAdmin() {
        return Stream.of(
                Arguments.of(HttpMethod.POST, "/api/v1/admin/locais", 400),
                Arguments.of(HttpMethod.GET, "/api/v1/admin/locais", 200),
                Arguments.of(HttpMethod.GET, "/api/v1/admin/locais/999999", 404),
                Arguments.of(HttpMethod.PUT, "/api/v1/admin/locais/999999", 400),
                Arguments.of(HttpMethod.POST, "/api/v1/admin/locais/999999/desativacao", 404),
                Arguments.of(HttpMethod.DELETE, "/api/v1/admin/locais/999999/desativacao", 404));
    }

    ResultActions chamarRota(HttpMethod metodo, String caminho, String autorizacao) throws Exception {
        var requisicao = request(metodo, caminho).contentType(MediaType.APPLICATION_JSON).content("{}");
        return mvc.perform(autorizacao == null ? requisicao : requisicao.header("Authorization", autorizacao));
    }

    // GLOC-07, nas rotas reais
    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rotasReaisDeAdmin")
    void semTokenNasRotasReaisDeAdminDa401(HttpMethod metodo, String caminho, int statusDoAdmin) throws Exception {
        chamarRota(metodo, caminho, null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(TOKEN_INVALIDO));
        chamarRota(metodo, caminho, "Bearer nao-e-um-jwt").andExpect(status().isUnauthorized());
    }

    // GLOC-08, nas rotas reais
    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rotasReaisDeAdmin")
    void tokenDeUsuarioOuLojaNasRotasReaisDa403(HttpMethod metodo, String caminho, int statusDoAdmin)
            throws Exception {
        for (TipoPerfil perfil : new TipoPerfil[] {TipoPerfil.USUARIO, TipoPerfil.LOJA}) {
            chamarRota(metodo, caminho, bearer(perfil))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("O perfil do token não tem acesso a esta rota"));
        }
    }

    // GLOC-09, nas rotas reais
    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rotasReaisDeAdmin")
    void tokenDeAdminNasRotasReaisChegaAoController(HttpMethod metodo, String caminho, int statusDoAdmin)
            throws Exception {
        chamarRota(metodo, caminho, bearer(TipoPerfil.ADMIN)).andExpect(status().is(statusDoAdmin));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RotaDeAdmin {
        @Bean
        ControllerDeAdmin controllerDeAdmin() {
            return new ControllerDeAdmin();
        }
    }

    @RestController
    static class ControllerDeAdmin {
        final AtomicInteger chamadas = new AtomicInteger();

        @PostMapping(ROTA)
        Map<String, Object> atender(@AuthenticationPrincipal Jwt token) {
            chamadas.incrementAndGet();
            ContaAutenticada conta = ContaAutenticada.de(token);
            return Map.of("id", conta.id(), "perfil", conta.perfil().name());
        }
    }
}
