package br.com.mapae.locais.web;

import br.com.mapae.compartilhado.openapi.OpenApiConfig;
import br.com.mapae.compartilhado.seguranca.Cadastro;
import br.com.mapae.compartilhado.seguranca.ContaAutenticada;
import br.com.mapae.locais.aplicacao.GestaoDeLocais;
import br.com.mapae.locais.aplicacao.GestaoDeLocais.HorarioInformado;
import br.com.mapae.locais.aplicacao.GestaoDeLocais.LocalInformado;
import br.com.mapae.locais.aplicacao.GestaoDeLocais.PaginaDeLocais;
import br.com.mapae.locais.aplicacao.LocalAdmin;
import br.com.mapae.locais.dominio.Endereco;
import br.com.mapae.locais.dominio.FaixaPreco;
import br.com.mapae.locais.dominio.SituacaoLocal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Gestão de locais pela equipe administrativa; só o perfil ADMIN chega aqui (AD-041, AD-042). */
@RestController
@Tag(name = "Admin: locais", description = "Cadastro, consulta e manutenção dos locais do mapa")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@RequestMapping("/api/v1/admin/locais")
public class AdminLocaisController {

    private final GestaoDeLocais gestao;

    public AdminLocaisController(GestaoDeLocais gestao) {
        this.gestao = gestao;
    }

    @Operation(summary = "Cadastra um local",
            description = "O local nasce ATIVO, sem login de loja, com o admin do token em criadoPor. "
                    + "Na categoria evento, inicio e fim são obrigatórios e horarios não é aceito.")
    @PostMapping
    public ResponseEntity<LocalAdmin> cadastrar(@AuthenticationPrincipal Jwt token,
                                                @Valid @RequestBody LocalRequest corpo) {
        LocalAdmin local = gestao.cadastrar(ContaAutenticada.de(token).id(), corpo.informado());
        return ResponseEntity.created(URI.create("/api/v1/admin/locais/" + local.id())).body(local);
    }

    @Operation(summary = "Lista os locais",
            description = "Todos os locais, inclusive desativados, eventos encerrados e lojas, ordenados por nome. "
                    + "O filtro de nome procura o trecho sem diferenciar maiúsculas e acentos.")
    @GetMapping
    public PaginaDeLocais listar(@RequestParam(required = false) SituacaoLocal situacao,
                                 @RequestParam(required = false) Long categoriaId,
                                 @RequestParam(required = false) String nome,
                                 @RequestParam(defaultValue = "0") @Min(0) int pagina,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamanho) {
        return gestao.listar(situacao, categoriaId, nome, pagina, tamanho);
    }

    @Operation(summary = "Edita um local",
            description = "Substitui todos os dados editáveis, com as mesmas regras do cadastro. Não muda a situação "
                    + "(um local desativado continua desativado) nem o login de uma loja.")
    @PutMapping("/{id}")
    public LocalAdmin editar(@AuthenticationPrincipal Jwt token, @PathVariable long id,
                             @Valid @RequestBody LocalRequest corpo) {
        return gestao.editar(ContaAutenticada.de(token).id(), id, corpo.informado());
    }

    @Operation(summary = "Desativa um local",
            description = "Tira o local do mapa e das interações, sem apagar nada. Repetir não altera nada. "
                    + "O login de uma loja continua funcionando.")
    @PostMapping("/{id}/desativacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desativar(@AuthenticationPrincipal Jwt token, @PathVariable long id) {
        gestao.desativar(ContaAutenticada.de(token).id(), id);
    }

    @Operation(summary = "Reativa um local",
            description = "Volta o local para o mapa e limpa quem desativou e quando. Repetir não altera nada.")
    @DeleteMapping("/{id}/desativacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reativar(@PathVariable long id) {
        gestao.reativar(id);
    }

    @Operation(summary = "Detalhe de um local", description = "Inclui horários, fotos com URL e o histórico.")
    @GetMapping("/{id}")
    public LocalAdmin buscar(@PathVariable long id) {
        return gestao.buscar(id);
    }

    /** Corpo do cadastro e da edição. Os campos que o servidor define não existem aqui e são ignorados. */
    public record LocalRequest(
            @NotBlank @Size(min = 2, max = 200) String nome,
            @NotBlank @Size(max = 2000) String descricao,
            @NotNull Long categoriaId,
            @NotNull @Valid EnderecoRequest endereco,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
            List<HorarioRequest> horarios,
            @Pattern(regexp = "BAIXO|MEDIO|ALTO|MUITO_ALTO", message = "deve ser BAIXO, MEDIO, ALTO ou MUITO_ALTO")
            String faixaPreco,
            List<String> fotos,
            OffsetDateTime inicio,
            OffsetDateTime fim) {

        LocalInformado informado() {
            return new LocalInformado(nome, descricao, categoriaId, endereco.endereco(),
                    Cadastro.cepSoDigitos(endereco.cep()), latitude, longitude,
                    horarios == null ? null : horarios.stream()
                            .map(h -> h == null ? null : new HorarioInformado(h.diaSemana(), h.abre(), h.fecha()))
                            .toList(),
                    faixaPreco == null ? null : FaixaPreco.valueOf(faixaPreco), fotos,
                    inicio == null ? null : inicio.toInstant(), fim == null ? null : fim.toInstant());
        }
    }

    public record EnderecoRequest(
            @NotBlank @Size(max = 200) String logradouro,
            @Size(max = 20) String numero,
            @Size(max = 100) String complemento,
            @NotBlank @Size(max = 100) String bairro,
            @NotBlank @Size(max = 100) String cidade,
            @NotBlank @Pattern(regexp = "[A-Za-z]{2}", message = "deve ter 2 letras") String uf,
            @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "deve ter 8 dígitos, com ou sem hífen")
            String cep) {

        Endereco endereco() {
            return new Endereco(logradouro.trim(), vazioComoNulo(numero), vazioComoNulo(complemento), bairro.trim(),
                    cidade.trim(), uf.toUpperCase(Locale.ROOT));
        }

        private static String vazioComoNulo(String valor) {
            return valor == null || valor.isBlank() ? null : valor.trim();
        }
    }

    /** diaSemana de SEGUNDA a DOMINGO; abre e fecha em HH:mm. Conferido no serviço, em `campos.horarios`. */
    public record HorarioRequest(String diaSemana, String abre, String fecha) {
    }
}
