package br.com.mapae.locais;

import static br.com.mapae.locais.ApoioAdminLocais.ADMIN_ID;
import static br.com.mapae.locais.ApoioAdminLocais.com;
import static br.com.mapae.locais.ApoioAdminLocais.horario;
import static br.com.mapae.locais.ApoioAdminLocais.sem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** POST /api/v1/admin/locais (spec gestao-de-locais: GLOC-12 a GLOC-20). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
@Transactional
class AdminLocaisCadastroTests {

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

    /** 400 com o campo em `campos`, sem gravar nada. */
    void esperar400NoCampo(ResultActions resposta, String campo) throws Exception {
        resposta.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['" + campo + "']").isNotEmpty());
        em.flush();
        assertThat(apoio.totalDeLocais()).isZero();
    }

    // GLOC-12
    @Test
    void cadastroValidoDa201ComLocationEOLocalCompleto() throws Exception {
        Instant antes = Instant.now().minusSeconds(1);
        String resposta = apoio.cadastrar(apoio.corpoValido())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Bar do Zé"))
                .andExpect(jsonPath("$.descricao").value("Bar com música ao vivo."))
                .andExpect(jsonPath("$.categoria.id").value(apoio.categoria("bar")))
                .andExpect(jsonPath("$.categoria.slug").value("bar"))
                .andExpect(jsonPath("$.categoria.nome").value("Bar"))
                .andExpect(jsonPath("$.categoria.icone").value("bar"))
                .andExpect(jsonPath("$.endereco.logradouro").value("Rua João Pessoa"))
                .andExpect(jsonPath("$.endereco.numero").value("10"))
                .andExpect(jsonPath("$.endereco.complemento").value("Loja 2"))
                .andExpect(jsonPath("$.endereco.bairro").value("Centro"))
                .andExpect(jsonPath("$.endereco.cidade").value("Aracaju"))
                .andExpect(jsonPath("$.endereco.uf").value("SE"))
                .andExpect(jsonPath("$.endereco.cep").value("49010000"))
                .andExpect(jsonPath("$.latitude").value(-10.91))
                .andExpect(jsonPath("$.longitude").value(-37.05))
                .andExpect(jsonPath("$.horarios.length()").value(2))
                .andExpect(jsonPath("$.horarios[0].diaSemana").value("SEXTA"))
                .andExpect(jsonPath("$.horarios[0].abre").value("18:00"))
                .andExpect(jsonPath("$.horarios[0].fecha").value("02:00"))
                .andExpect(jsonPath("$.horarios[1].diaSemana").value("SABADO"))
                .andExpect(jsonPath("$.faixaPreco").value("MEDIO"))
                .andExpect(jsonPath("$.fotos.length()").value(2))
                .andExpect(jsonPath("$.fotos[0].chave").value("locais/bar-do-ze/capa.jpg"))
                .andExpect(jsonPath("$.fotos[0].url").value("locais/bar-do-ze/capa.jpg"))
                .andExpect(jsonPath("$.fotos[0].ordem").value(0))
                .andExpect(jsonPath("$.fotos[1].chave").value("locais/bar-do-ze/salao.jpg"))
                .andExpect(jsonPath("$.fotos[1].ordem").value(1))
                .andExpect(jsonPath("$.inicio").doesNotExist())
                .andExpect(jsonPath("$.fim").doesNotExist())
                .andExpect(jsonPath("$.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.loja").value(false))
                .andExpect(jsonPath("$.criadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.atualizadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.desativadoPor").doesNotExist())
                .andExpect(jsonPath("$.desativadoEm").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(resposta, "$.id")).longValue();
        assertThat(JsonPath.<String>read(resposta, "$.criadoEm"))
                .isEqualTo(JsonPath.<String>read(resposta, "$.atualizadoEm"));

        em.flush();
        Map<String, Object> linha = jdbc.queryForMap("""
                SELECT nome, situacao, criado_por, atualizado_por, local_criado_em, local_atualizado_em, cep, uf,
                       categoria_id, extensions.ST_AsText(posicao) AS posicao, username, email, senha_hash, status,
                       tipo_perfil
                FROM local WHERE id = ?""", id);
        assertThat(linha).containsEntry("nome", "Bar do Zé").containsEntry("situacao", "ATIVO")
                .containsEntry("criado_por", ADMIN_ID).containsEntry("atualizado_por", ADMIN_ID)
                .containsEntry("cep", "49010000").containsEntry("uf", "SE")
                .containsEntry("categoria_id", apoio.categoria("bar"))
                .containsEntry("posicao", "POINT(-37.05 -10.91)")
                .containsEntry("username", null).containsEntry("email", null).containsEntry("senha_hash", null)
                .containsEntry("status", null).containsEntry("tipo_perfil", null);
        Instant criadoEm = ((Timestamp) linha.get("local_criado_em")).toInstant();
        assertThat(criadoEm).isAfter(antes).isBefore(Instant.now().plusSeconds(1));
        assertThat(linha.get("local_atualizado_em")).isEqualTo(linha.get("local_criado_em"));
        // Os horários chegam ao banco como horário de parede, sem deslocamento de fuso
        assertThat(jdbc.queryForList("""
                SELECT dia_semana || ' ' || abre::text || '-' || fecha::text FROM local_horario
                WHERE local_id = ? ORDER BY dia_semana""", String.class, id))
                .containsExactlyInAnyOrder("SEXTA 18:00:00-02:00:00", "SABADO 18:00:00-23:00:00");
        assertThat(jdbc.queryForList("SELECT ordem || ' ' || chave FROM local_foto WHERE local_id = ? ORDER BY ordem",
                String.class, id)).containsExactly("0 locais/bar-do-ze/capa.jpg", "1 locais/bar-do-ze/salao.jpg");
    }

