package br.com.mapae.locais;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.locais.dominio.DiaSemana;
import br.com.mapae.locais.dominio.Endereco;
import br.com.mapae.locais.dominio.FaixaPreco;
import br.com.mapae.locais.dominio.HorarioFuncionamento;
import br.com.mapae.locais.dominio.Local;
import br.com.mapae.locais.dominio.LocalRepository;
import br.com.mapae.locais.dominio.SituacaoLocal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Migração da gestão de locais (spec gestao-de-locais: GLOC-10 e GLOC-38; design: Data Models). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class GestaoLocaisSchemaTests {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LocalRepository locais;

    @Autowired
    PostgreSQLContainer banco;

    private Map<String, String> colunas(String tabela) {
        return jdbc.queryForList("""
                SELECT column_name, data_type || ':' || is_nullable AS tipo
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ?
                """, tabela).stream()
                .collect(Collectors.toMap(c -> (String) c.get("column_name"), c -> (String) c.get("tipo")));
    }

    private boolean rls(String tabela) {
        return jdbc.queryForObject("SELECT relrowsecurity FROM pg_class WHERE oid = ?::regclass", Boolean.class,
                "public." + tabela);
    }

    /** Local mínimo com posição, como os do V2; devolve o id. */
    private long inserirLocal() {
        return jdbc.queryForObject("""
                INSERT INTO local (nome, posicao)
                VALUES ('L', extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)')) RETURNING id
                """, Long.class);
    }

    private long categoria(String slug) {
        return jdbc.queryForObject("SELECT id FROM categoria WHERE slug = ?", Long.class, slug);
    }

    // GLOC-10
    @Test
    void categoriasDaMigracaoSaoAsOnzeDaSpec() {
        List<Map<String, Object>> categorias = jdbc.queryForList("SELECT slug, nome, icone FROM categoria");
        assertThat(categorias).extracting(c -> c.get("slug")).containsExactlyInAnyOrder("restaurante", "bar",
                "cafe", "praia", "ponto-turistico", "casa-de-show", "parque", "shopping", "cultura", "evento",
                "outro");
        assertThat(categorias).allSatisfy(c -> {
            assertThat((String) c.get("nome")).isNotBlank();
            assertThat((String) c.get("icone")).isNotBlank();
        });
    }

    // GLOC-10
    @Test
    void categoriasTemSlugUnicoERls() {
        assertThat(colunas("categoria")).containsExactlyInAnyOrderEntriesOf(Map.of(
                "id", "bigint:NO", "slug", "character varying:NO", "nome", "character varying:NO",
                "icone", "character varying:NO"));
        assertThat(rls("categoria")).isTrue();
        // Por último: depois de uma violação, o PostgreSQL recusa os comandos seguintes da transação
        assertThatThrownBy(() -> jdbc.update("INSERT INTO categoria (slug, nome, icone) VALUES ('bar', 'B', 'b')"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uq_categoria_slug");
    }

    @Test
    void localGanhaAsColunasDoDesignAnulaveisESituacaoObrigatoria() {
        assertThat(colunas("local")).containsAllEntriesOf(Map.ofEntries(
                Map.entry("descricao", "character varying:YES"),
                Map.entry("categoria_id", "bigint:YES"),
                Map.entry("logradouro", "character varying:YES"),
                Map.entry("numero", "character varying:YES"),
                Map.entry("complemento", "character varying:YES"),
                Map.entry("bairro", "character varying:YES"),
                Map.entry("cidade", "character varying:YES"),
                Map.entry("uf", "character varying:YES"),
                Map.entry("faixa_preco", "character varying:YES"),
                Map.entry("inicio", "timestamp with time zone:YES"),
                Map.entry("fim", "timestamp with time zone:YES"),
                Map.entry("situacao", "character varying:NO"),
                Map.entry("criado_por", "bigint:YES"),
                Map.entry("atualizado_por", "bigint:YES"),
                Map.entry("desativado_por", "bigint:YES"),
                Map.entry("local_criado_em", "timestamp with time zone:YES"),
                Map.entry("local_atualizado_em", "timestamp with time zone:YES"),
                Map.entry("desativado_em", "timestamp with time zone:YES")));
        assertThat(colunas("local")).hasSize(13 + 18);
        assertThat(jdbc.queryForObject("SELECT situacao FROM local WHERE id = ?", String.class, inserirLocal()))
                .isEqualTo("ATIVO");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE indexname = 'idx_local_situacao'",
                Integer.class)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "uf = 'se'|ck_local_uf",
            "uf = 'S1'|ck_local_uf",
            "faixa_preco = 'CARO'|ck_local_faixa_preco",
            "situacao = 'APAGADO'|ck_local_situacao",
            "inicio = '2026-12-01T10:00Z', fim = '2026-12-01T10:00Z'|ck_local_periodo",
            "inicio = '2026-12-01T10:00Z', fim = '2026-12-01T09:00Z'|ck_local_periodo",
            "categoria_id = 999999|fk_local_categoria"})
    void restricoesDoLocalRecusamValoresForaDaRegra(String caso) {
        String[] partes = caso.split("\\|");
        long id = inserirLocal();
        assertThatThrownBy(() -> jdbc.update("UPDATE local SET " + partes[0] + " WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining(partes[1]);
    }

    @Test
    void restricoesDoLocalAceitamValoresValidos() {
        long id = inserirLocal();
        jdbc.update("""
                UPDATE local SET uf = 'SE', faixa_preco = 'MUITO_ALTO', situacao = 'DESATIVADO',
                       inicio = '2026-12-01T10:00Z', fim = '2026-12-01T10:01Z', categoria_id = ?
                WHERE id = ?""", categoria("evento"), id);
        assertThat(jdbc.queryForObject("SELECT situacao FROM local WHERE id = ?", String.class, id))
                .isEqualTo("DESATIVADO");
    }

    @Test
    void horariosAceitamFaixaQuePassaDaMeiaNoiteETemRls() {
        long id = inserirLocal();
        jdbc.update("INSERT INTO local_horario (local_id, dia_semana, abre, fecha) VALUES (?, 'SEXTA', '18:00', '02:00')",
                id);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM local_horario WHERE local_id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThat(rls("local_horario")).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"'FERIADO', '08:00', '12:00'|ck_local_horario_dia",
            "'SEGUNDA', '08:00', '08:00'|ck_local_horario_faixa"})
    void horarioRecusaDiaInvalidoEFaixaVazia(String caso) {
        String[] partes = caso.split("\\|");
        long id = inserirLocal();
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO local_horario (local_id, dia_semana, abre, fecha) VALUES (?, " + partes[0] + ")", id))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining(partes[1]);
    }

    @Test
    void horarioExigeLocalExistente() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO local_horario (local_id, dia_semana, abre, fecha) VALUES (999999, 'SEGUNDA', '08:00', '12:00')"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("local_horario_local_id_fkey");
    }

    private void inserirFoto(long local, String chave, int ordem) {
        jdbc.update("INSERT INTO local_foto (local_id, chave, ordem) VALUES (?, ?, ?)", local, chave, ordem);
    }

    @Test
    void fotosDeLocaisDiferentesPodemRepetirChaveEOrdemETemRls() {
        long id = inserirLocal();
        long outro = inserirLocal();
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
        inserirFoto(id, "locais/1/capa.jpg", 0);
        inserirFoto(outro, "locais/1/capa.jpg", 0);
        inserirFoto(id, "locais/1/outra.jpg", 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM local_foto", Integer.class)).isEqualTo(3);
        assertThat(rls("local_foto")).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"locais/1/capa.jpg|1|uq_local_foto_chave", "locais/1/outra.jpg|0|uq_local_foto_ordem"})
    void fotoNaoRepeteChaveNemOrdemNoMesmoLocal(String caso) {
        String[] partes = caso.split("\\|");
        long id = inserirLocal();
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
        inserirFoto(id, "locais/1/capa.jpg", 0);
        assertThatThrownBy(() -> inserirFoto(id, partes[0], Integer.parseInt(partes[1])))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining(partes[2]);
    }

    @ParameterizedTest
    @ValueSource(strings = {"'locais/1/a.jpg', 10|ck_local_foto_ordem", "'locais/1/a.jpg', -1|ck_local_foto_ordem",
            "'  ', 1|ck_local_foto_chave"})
    void fotoRecusaOrdemForaDe0a9EChaveVazia(String caso) {
        String[] partes = caso.split("\\|");
        long id = inserirLocal();
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO local_foto (local_id, chave, ordem) VALUES (?, " + partes[0] + ")", id))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining(partes[1]);
    }

    // O contexto sobe com ddl-auto=validate e o mapeamento lê o que a migração grava
    @Test
    void mapeamentoDoLocalLeOsCamposNovos() {
        long id = inserirLocal();
        jdbc.update("""
                UPDATE local SET descricao = 'Encontro', categoria_id = ?, logradouro = 'Av. Santos Dumont',
                       numero = '10', complemento = 'Orla', bairro = 'Atalaia', cidade = 'Aracaju', uf = 'SE',
                       faixa_preco = 'BAIXO', inicio = '2026-11-30T19:00Z', fim = '2026-11-30T23:00Z',
                       situacao = 'DESATIVADO', criado_por = 7, atualizado_por = 8, desativado_por = 9,
                       local_criado_em = '2026-11-01T10:00Z', local_atualizado_em = '2026-11-02T10:00Z',
                       desativado_em = '2026-11-03T10:00Z'
                WHERE id = ?""", categoria("evento"), id);
        jdbc.update("INSERT INTO local_horario (local_id, dia_semana, abre, fecha) VALUES (?, 'SEXTA', '22:00', '02:00')",
                id);
        inserirFoto(id, "locais/x/segunda.jpg", 1);
        inserirFoto(id, "locais/x/capa.jpg", 0);

        Local local = locais.findById(id).orElseThrow();

        assertThat(local.getDescricao()).isEqualTo("Encontro");
        assertThat(local.getCategoria().getSlug()).isEqualTo("evento");
        assertThat(local.getCategoria().isEvento()).isTrue();
        assertThat(local.getEndereco())
                .isEqualTo(new Endereco("Av. Santos Dumont", "10", "Orla", "Atalaia", "Aracaju", "SE"));
        assertThat(local.getFaixaPreco()).isEqualTo(FaixaPreco.BAIXO);
        assertThat(local.getInicio()).isEqualTo(Instant.parse("2026-11-30T19:00:00Z"));
        assertThat(local.getFim()).isEqualTo(Instant.parse("2026-11-30T23:00:00Z"));
        assertThat(local.getSituacao()).isEqualTo(SituacaoLocal.DESATIVADO);
        assertThat(local.getCriadoPor()).isEqualTo(7L);
        assertThat(local.getAtualizadoPor()).isEqualTo(8L);
        assertThat(local.getDesativadoPor()).isEqualTo(9L);
        assertThat(local.getCriadoEm()).isEqualTo(Instant.parse("2026-11-01T10:00:00Z"));
        assertThat(local.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-02T10:00:00Z"));
        assertThat(local.getDesativadoEm()).isEqualTo(Instant.parse("2026-11-03T10:00:00Z"));
        assertThat(local.getHorarios()).containsExactly(
                new HorarioFuncionamento(DiaSemana.SEXTA, LocalTime.of(22, 0), LocalTime.of(2, 0)));
        assertThat(local.getFotos()).containsExactly("locais/x/capa.jpg", "locais/x/segunda.jpg");
    }

    @Test
    void localNovoPeloConstrutorNasceAtivo() {
        Local salvo = locais.saveAndFlush(new Local("Novo", -10.9, -37.05));
        assertThat(jdbc.queryForObject("SELECT situacao FROM local WHERE id = ?", String.class, salvo.getId()))
                .isEqualTo("ATIVO");
    }

    // GLOC-38: a migração roda sobre um banco que já tinha um local do V2 e uma loja, sem alterar as linhas
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void linhasAntigasDoLocalContinuamIguaisEAtivas() {
        jdbc.execute("DROP DATABASE IF EXISTS migracao_gestao_locais");
        jdbc.execute("CREATE DATABASE migracao_gestao_locais");
        String url = banco.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/migracao_gestao_locais$1");
        DriverManagerDataSource fonte = new DriverManagerDataSource(url, banco.getUsername(), banco.getPassword());
        JdbcTemplate legado = new JdbcTemplate(fonte);

        Flyway.configure().dataSource(fonte).defaultSchema("flyway").target("20261129120000").load().migrate();
        legado.update("INSERT INTO public.local (nome, posicao) VALUES "
                + "('Antigo', extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)'))");
        legado.update("""
                INSERT INTO public.local (nome, username, email, cep, tipo, senha_hash, primeiro_acesso, status,
                                          tipo_perfil, criado_em, atualizado_em)
                VALUES ('Bar', 'bar', 'bar@x.com', '49000000', 'bar', '$2a$10$hash', false, 'BLOQUEADO', 'LOJA',
                        '2026-11-01T10:00Z', '2026-11-02T10:00Z')""");
        String colunasAntigas = """
                SELECT id, nome, extensions.ST_AsText(posicao) AS posicao, username, email, cep, tipo, senha_hash,
                       primeiro_acesso, status, tipo_perfil, criado_em, atualizado_em
                FROM public.local ORDER BY id""";
        List<Map<String, Object>> antes = legado.queryForList(colunasAntigas);

        Flyway.configure().dataSource(fonte).defaultSchema("flyway").load().migrate();

        assertThat(legado.queryForList(colunasAntigas)).isEqualTo(antes);
        List<Map<String, Object>> novas = legado.queryForList("""
                SELECT situacao, descricao, categoria_id, logradouro, uf, faixa_preco, inicio, fim, criado_por,
                       local_criado_em, desativado_em
                FROM public.local ORDER BY id""");
        Map<String, Object> esperado = new HashMap<>();
        for (String coluna : List.of("descricao", "categoria_id", "logradouro", "uf", "faixa_preco", "inicio",
                "fim", "criado_por", "local_criado_em", "desativado_em")) {
            esperado.put(coluna, null);
        }
        esperado.put("situacao", "ATIVO");
        assertThat(novas).hasSize(2).allSatisfy(linha -> assertThat(linha).isEqualTo(esperado));
    }
}
