package br.com.mapae.compartilhado.integracoes.cloudflare;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** GLOC-41: com o R2 configurado, cliente e presigner usam o mesmo endpoint, e a URL pública usa a CDN. */
class ArmazenamentoComR2Tests {

    private static final URI ENDPOINT = URI.create("https://conta123.r2.cloudflarestorage.com");

    private R2Service r2;

    @BeforeEach
    void configurar() {
        R2Propriedades propriedades = new R2Propriedades("conta123", "chave-de-acesso", "segredo-de-acesso",
                "midias", "https://midias.exemplo.com.br");
        r2 = (R2Service) new R2Config().armazenamentoService(propriedades);
    }

    @AfterEach
    void fechar() {
        r2.close();
    }

    @Test
    void clienteEPresignerUsamOEndpointDaConta() {
        assertThat(r2.cliente().serviceClientConfiguration().endpointOverride()).contains(ENDPOINT);

        URI visualizacao = URI.create(r2.gerarUrlPreAssinadaParaVisualizacao("locais/1/capa.jpg", Duration.ofMinutes(5)));
        URI upload = URI.create(r2.gerarUrlPreAssinadaParaUpload("locais/1/capa.jpg", "image/jpeg", Duration.ofMinutes(5)));
        assertThat(visualizacao.getHost()).isEqualTo(ENDPOINT.getHost());
        assertThat(visualizacao.getPath()).isEqualTo("/midias/locais/1/capa.jpg");
        assertThat(upload.getHost()).isEqualTo(ENDPOINT.getHost());
        assertThat(upload.getPath()).isEqualTo("/midias/locais/1/capa.jpg");
    }

    @Test
    void urlPublicaUsaOEnderecoDaCdn() {
        assertThat(r2.obterUrlPublica("locais/1/capa.jpg")).isEqualTo("https://midias.exemplo.com.br/locais/1/capa.jpg");
    }
}