    // GLOC-12
    @Test
    void cadastroValidoDevolveLocationDoLocalCriado() throws Exception {
        var resposta = apoio.cadastrar(apoio.corpoValido()).andExpect(status().isCreated()).andReturn()
                .getResponse();
        long id = ((Number) JsonPath.read(resposta.getContentAsString(), "$.id")).longValue();
        assertThat(resposta.getHeader("Location")).isEqualTo("/api/v1/admin/locais/" + id);
    }

    // GLOC-18: o período é gravado em UTC (AD-012)
    @Test
    void eventoValidoDa201EGravaOPeriodoEmUtc() throws Exception {
        apoio.cadastrar(apoio.corpoDeEvento())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoria.slug").value("evento"))
                .andExpect(jsonPath("$.inicio").value("2026-11-30T19:00:00Z"))
                .andExpect(jsonPath("$.fim").value("2026-12-01T01:00:00Z"))
                .andExpect(jsonPath("$.horarios.length()").value(0));
    }

    static Stream<String> obrigatorios() {
        return Stream.of("nome", "descricao", "categoriaId", "endereco", "endereco.logradouro", "endereco.bairro",
                "endereco.cidade", "endereco.uf", "endereco.cep", "latitude", "longitude");
    }

    // GLOC-13
    @ParameterizedTest
    @MethodSource("obrigatorios")
    void campoObrigatorioAusenteDa400ComOCampo(String campo) throws Exception {
        esperar400NoCampo(apoio.cadastrar(sem(apoio.corpoValido(), campo)), campo);
    }

