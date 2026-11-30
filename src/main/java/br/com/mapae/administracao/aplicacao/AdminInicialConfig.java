package br.com.mapae.administracao.aplicacao;

import br.com.mapae.compartilhado.seguranca.SenhaValida;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cria o admin `admin` na subida quando as duas variáveis existem e ainda não há nenhum admin.
 * Sem as variáveis, a aplicação sobe sem admin; com admin existente, nada é alterado (AD-040).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AdminPropriedades.class)
public class AdminInicialConfig {

    private static final Logger log = LoggerFactory.getLogger(AdminInicialConfig.class);

    @Bean
    public ApplicationRunner adminInicial(AdminPropriedades admin, ContasDeAdministrador contas) {
        return argumentos -> {
            if (admin.parcial()) {
                log.warn("Admin inicial não criado: defina MAPAE_ADMIN_EMAIL e MAPAE_ADMIN_SENHA juntas");
                return;
            }
            if (!admin.configurado()) {
                return;
            }
            if (!new SenhaValida.Validador().isValid(admin.senha(), null)) {
                throw new IllegalStateException("MAPAE_ADMIN_SENHA deve ter de " + SenhaValida.MINIMO_CARACTERES
                        + " caracteres a " + SenhaValida.MAXIMO_BYTES + " bytes");
            }
            if (contas.criarInicialSeNaoHouver(admin.email(), admin.senha())) {
                log.info("Admin inicial criado com o username {}", ContasDeAdministrador.USERNAME_INICIAL);
            }
        };
    }
}
