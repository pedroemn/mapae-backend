package br.com.mapae.locais;

import static br.com.mapae.locais.ApoioAdminLocais.ADMIN_ID;
import static br.com.mapae.locais.ApoioAdminLocais.ROTA;
import static br.com.mapae.locais.ApoioAdminLocais.com;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.locais.dominio.Local;
import br.com.mapae.locais.dominio.LocalRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** GET /api/v1/admin/locais e /{id} (spec gestao-de-locais: GLOC-21 a GLOC-24). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class AdminLocaisConsultaTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    EmissorDeToken emissor;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    @Autowired
    LocalRepository locais;

    ApoioAdminLocais apoio;

    long cafe;
    long barDesativado;
    long eventoEncerrado;
    long loja;

    @BeforeEach
    void preparar() {
        apoio = new ApoioAdminLocais(mvc, emissor, jdbc);
    }

    ResultActions listar(String... parametros) throws Exception {
        var requisicao = get(ROTA).header("Authorization", apoio.admin());
        for (int i = 0; i < parametros.length; i += 2) {
            requisicao.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(requisicao);
    }

    /** Um local de cada tipo: ativo, desativado, evento encerrado e loja sem posição. */
    void cadastrarUmDeCada() throws Exception {
        cafe = apoio.idCadastrado(com(com(apoio.corpoValido(), "nome", "Café Alfa"), "categoriaId",
                apoio.categoria("cafe")));
        barDesativado = apoio.idCadastrado(com(apoio.corpoValido(), "nome", "Bar Beta"));
        eventoEncerrado = apoio.idCadastrado(com(apoio.corpoDeEvento(), "nome", "Evento Gama"));
        loja = locais.saveAndFlush(Local.loja("delta", "Loja Delta", "delta@x.com", "49000000", "bar", "h")).getId();
        em.flush();
        jdbc.update("UPDATE local SET situacao = 'DESATIVADO', desativado_por = 7, desativado_em = now() WHERE id = ?",
                barDesativado);
        jdbc.update("UPDATE local SET inicio = '2020-01-01T10:00Z', fim = '2020-01-01T20:00Z' WHERE id = ?",
                eventoEncerrado);
        em.clear();
    }

    // GLOC-21
    @Test
    void listaTrazAtivosDesativadosEventosEncerradosELojasPorNome() throws Exception {
        cadastrarUmDeCada();
        listar()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Bar Beta", "Café Alfa", "Evento Gama",
                        "Loja Delta")))
                .andExpect(jsonPath("$.itens[*].situacao").value(contains("DESATIVADO", "ATIVO", "ATIVO", "ATIVO")))
                .andExpect(jsonPath("$.itens[*].loja").value(contains(false, false, false, true)))
                .andExpect(jsonPath("$.itens[2].fim").value("2020-01-01T20:00:00Z"))
                .andExpect(jsonPath("$.itens[3].latitude").doesNotExist())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalItens").value(4))
                .andExpect(jsonPath("$.totalPaginas").value(1));
    }

    // GLOC-21: sem locais, a página vem vazia
    @Test
    void listaSemLocaisVemVazia() throws Exception {
        listar().andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(0))
                .andExpect(jsonPath("$.totalItens").value(0))
                .andExpect(jsonPath("$.totalPaginas").value(0));
    }

    // GLOC-22
    @Test
    void filtroPorSituacao() throws Exception {
        cadastrarUmDeCada();
        listar("situacao", "DESATIVADO").andExpect(jsonPath("$.itens[*].nome").value(contains("Bar Beta")))
                .andExpect(jsonPath("$.totalItens").value(1));
        listar("situacao", "ATIVO")
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Café Alfa", "Evento Gama", "Loja Delta")));
    }

    // GLOC-22
    @Test
    void filtroPorCategoria() throws Exception {
        cadastrarUmDeCada();
        listar("categoriaId", String.valueOf(apoio.categoria("cafe")))
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Café Alfa")));
        listar("categoriaId", String.valueOf(apoio.categoria("evento")))
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Evento Gama")));
        listar("categoriaId", "999999").andExpect(jsonPath("$.itens.length()").value(0));
    }

    // GLOC-22: contém, sem diferenciar maiúsculas e acentos
    @ParameterizedTest
    @ValueSource(strings = {"cafe", "CAFÉ", "Café Alfa", "afe al", "ÁLFA"})
    void filtroPorNomeSemMaiusculasNemAcentos(String nome) throws Exception {
        cadastrarUmDeCada();
        listar("nome", nome).andExpect(jsonPath("$.itens[*].nome").value(contains("Café Alfa")));
    }

    // GLOC-22: % e _ são procurados como texto, não como curinga
    @ParameterizedTest
    @ValueSource(strings = {"%", "_", "Caf_", "\\"})
    void filtroPorNomeTrataCuringaComoTexto(String nome) throws Exception {
        cadastrarUmDeCada();
        listar("nome", nome).andExpect(jsonPath("$.itens.length()").value(0));
    }

    // GLOC-22
    @Test
    void filtrosCombinados() throws Exception {
        cadastrarUmDeCada();
        listar("situacao", "ATIVO", "categoriaId", String.valueOf(apoio.categoria("bar")))
                .andExpect(jsonPath("$.itens.length()").value(0));
        listar("situacao", "DESATIVADO", "categoriaId", String.valueOf(apoio.categoria("bar")), "nome", "beta")
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Bar Beta")));
    }

    // GLOC-22
    @Test
    void filtroComSituacaoInvalidaDa400() throws Exception {
        listar("situacao", "APAGADO").andExpect(status().isBadRequest());
    }

    void inserirLocais(int quantos) {
        for (int i = 1; i <= quantos; i++) {
            jdbc.update("""
                    INSERT INTO local (nome, posicao)
                    VALUES (?, extensions.ST_GeogFromText('SRID=4326;POINT(-37.05 -10.9)'))""",
                    "Local %02d".formatted(i));
        }
    }

    // GLOC-23
    @Test
    void paginacaoPadraoEhPagina0ComTamanho20() throws Exception {
        inserirLocais(21);
        listar().andExpect(jsonPath("$.itens.length()").value(20))
                .andExpect(jsonPath("$.itens[0].nome").value("Local 01"))
                .andExpect(jsonPath("$.itens[19].nome").value("Local 20"))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalItens").value(21))
                .andExpect(jsonPath("$.totalPaginas").value(2));
        listar("pagina", "1").andExpect(jsonPath("$.itens[*].nome").value(contains("Local 21")))
                .andExpect(jsonPath("$.pagina").value(1));
        listar("tamanho", "5", "pagina", "2")
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Local 11", "Local 12", "Local 13",
                        "Local 14", "Local 15")))
                .andExpect(jsonPath("$.totalPaginas").value(5));
    }

    // GLOC-23
    @Test
    void paginacaoAceitaTamanho1E100() throws Exception {
        inserirLocais(2);
        listar("tamanho", "1").andExpect(status().isOk()).andExpect(jsonPath("$.itens.length()").value(1));
        listar("tamanho", "100").andExpect(status().isOk()).andExpect(jsonPath("$.itens.length()").value(2));
    }

    // GLOC-23
    @ParameterizedTest
    @ValueSource(strings = {"pagina=-1", "tamanho=0", "tamanho=101"})
    void paginacaoForaDosLimitesDa400(String parametro) throws Exception {
        String[] partes = parametro.split("=");
        listar(partes[0], partes[1]).andExpect(status().isBadRequest());
    }

    // GLOC-23 (Verificador): uma página depois do fim vem vazia, com os totais, mesmo quando
    // pagina * tamanho passa do maior int
    @ParameterizedTest
    @ValueSource(strings = {"3", "30000000", "2147483647"})
    void paginacaoDepoisDoFimDevolvePaginaVaziaComOsTotais(String pagina) throws Exception {
        inserirLocais(2);
        listar("pagina", pagina, "tamanho", "100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(0))
                .andExpect(jsonPath("$.pagina").value(Integer.parseInt(pagina)))
                .andExpect(jsonPath("$.tamanho").value(100))
                .andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(1));
    }

    // GLOC-24
    @Test
    void detalheTrazOLocalCompletoComHistorico() throws Exception {
        long id = apoio.idCadastrado(apoio.corpoValido());
        em.flush();
        em.clear();
        mvc.perform(get(ROTA + "/" + id).header("Authorization", apoio.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Bar do Zé"))
                .andExpect(jsonPath("$.descricao").value("Bar com música ao vivo."))
                .andExpect(jsonPath("$.categoria.slug").value("bar"))
                .andExpect(jsonPath("$.endereco.logradouro").value("Rua João Pessoa"))
                .andExpect(jsonPath("$.endereco.cep").value("49010000"))
                .andExpect(jsonPath("$.latitude").value(-10.91))
                .andExpect(jsonPath("$.longitude").value(-37.05))
                .andExpect(jsonPath("$.horarios[*].diaSemana").value(contains("SEXTA", "SABADO")))
                .andExpect(jsonPath("$.horarios[0].abre").value("18:00"))
                .andExpect(jsonPath("$.horarios[0].fecha").value("02:00"))
                .andExpect(jsonPath("$.faixaPreco").value("MEDIO"))
                .andExpect(jsonPath("$.fotos[*].chave").value(contains("locais/bar-do-ze/capa.jpg",
                        "locais/bar-do-ze/salao.jpg")))
                .andExpect(jsonPath("$.fotos[*].url").value(contains("locais/bar-do-ze/capa.jpg",
                        "locais/bar-do-ze/salao.jpg")))
                .andExpect(jsonPath("$.fotos[*].ordem").value(contains(0, 1)))
                .andExpect(jsonPath("$.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.loja").value(false))
                .andExpect(jsonPath("$.criadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.criadoEm").isNotEmpty())
                .andExpect(jsonPath("$.atualizadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.atualizadoEm").isNotEmpty())
                .andExpect(jsonPath("$.desativadoPor").doesNotExist())
                .andExpect(jsonPath("$.desativadoEm").doesNotExist());
    }

    // GLOC-24: o histórico de desativação aparece no detalhe
    @Test
    void detalheDeDesativadoTrazQuemDesativouEQuando() throws Exception {
        cadastrarUmDeCada();
        jdbc.update("UPDATE local SET desativado_em = '2026-11-28T12:00Z' WHERE id = ?", barDesativado);
        mvc.perform(get(ROTA + "/" + barDesativado).header("Authorization", apoio.admin()))
                .andExpect(jsonPath("$.situacao").value("DESATIVADO"))
                .andExpect(jsonPath("$.desativadoPor").value(7))
                .andExpect(jsonPath("$.desativadoEm").value("2026-11-28T12:00:00Z"));
    }

    // GLOC-24: a loja aparece como loja, mesmo sem posição
    @Test
    void detalheDeLojaMostraLojaSemPosicao() throws Exception {
        cadastrarUmDeCada();
        mvc.perform(get(ROTA + "/" + loja).header("Authorization", apoio.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Loja Delta"))
                .andExpect(jsonPath("$.loja").value(true))
                .andExpect(jsonPath("$.latitude").doesNotExist())
                .andExpect(jsonPath("$.endereco.cep").value("49000000"))
                .andExpect(jsonPath("$.horarios.length()").value(0));
    }

    // GLOC-24
    @Test
    void detalheDeIdInexistenteDa404() throws Exception {
        mvc.perform(get(ROTA + "/999999").header("Authorization", apoio.admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
