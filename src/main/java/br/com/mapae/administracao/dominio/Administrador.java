package br.com.mapae.administracao.dominio;

import br.com.mapae.compartilhado.seguranca.DadosDeAcesso;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Conta da equipe administrativa (AD-040). */
@Entity
@Table(name = "administrador")
public class Administrador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String nome;

    @Embedded
    private DadosDeAcesso acesso;

    protected Administrador() {
    }

    public Administrador(String username, String nome, String email, String senhaHash) {
        this.nome = nome;
        this.acesso = DadosDeAcesso.novos(username, email, senhaHash, TipoPerfil.ADMIN);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public DadosDeAcesso getAcesso() {
        return acesso;
    }
}
