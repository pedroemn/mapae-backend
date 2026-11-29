package br.com.mapae.compartilhado.integracoes.cloudflare;

import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Liga o R2 só quando o bucket está configurado; sem ele, a aplicação sobe sem R2 (AD-051). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(R2Propriedades.class)
public class R2Config {

    @Bean
    ArmazenamentoService armazenamentoService(R2Propriedades r2) {
        if (!r2.configurado()) {
            return new ArmazenamentoSemR2();
        }
        if (!StringUtils.hasText(r2.accountId()) || !StringUtils.hasText(r2.accessKeyId())
                || !StringUtils.hasText(r2.secretAccessKey())) {
            throw new IllegalStateException("Com CLOUDFLARE_R2_BUCKET definido, defina também "
                    + "CLOUDFLARE_ACCOUNT_ID, CLOUDFLARE_ACCESS_KEY_ID e CLOUDFLARE_SECRET_ACCESS_KEY");
        }
        URI endpoint = r2.endpoint();
        StaticCredentialsProvider credenciais = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(r2.accessKeyId(), r2.secretAccessKey()));
        S3Configuration caminhoNoPath = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        S3Client cliente = S3Client.builder()
                .endpointOverride(endpoint)
                .credentialsProvider(credenciais)
                .region(Region.of("auto"))
                .serviceConfiguration(caminhoNoPath)
                .build();
        S3Presigner presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .credentialsProvider(credenciais)
                .region(Region.of("auto"))
                .serviceConfiguration(caminhoNoPath)
                .build();
        return new R2Service(cliente, presigner, r2.bucket(), r2.publicUrl());
    }
}
