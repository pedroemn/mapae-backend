package br.com.mapae.locais;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.seguranca.EmissorDeToken;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** GET /api/v1/categorias (spec gestao-de-locais: GLOC-11). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
class CategoriasTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    EmissorDeToken emissor;

    @Autowired
    JdbcTemplate jdbc;

    void esperarAsOnzePorNome(ResultActions resposta) throws Exception {
        resposta.andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(11))
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Bar", "Café e lanchonete",
                        "Casa de show e balada", "Evento", "Museu e cultura", "Outro", "Parque e praça",
                        "Ponto turístico", "Praia", "Restaurante", "Shopping e compras")))
                .andExpect(jsonPath("$.itens[*].slug").value(contains("bar", "cafe", "casa-de-show", "evento",
                        "cultura", "outro", "parque", "ponto-turistico", "praia", "restaurante", "shopping")));
    }

    @Test
    void semTokenDevolveAsOnzeCategoriasPorNome() throws Exception {
        esperarAsOnzePorNome(mvc.perform(get("/api/v1/categorias")));
    }

    @ParameterizedTest
    @EnumSource(TipoPerfil.class)
    void comTokenDeQualquerPerfilDevolveAsMesmas(TipoPerfil perfil) throws Exception {
        esperarAsOnzePorNome(mvc.perform(get("/api/v1/categorias")
                .header("Authorization", "Bearer " + emissor.emitir(1L, perfil).token())));
    }

    @Test
    void cadaCategoriaTrazIdSlugNomeEIcone() throws Exception {
        Long idEvento = jdbc.queryForObject("SELECT id FROM categoria WHERE slug = 'evento'", Long.class);
        mvc.perform(get("/api/v1/categorias"))
                .andExpect(jsonPath("$.itens[3].id").value(idEvento))
                .andExpect(jsonPath("$.itens[3].slug").value("evento"))
                .andExpect(jsonPath("$.itens[3].nome").value("Evento"))
                .andExpect(jsonPath("$.itens[3].icone").value("evento"));
    }
}
