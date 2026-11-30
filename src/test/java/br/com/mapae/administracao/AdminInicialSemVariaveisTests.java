package br.com.mapae.administracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.administracao.aplicacao.AdminInicialConfig;
import br.com.mapae.administracao.aplicacao.AdminPropriedades;
import br.com.mapae.administracao.aplicacao.ContasDeAdministrador;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Sem MAPAE_ADMIN_EMAIL e MAPAE_ADMIN_SENHA, a aplicação sobe sem admin (spec gestao-de-locais: GLOC-03). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
class AdminInicialSemVariaveisTests {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ContasDeAdministrador contas;

    private int admins() {
        return jdbc.queryForObject("SELECT count(*) FROM administrador", Integer.class);
    }

    @Test
    void semAsVariaveisASubidaNaoCriaAdmin() throws Exception {
        assertThat(admins()).isZero();
        new AdminInicialConfig().adminInicial(new AdminPropriedades("", ""), contas).run(null);
        assertThat(admins()).isZero();
    }

    @Test
    void comSoUmaDasVariaveisASubidaNaoCriaAdmin() throws Exception {
        new AdminInicialConfig().adminInicial(new AdminPropriedades("equipe@mapae.com.br", null), contas).run(null);
        new AdminInicialConfig().adminInicial(new AdminPropriedades(null, "senha-do-admin-1"), contas).run(null);
        assertThat(admins()).isZero();
    }
}
