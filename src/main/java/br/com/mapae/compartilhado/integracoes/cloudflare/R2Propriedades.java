package br.com.mapae.compartilhado.integracoes.cloudflare;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Credenciais do Cloudflare R2, do ambiente ou do .env (AD-010). Sem bucket, o R2 fica desligado
 * e as fotos saem só com a chave (AD-051).
 */
@ConfigurationProperties("mapae.r2")
public record R2Propriedades(String accountId, String accessKeyId, String secretAccessKey, String bucket,
                             String publicUrl) {

    public boolean configurado() {
        return StringUtils.hasText(bucket);
    }

    /** Endpoint S3 da conta, o mesmo para o cliente e para o presigner. */
    public URI endpoint() {
        return URI.create("https://%s.r2.cloudflarestorage.com".formatted(accountId));
    }
}
