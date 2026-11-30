package br.com.mapae.administracao.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Primeira conta de admin, lida de MAPAE_ADMIN_EMAIL e MAPAE_ADMIN_SENHA (AD-040, AD-010). */
@ConfigurationProperties("mapae.admin")
public record AdminPropriedades(String email, String senha) {

    boolean configurado() {
        return StringUtils.hasText(email) && StringUtils.hasText(senha);
    }

    boolean parcial() {
        return !configurado() && (StringUtils.hasText(email) || StringUtils.hasText(senha));
    }
}
