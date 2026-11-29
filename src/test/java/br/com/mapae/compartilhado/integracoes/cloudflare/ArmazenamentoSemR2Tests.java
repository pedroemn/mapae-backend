package br.com.mapae.compartilhado.integracoes.cloudflare;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mapae.BancoDeTesteConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** GLOC-40: sem as variáveis do R2, a aplicação sobe e a foto sai só com a chave. */
@SpringBootTest
@Import(BancoDeTesteConfig.class)
class ArmazenamentoSemR2Tests {

    @Autowired
    ArmazenamentoService armazenamento;

    @Test
    void aplicacaoSobeSemR2EAFotoSaiSoComAChave() {
        assertThat(armazenamento).isNotInstanceOf(R2Service.class);
        assertThat(armazenamento.obterUrlPublica("locais/1/capa.jpg")).isEqualTo("locais/1/capa.jpg");
    }
}
