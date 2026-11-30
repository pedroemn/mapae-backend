package br.com.mapae.administracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.administracao.dominio.Administrador;
import br.com.mapae.administracao.dominio.AdministradorRepository;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Tabela administrador (spec gestao-de-locais: GLOC-01). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class AdministradorSchemaTests {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AdministradorRepository administradores;

    private Map<String, String> colunas() {
        return jdbc.queryForList("""
                SELECT column_name, data_type || ':' || is_nullable AS tipo
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'administrador'
                """).stream()
                .collect(Collectors.toMap(c -> (String) c.get("column_name"), c -> (String) c.get("tipo")));
    }

    private void inserir(String username, String email, String tipoPerfil) {
        jdbc.update("""
                INSERT INTO administrador (username, nome, email, senha_hash, tipo_perfil)
                VALUES (?, 'Adm', ?, 'h', ?)
                """, username, email, tipoPerfil);
    }

    @Test
    void tabelaAdministradorTemAsColunasDeConta() {
        assertThat(colunas()).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                Map.entry("id", "bigint:NO"),
                Map.entry("username", "character varying:NO"),
                Map.entry("nome", "character varying:NO"),
                Map.entry("email", "character varying:NO"),
                Map.entry("senha_hash", "character varying:NO"),
                Map.entry("primeiro_acesso", "boolean:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("tipo_perfil", "character varying:NO"),
                Map.entry("criado_em", "timestamp with time zone:NO"),
                Map.entry("atualizado_em", "timestamp with time zone:NO")));
    }

    @Test
    void tipoPerfilSoAceitaAdmin() {
        inserir("adm", "adm@x.com", "ADMIN");
        assertThatThrownBy(() -> inserir("ana", "ana@x.com", "USUARIO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_administrador_tipo_perfil");
    }

    @Test
    void usernameEhUnicoSemDiferenciarMaiusculas() {
        inserir("adm", "a1@x.com", "ADMIN");
        assertThatThrownBy(() -> inserir("ADM", "a2@x.com", "ADMIN"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_administrador_username");
    }

    @Test
    void emailEhUnicoSemDiferenciarMaiusculas() {
        inserir("adm", "adm@x.com", "ADMIN");
        assertThatThrownBy(() -> inserir("outro", "ADM@X.COM", "ADMIN"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_administrador_email");
    }

    @Test
    void administradorTemRlsLigadoESemPoliticas() {
        Boolean rls = jdbc.queryForObject(
                "SELECT relrowsecurity FROM pg_class WHERE oid = 'public.administrador'::regclass", Boolean.class);
        Integer politicas = jdbc.queryForObject(
                "SELECT count(*) FROM pg_policy WHERE polrelid = 'public.administrador'::regclass", Integer.class);
        assertThat(rls).isTrue();
        assertThat(politicas).isZero();
    }

    @Test
    void mapeamentoDoAdministradorGravaOsCampos() {
        Administrador salvo = administradores.saveAndFlush(
                new Administrador("Admin", "Administrador", "Admin@X.com", "$2a$10$hash"));
        Map<String, Object> linha = jdbc.queryForMap("SELECT * FROM administrador WHERE id = ?", salvo.getId());
        assertThat(linha).containsEntry("username", "admin").containsEntry("email", "admin@x.com")
                .containsEntry("nome", "Administrador").containsEntry("primeiro_acesso", true)
                .containsEntry("status", "ATIVO").containsEntry("tipo_perfil", "ADMIN");
    }
}
