package br.com.mapae.compartilhado;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mapae.BancoDeTesteConfig;
import br.com.mapae.compartilhado.openapi.OpenApiConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTesteConfig.class)
class DocumentacaoApiTests {

    @Autowired
    MockMvc mvc;

    @Test
    void contratoOpenApiListaAsRotasVersionadas() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Mapaê API"))
                .andExpect(jsonPath("$.paths['/api/v1/locais/area']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/locais/proximos']").exists());
    }

    // Gestão de locais (BACK-012): as rotas de /admin/** pedem o esquema Bearer; as públicas não
    @Test
    void contratoMostraAsRotasDaGestaoDeLocaisComCadeadoNasDeAdmin() throws Exception {
        String bearer = OpenApiConfig.BEARER;
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais'].post.security[0]." + bearer).exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais'].get.security[0]." + bearer).exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais/{id}'].get.security[0]." + bearer).exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais/{id}'].put.security[0]." + bearer).exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais/{id}/desativacao'].post.security[0]." + bearer)
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/locais/{id}/desativacao'].delete.security[0]." + bearer)
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/categorias'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/categorias'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/admins/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/admins/login'].post.security").doesNotExist());
    }

    @Test
    void rotaSemVersaoNaoExiste() throws Exception {
        mvc.perform(get("/api/locais/proximos")).andExpect(status().isNotFound());
    }
}
