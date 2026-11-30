package br.com.mapae.compartilhado.seguranca;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * API stateless com JWT HS256 (AD-004). As rotas da conta autenticada exigem token e as de
 * /api/v1/admin/** exigem o perfil ADMIN (AD-041); as demais continuam públicas, e cada task
 * futura protege as suas.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({JwtPropriedades.class, CorsPropriedades.class})
public class SegurancaConfig {

    /** Autoridade que a claim "perfil" gera: PERFIL_USUARIO, PERFIL_LOJA ou PERFIL_ADMIN. */
    public static final String PREFIXO_PERFIL = "PERFIL_";

    @Bean
    SecurityFilterChain filtroDeSeguranca(HttpSecurity http, AuthenticationEntryPoint semToken,
                                          AccessDeniedHandler semPermissao) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers("/api/v1/contas/**").authenticated()
                        .requestMatchers("/api/v1/admin/**").hasAuthority(PREFIXO_PERFIL + TipoPerfil.ADMIN.name())
                        .anyRequest().permitAll())
                .oauth2ResourceServer(jwt -> jwt
                        .jwt(token -> token.jwtAuthenticationConverter(perfilComoAutoridade()))
                        .authenticationEntryPoint(semToken)
                        .accessDeniedHandler(semPermissao))
                .exceptionHandling(erros -> erros.authenticationEntryPoint(semToken).accessDeniedHandler(semPermissao))
                .build();
    }

    /** A claim "perfil" do token vira a autoridade PERFIL_<perfil>; o principal continua sendo o Jwt. */
    private static JwtAuthenticationConverter perfilComoAutoridade() {
        JwtGrantedAuthoritiesConverter perfis = new JwtGrantedAuthoritiesConverter();
        perfis.setAuthoritiesClaimName(EmissorDeToken.CLAIM_PERFIL);
        perfis.setAuthorityPrefix(PREFIXO_PERFIL);
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(perfis);
        return conversor;
    }

    /** 403 em Problem Details quando o token é válido, mas o perfil não pode usar a rota. */
    @Bean
    AccessDeniedHandler semPermissao(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver tratador) {
        return (requisicao, resposta, erro) -> tratador.resolveException(requisicao, resposta, null,
                new ErrorResponseException(HttpStatus.FORBIDDEN, ProblemDetail.forStatusAndDetail(
                        HttpStatus.FORBIDDEN, "O perfil do token não tem acesso a esta rota"), erro));
    }

    /**
     * CORS para o front web (AD-039). O token vai no cabeçalho Authorization, sem cookies,
     * então não há credenciais de navegador. O pré-voo (OPTIONS) passa antes da autenticação.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsPropriedades propriedades) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(propriedades.origens());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", cors);
        return fonte;
    }

    /** 401 em Problem Details, pelo mesmo tratador de erros do resto da API. */
    @Bean
    AuthenticationEntryPoint semToken(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver tratador) {
        return (requisicao, resposta, erro) -> tratador.resolveException(requisicao, resposta, null,
                new ErrorResponseException(HttpStatus.UNAUTHORIZED, ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNAUTHORIZED, "Token ausente, inválido ou expirado"), erro));
    }

    @Bean
    SecretKey chaveJwt(JwtPropriedades propriedades) {
        return new SecretKeySpec(propriedades.segredo().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey chaveJwt) {
        return NimbusJwtDecoder.withSecretKey(chaveJwt).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey chaveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chaveJwt));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
