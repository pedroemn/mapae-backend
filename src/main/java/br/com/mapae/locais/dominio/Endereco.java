package br.com.mapae.locais.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Endereço do local (AD-046). O CEP fica fora: a coluna já existe em `local` e também serve
 * à conta da loja, então continua no próprio {@link Local}.
 */
@Embeddable
public record Endereco(
        @Column(name = "logradouro", length = 200) String logradouro,
        @Column(name = "numero", length = 20) String numero,
        @Column(name = "complemento", length = 100) String complemento,
        @Column(name = "bairro", length = 100) String bairro,
        @Column(name = "cidade", length = 100) String cidade,
        @Column(name = "uf", length = 2) String uf) {
}
