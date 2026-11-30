package br.com.mapae.locais.web;

import br.com.mapae.locais.dominio.Categoria;
import br.com.mapae.locais.dominio.CategoriaRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lista pública das categorias fixas (AD-044). */
@RestController
@Tag(name = "Categorias", description = "Categorias de local, para filtros e para o cadastro")
@RequestMapping("/api/v1/categorias")
public class CategoriasController {

    private final CategoriaRepository categorias;

    public CategoriasController(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    @Operation(summary = "Lista as categorias",
            description = "Pública, ordenada por nome. O `icone` é só um nome; o app escolhe o desenho.")
    @GetMapping
    public CategoriasResponse listar() {
        return new CategoriasResponse(categorias.findAllByOrderByNomeAsc().stream().map(CategoriaResponse::de).toList());
    }

    public record CategoriasResponse(List<CategoriaResponse> itens) {
    }

    public record CategoriaResponse(Long id, String slug, String nome, String icone) {
        public static CategoriaResponse de(Categoria categoria) {
            return new CategoriaResponse(categoria.getId(), categoria.getSlug(), categoria.getNome(),
                    categoria.getIcone());
        }
    }
}
