package br.com.mapae.locais.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Categoria fixa, criada pela migração; não há cadastro pela API (AD-044). */
@Entity
@Table(name = "categoria")
public class Categoria {

    /** Slug da categoria que exige início e fim (AD-047). */
    public static final String EVENTO = "evento";

    @Id
    private Long id;

    @Column(nullable = false, length = 40)
    private String slug;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(nullable = false, length = 40)
    private String icone;

    protected Categoria() {
    }

    public boolean isEvento() {
        return EVENTO.equals(slug);
    }

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getNome() {
        return nome;
    }

    public String getIcone() {
        return icone;
    }
}
