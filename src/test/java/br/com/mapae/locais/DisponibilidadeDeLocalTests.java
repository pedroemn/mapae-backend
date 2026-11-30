package br.com.mapae.locais;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.MapaeApplication;
import br.com.mapae.locais.aplicacao.DisponibilidadeDeLocal;
import br.com.mapae.locais.dominio.Local;
import br.com.mapae.locais.dominio.LocalRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.NamedInterface;
import org.springframework.transaction.annotation.Transactional;

/** DisponibilidadeDeLocal.aceitaInteracao (spec gestao-de-locais: GLOC-37, AD-048). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class DisponibilidadeDeLocalTests {

    @Autowired
    DisponibilidadeDeLocal disponibilidade;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LocalRepository locais;

    long inserir(String situacao, String inicio, String fim) {
        return jdbc.queryForObject("""
                INSERT INTO local (nome, posicao, situacao, categoria_id, inicio, fim)
                VALUES ('L', extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)'), ?,
                        CASE WHEN CAST(? AS text) IS NULL THEN NULL ELSE (SELECT id FROM categoria WHERE slug = 'evento') END,
                        CAST(? AS timestamptz), CAST(? AS timestamptz))
                RETURNING id""", Long.class, situacao, inicio, inicio, fim);
    }

    @Test
    void localAtivoAceitaInteracao() {
        assertThat(disponibilidade.aceitaInteracao(inserir("ATIVO", null, null))).isTrue();
    }

    @Test
    void localInexistenteNaoAceita() {
        assertThat(disponibilidade.aceitaInteracao(999999)).isFalse();
    }

    @Test
    void localDesativadoNaoAceita() {
        assertThat(disponibilidade.aceitaInteracao(inserir("DESATIVADO", null, null))).isFalse();
    }

    @Test
    void eventoEncerradoNaoAceita() {
        assertThat(disponibilidade.aceitaInteracao(
                inserir("ATIVO", "2020-01-01T10:00Z", "2020-01-01T20:00Z"))).isFalse();
    }

    @Test
    void eventoQueAcabouDeTerminarNaoAceita() {
        long id = jdbc.queryForObject("""
                INSERT INTO local (nome, posicao, situacao, inicio, fim)
                VALUES ('L', extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)'), 'ATIVO',
                        now() - interval '2 hours', now() - interval '1 second')
                RETURNING id""", Long.class);
        assertThat(disponibilidade.aceitaInteracao(id)).isFalse();
    }

    @Test
    void eventoFuturoEEmAndamentoAceitam() {
        assertThat(disponibilidade.aceitaInteracao(
                inserir("ATIVO", "2099-01-01T10:00Z", "2099-01-01T20:00Z"))).isTrue();
        assertThat(disponibilidade.aceitaInteracao(
                inserir("ATIVO", "2020-01-01T10:00Z", "2099-01-01T20:00Z"))).isTrue();
    }

    @Test
    void eventoFuturoDesativadoNaoAceita() {
        assertThat(disponibilidade.aceitaInteracao(
                inserir("DESATIVADO", "2099-01-01T10:00Z", "2099-01-01T20:00Z"))).isFalse();
    }

    // Sem posição, a loja fica fora do mapa, mas a regra da GLOC-37 não pede posição
    @Test
    void lojaAtivaSemPosicaoAceita() {
        long loja = locais.saveAndFlush(Local.loja("bar", "Bar", "bar@x.com", "49000000", null, "h")).getId();
        assertThat(disponibilidade.aceitaInteracao(loja)).isTrue();
    }

    // AD-048: a interface é a porta pública de locais para os outros módulos
    @Test
    void interfaceEhUmaNamedInterfaceDoModuloLocais() {
        NamedInterface porta = ApplicationModules.of(MapaeApplication.class).getModuleByName("locais").orElseThrow()
                .getNamedInterfaces().getByName("disponibilidade").orElseThrow();
        assertThat(porta.contains(DisponibilidadeDeLocal.class)).isTrue();
    }
}
