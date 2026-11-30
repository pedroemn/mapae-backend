package br.com.mapae.administracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.administracao.aplicacao.AdminInicialConfig;
import br.com.mapae.administracao.aplicacao.AdminPropriedades;
import br.com.mapae.administracao.aplicacao.ContasDeAdministrador;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Admin criado na subida (spec gestao-de-locais: GLOC-02 e GLOC-03). */
@SpringBootTest(properties = {"mapae.admin.email=Equipe@Mapae.com.br", "mapae.admin.senha=senha-do-admin-1"})
@Import(BancoDeTesteConfig.class)
class AdminInicialTests {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder senhas;

    @Autowired
    ContasDeAdministrador contas;

    @Autowired
    @Qualifier("adminInicial")
    ApplicationRunner adminInicial;

    private Map<String, Object> unicoAdmin() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM administrador", Integer.class)).isEqualTo(1);
        return jdbc.queryForMap("SELECT * FROM administrador");
    }

    private ApplicationRunner subidaCom(String email, String senha) {
        return new AdminInicialConfig().adminInicial(new AdminPropriedades(email, senha), contas);
    }

    // GLOC-02
    @Test
    void criaOAdminNaSubidaAtivoEComPrimeiroAcessoPendente() {
        Map<String, Object> admin = unicoAdmin();
        assertThat(admin).containsEntry("username", "admin").containsEntry("email", "equipe@mapae.com.br")
                .containsEntry("status", "ATIVO").containsEntry("primeiro_acesso", true)
                .containsEntry("tipo_perfil", "ADMIN");
        assertThat(senhas.matches("senha-do-admin-1", (String) admin.get("senha_hash"))).isTrue();
    }

    // GLOC-03: a segunda subida, com as mesmas variáveis, não cria outro admin
    @Test
    void naoDuplicaNaSegundaSubida() throws Exception {
        Map<String, Object> antes = unicoAdmin();
        adminInicial.run(null);
        assertThat(unicoAdmin()).isEqualTo(antes);
    }

    // GLOC-03: com admin existente, variáveis diferentes não alteram o admin
    @Test
    void naoDuplicaNemAlteraComOutrasVariaveis() throws Exception {
        Map<String, Object> antes = unicoAdmin();
        subidaCom("outro@mapae.com.br", "outra-senha-2").run(null);
        assertThat(unicoAdmin()).isEqualTo(antes);
    }

    // Design: uma senha que não passa no SenhaValida impede a subida, com o nome da variável no erro
    @Test
    void senhaInvalidaImpedeASubida() {
        assertThatThrownBy(() -> subidaCom("outro@mapae.com.br", "curta").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAPAE_ADMIN_SENHA");
    }
}