    // GLOC-13
    @ParameterizedTest
    @ValueSource(strings = {"nome", "descricao", "endereco.logradouro", "endereco.bairro", "endereco.cidade",
            "endereco.uf", "endereco.cep"})
    void campoObrigatorioEmBrancoDa400ComOCampo(String campo) throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), campo, "  ")), campo);
    }

    static Stream<Arguments> foraDaRegra() {
        return Stream.of(
                Arguments.of("nome", "A"),
                // Verificador: o mínimo vale depois de aparar as pontas
                Arguments.of("nome", " A"),
                Arguments.of("nome", "  A  "),
                Arguments.of("nome", "x".repeat(201)),
                Arguments.of("descricao", "x".repeat(2001)),
                Arguments.of("endereco.logradouro", "x".repeat(201)),
                Arguments.of("endereco.numero", "x".repeat(21)),
                Arguments.of("endereco.complemento", "x".repeat(101)),
                Arguments.of("endereco.bairro", "x".repeat(101)),
                Arguments.of("endereco.cidade", "x".repeat(101)),
                Arguments.of("endereco.uf", "S"),
                Arguments.of("endereco.uf", "SER"),
                Arguments.of("endereco.uf", "S1"),
                Arguments.of("endereco.cep", "4901000"),
                Arguments.of("endereco.cep", "49010-0000"),
                Arguments.of("endereco.cep", "4901a-000"),
                Arguments.of("latitude", 90.0001),
                Arguments.of("latitude", -90.5),
                Arguments.of("longitude", 180.5),
                Arguments.of("longitude", -181),
                Arguments.of("latitude", "texto"),
                Arguments.of("faixaPreco", "CARO"),
                Arguments.of("faixaPreco", "medio"),
                Arguments.of("inicio", "2026-11-30T16:00:00"));
    }

    // GLOC-13 e GLOC-14
    @ParameterizedTest
    @MethodSource("foraDaRegra")
    void campoForaDaRegraDa400ComOCampo(String campo, Object valor) throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), campo, valor)), campo);
    }

    // GLOC-13 e GLOC-14: os limites são aceitos
    @Test
    void campoForaDaRegraNaoIncluiOsLimites() throws Exception {
        Map<String, Object> corpo = apoio.corpoValido();
        com(corpo, "descricao", "x".repeat(2000));
        com(corpo, "endereco.logradouro", "x".repeat(200));
        com(corpo, "endereco.numero", "x".repeat(20));
        com(corpo, "endereco.complemento", "x".repeat(100));
        com(corpo, "endereco.bairro", "x".repeat(100));
        com(corpo, "endereco.cidade", "x".repeat(100));
        com(corpo, "endereco.uf", "se");
        com(corpo, "endereco.cep", "49010000");
        com(corpo, "latitude", 90);
        com(corpo, "longitude", -180);
        apoio.cadastrar(com(corpo, "nome", "AB")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.endereco.uf").value("SE"));
        apoio.cadastrar(com(com(com(apoio.corpoValido(), "nome", "x".repeat(200)), "latitude", -90),
                        "longitude", 180))
                .andExpect(status().isCreated());
        for (String faixa : List.of("BAIXO", "ALTO", "MUITO_ALTO")) {
            apoio.cadastrar(com(apoio.corpoValido(), "faixaPreco", faixa)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.faixaPreco").value(faixa));
        }
    }

    // GLOC-14
    @Test
    void soComObrigatoriosDa201() throws Exception {
        Map<String, Object> corpo = apoio.corpoValido();
        for (String opcional : List.of("endereco.numero", "endereco.complemento", "horarios", "faixaPreco", "fotos")) {
            sem(corpo, opcional);
        }
        apoio.cadastrar(corpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endereco.numero").doesNotExist())
                .andExpect(jsonPath("$.endereco.complemento").doesNotExist())
                .andExpect(jsonPath("$.horarios.length()").value(0))
                .andExpect(jsonPath("$.faixaPreco").doesNotExist())
                .andExpect(jsonPath("$.fotos.length()").value(0));
    }

    // GLOC-15
    @Test
    void categoriaInexistenteDa400EmCategoriaId() throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), "categoriaId", 999999)), "categoriaId");
    }

    static Stream<Arguments> horariosInvalidos() {
        List<Object> nulo = new ArrayList<>();
        nulo.add(null);
        return Stream.of(
                Arguments.of("dia que não existe", List.of(horario("FERIADO", "08:00", "12:00"))),
                Arguments.of("dia em minúsculas", List.of(horario("segunda", "08:00", "12:00"))),
                Arguments.of("dia ausente", List.of(horario(null, "08:00", "12:00"))),
                Arguments.of("abre sem o zero", List.of(horario("SEGUNDA", "8:00", "12:00"))),
                Arguments.of("abre 24:00", List.of(horario("SEGUNDA", "24:00", "12:00"))),
                Arguments.of("fecha com 60 minutos", List.of(horario("SEGUNDA", "08:00", "12:60"))),
                Arguments.of("abre ausente", List.of(horario("SEGUNDA", null, "12:00"))),
                Arguments.of("abre igual a fecha", List.of(horario("SEGUNDA", "08:00", "08:00"))),
                Arguments.of("faixa nula", nulo),
                Arguments.of("sobreposição no mesmo dia",
                        List.of(horario("SEXTA", "10:00", "14:00"), horario("SEXTA", "13:00", "15:00"))),
                Arguments.of("faixa repetida",
                        List.of(horario("SEXTA", "10:00", "12:00"), horario("SEXTA", "10:00", "12:00"))),
                Arguments.of("uma faixa dentro da outra",
                        List.of(horario("SEXTA", "08:00", "20:00"), horario("SEXTA", "10:00", "12:00"))),
                Arguments.of("passa da meia-noite e pega o dia seguinte",
                        List.of(horario("SEXTA", "22:00", "02:00"), horario("SABADO", "01:00", "03:00"))),
                Arguments.of("domingo passa da meia-noite e pega a segunda",
                        List.of(horario("DOMINGO", "23:00", "02:00"), horario("SEGUNDA", "01:00", "03:00"))));
    }

    // GLOC-16
    @ParameterizedTest(name = "{0}")
    @MethodSource("horariosInvalidos")
    void horarioInvalidoOuSobrepostoDa400EmHorarios(String caso, List<Object> horarios) throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), "horarios", horarios)), "horarios");
    }

    // GLOC-16: faixas que só se encostam, inclusive na virada do dia e da semana, são aceitas
    @Test
    void horarioQueSoEncostaNoOutroEhAceito() throws Exception {
        List<Object> horarios = List.of(horario("SEXTA", "10:00", "12:00"), horario("SEXTA", "12:00", "14:00"),
                horario("SEXTA", "22:00", "02:00"), horario("SABADO", "02:00", "04:00"),
                horario("DOMINGO", "23:00", "01:00"), horario("SEGUNDA", "01:00", "03:00"));
        apoio.cadastrar(com(apoio.corpoValido(), "horarios", horarios))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.horarios.length()").value(6));
    }

    // GLOC-17
    @Test
    void fotoAcimaDeDezDa400EmFotos() throws Exception {
        List<String> onze = IntStream.rangeClosed(1, 11).mapToObj(i -> "locais/x/" + i + ".jpg").toList();
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), "fotos", onze)), "fotos");
    }

    // GLOC-17
    @ParameterizedTest
    @ValueSource(strings = {"repetida", "repetida com espaços", "vazia", "longa demais"})
    void fotoInvalidaDa400EmFotos(String caso) throws Exception {
        List<String> fotos = switch (caso) {
            case "repetida" -> List.of("locais/x/a.jpg", "locais/x/a.jpg");
            case "repetida com espaços" -> List.of("locais/x/a.jpg", " locais/x/a.jpg ");
            case "vazia" -> List.of("locais/x/a.jpg", " ");
            default -> List.of("x".repeat(501));
        };
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), "fotos", fotos)), "fotos");
    }

    // GLOC-17: dez fotos, na ordem enviada, e a primeira é a capa
    @Test
    void fotoAteDezEhAceitaNaOrdemEnviada() throws Exception {
        List<String> dez = IntStream.rangeClosed(1, 10).mapToObj(i -> "locais/x/" + (11 - i) + ".jpg").toList();
        apoio.cadastrar(com(apoio.corpoValido(), "fotos", dez))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fotos.length()").value(10))
                .andExpect(jsonPath("$.fotos[0].chave").value("locais/x/10.jpg"))
                .andExpect(jsonPath("$.fotos[0].ordem").value(0))
                .andExpect(jsonPath("$.fotos[9].chave").value("locais/x/1.jpg"))
                .andExpect(jsonPath("$.fotos[9].ordem").value(9));
    }

    // GLOC-18
    @ParameterizedTest
    @ValueSource(strings = {"inicio", "fim"})
    void eventoSemPeriodoDa400NoCampo(String campo) throws Exception {
        esperar400NoCampo(apoio.cadastrar(sem(apoio.corpoDeEvento(), campo)), campo);
    }

    // GLOC-18
    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30T16:00:00-03:00", "2026-11-30T15:59:59-03:00", "2026-11-30T19:00:00Z"})
    void eventoComFimQueNaoVemDepoisDoInicioDa400EmFim(String fim) throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoDeEvento(), "fim", fim)), "fim");
    }

    // GLOC-18
    @Test
    void eventoComHorariosDa400EmHorarios() throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoDeEvento(), "horarios",
                List.of(horario("DOMINGO", "16:00", "22:00")))), "horarios");
    }

    // GLOC-18
    @ParameterizedTest
    @ValueSource(strings = {"inicio", "fim"})
    void periodoForaDeEventoDa400NoCampo(String campo) throws Exception {
        esperar400NoCampo(apoio.cadastrar(com(apoio.corpoValido(), campo, "2026-11-30T16:00:00-03:00")), campo);
    }

    // GLOC-19
    @Test
    void nomeRepetidoEhAceito() throws Exception {
        long primeiro = apoio.idCadastrado(apoio.corpoValido());
        long segundo = apoio.idCadastrado(apoio.corpoValido());
        assertThat(segundo).isNotEqualTo(primeiro);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM local WHERE nome = 'Bar do Zé'", Integer.class))
                .isEqualTo(2);
    }

    // GLOC-20
    @Test
    void camposDoServidorNoCorpoSaoIgnorados() throws Exception {
        Map<String, Object> corpo = apoio.corpoValido();
        corpo.put("id", 999999);
        corpo.put("situacao", "DESATIVADO");
        corpo.put("loja", true);
        corpo.put("criadoPor", 7);
        corpo.put("criadoEm", "2000-01-01T00:00:00Z");
        corpo.put("atualizadoPor", 7);
        corpo.put("atualizadoEm", "2000-01-01T00:00:00Z");
        corpo.put("desativadoPor", 7);
        corpo.put("desativadoEm", "2000-01-01T00:00:00Z");
        String resposta = apoio.cadastrar(corpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(999999)))
                .andExpect(jsonPath("$.situacao").value("ATIVO"))
                .andExpect(jsonPath("$.loja").value(false))
                .andExpect(jsonPath("$.criadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.atualizadoPor").value(ADMIN_ID))
                .andExpect(jsonPath("$.desativadoPor").doesNotExist())
                .andExpect(jsonPath("$.desativadoEm").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(Instant.parse(JsonPath.read(resposta, "$.criadoEm"))).isAfter(Instant.now().minusSeconds(60));
    }

    // Permissões (BACK-012): só o admin cadastra, e nada é gravado
    @ParameterizedTest
    @EnumSource(value = TipoPerfil.class, names = {"USUARIO", "LOJA"})
    void tokenSemPerfilAdminNaoCadastra(TipoPerfil perfil) throws Exception {
        apoio.cadastrar(apoio.corpoValido(), apoio.token(perfil)).andExpect(status().isForbidden());
        apoio.cadastrar(apoio.corpoValido(), null).andExpect(status().isUnauthorized());
        em.flush();
        assertThat(apoio.totalDeLocais()).isZero();
    }
}
