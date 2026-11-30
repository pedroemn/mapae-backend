package br.com.mapae.locais;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Corpo válido de local e chamadas das rotas do admin, para os testes da gestão de locais. */
final class ApoioAdminLocais {

    static final String ROTA = "/api/v1/admin/locais";
    static final long ADMIN_ID = 42L;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final MockMvc mvc;
    private final EmissorDeToken emissor;
    private final JdbcTemplate jdbc;

    ApoioAdminLocais(MockMvc mvc, EmissorDeToken emissor, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.emissor = emissor;
        this.jdbc = jdbc;
    }

    String token(TipoPerfil perfil) {
        return "Bearer " + emissor.emitir(ADMIN_ID, perfil).token();
    }

    String admin() {
        return token(TipoPerfil.ADMIN);
    }

    long categoria(String slug) {
        return jdbc.queryForObject("SELECT id FROM categoria WHERE slug = ?", Long.class, slug);
    }

    int totalDeLocais() {
        return jdbc.queryForObject("SELECT count(*) FROM local", Integer.class);
    }

    /** Bar completo, com todos os campos opcionais preenchidos. Mutável, para cada teste mexer no que precisa. */
    Map<String, Object> corpoValido() {
        Map<String, Object> endereco = new LinkedHashMap<>();
        endereco.put("logradouro", "Rua João Pessoa");
        endereco.put("numero", "10");
        endereco.put("complemento", "Loja 2");
        endereco.put("bairro", "Centro");
        endereco.put("cidade", "Aracaju");
        endereco.put("uf", "SE");
        endereco.put("cep", "49010-000");
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("nome", "Bar do Zé");
        corpo.put("descricao", "Bar com música ao vivo.");
        corpo.put("categoriaId", categoria("bar"));
        corpo.put("endereco", endereco);
        corpo.put("latitude", -10.91);
        corpo.put("longitude", -37.05);
        corpo.put("horarios", new ArrayList<>(List.of(
                horario("SEXTA", "18:00", "02:00"),
                horario("SABADO", "18:00", "23:00"))));
        corpo.put("faixaPreco", "MEDIO");
        corpo.put("fotos", new ArrayList<>(List.of("locais/bar-do-ze/capa.jpg", "locais/bar-do-ze/salao.jpg")));
        return corpo;
    }

    /** Evento com período e sem horários. */
    Map<String, Object> corpoDeEvento() {
        Map<String, Object> corpo = corpoValido();
        corpo.put("nome", "Encontro de Carros da Orla");
        corpo.put("categoriaId", categoria("evento"));
        corpo.put("horarios", new ArrayList<>());
        corpo.put("inicio", "2026-11-30T16:00:00-03:00");
        corpo.put("fim", "2026-11-30T22:00:00-03:00");
        return corpo;
    }

    static Map<String, Object> horario(String dia, String abre, String fecha) {
        Map<String, Object> horario = new LinkedHashMap<>();
        horario.put("diaSemana", dia);
        horario.put("abre", abre);
        horario.put("fecha", fecha);
        return horario;
    }

    /** Troca o valor de um campo; `endereco.cep` entra no objeto aninhado. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> com(Map<String, Object> corpo, String caminho, Object valor) {
        String[] partes = caminho.split("\\.");
        Map<String, Object> alvo = partes.length == 2 ? (Map<String, Object>) corpo.get(partes[0]) : corpo;
        alvo.put(partes[partes.length - 1], valor);
        return corpo;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> sem(Map<String, Object> corpo, String caminho) {
        String[] partes = caminho.split("\\.");
        Map<String, Object> alvo = partes.length == 2 ? (Map<String, Object>) corpo.get(partes[0]) : corpo;
        alvo.remove(partes[partes.length - 1]);
        return corpo;
    }

    static String json(Object corpo) {
        return JSON.writeValueAsString(corpo);
    }

    ResultActions cadastrar(Object corpo) throws Exception {
        return cadastrar(corpo, admin());
    }

    ResultActions cadastrar(Object corpo, String token) throws Exception {
        var requisicao = post(ROTA).contentType(MediaType.APPLICATION_JSON).content(json(corpo));
        return mvc.perform(token == null ? requisicao : requisicao.header("Authorization", token));
    }

    long idCadastrado(Object corpo) throws Exception {
        String resposta = cadastrar(corpo).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }
}
