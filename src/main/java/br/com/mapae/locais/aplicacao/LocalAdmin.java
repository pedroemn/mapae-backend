package br.com.mapae.locais.aplicacao;

import br.com.mapae.compartilhado.integracoes.cloudflare.ArmazenamentoService;
import br.com.mapae.locais.dominio.Categoria;
import br.com.mapae.locais.dominio.Endereco;
import br.com.mapae.locais.dominio.FaixaPreco;
import br.com.mapae.locais.dominio.Local;
import br.com.mapae.locais.dominio.SituacaoLocal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.IntStream;

/** O local completo como o admin o vê (GLOC-24). Montado dentro da transação, porque as listas são lazy. */
public record LocalAdmin(Long id, String nome, String descricao, CategoriaDoLocal categoria,
                         EnderecoDoLocal endereco, Double latitude, Double longitude, List<HorarioDoLocal> horarios,
                         FaixaPreco faixaPreco, List<FotoDoLocal> fotos, Instant inicio, Instant fim,
                         SituacaoLocal situacao, boolean loja, Long criadoPor, Instant criadoEm, Long atualizadoPor,
                         Instant atualizadoEm, Long desativadoPor, Instant desativadoEm) {

    static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    static LocalAdmin de(Local local, ArmazenamentoService armazenamento) {
        Endereco endereco = local.getEndereco();
        List<String> chaves = local.getFotos();
        return new LocalAdmin(local.getId(), local.getNome(), local.getDescricao(),
                local.getCategoria() == null ? null : CategoriaDoLocal.de(local.getCategoria()),
                endereco == null && local.getCep() == null ? null : EnderecoDoLocal.de(endereco, local.getCep()),
                local.temPosicao() ? local.getLatitude() : null, local.temPosicao() ? local.getLongitude() : null,
                local.getHorarios().stream().map(h -> new HorarioDoLocal(h.diaSemana().name(),
                        h.abre().format(HORA), h.fecha().format(HORA))).toList(),
                local.getFaixaPreco(),
                IntStream.range(0, chaves.size()).mapToObj(i -> new FotoDoLocal(chaves.get(i),
                        armazenamento.obterUrlPublica(chaves.get(i)), i)).toList(),
                local.getInicio(), local.getFim(), local.getSituacao(), local.isLoja(), local.getCriadoPor(),
                local.getCriadoEm(), local.getAtualizadoPor(), local.getAtualizadoEm(), local.getDesativadoPor(),
                local.getDesativadoEm());
    }

    public record CategoriaDoLocal(Long id, String slug, String nome, String icone) {
        static CategoriaDoLocal de(Categoria categoria) {
            return new CategoriaDoLocal(categoria.getId(), categoria.getSlug(), categoria.getNome(),
                    categoria.getIcone());
        }
    }

    public record EnderecoDoLocal(String logradouro, String numero, String complemento, String bairro, String cidade,
                                  String uf, String cep) {
        static EnderecoDoLocal de(Endereco endereco, String cep) {
            return endereco == null ? new EnderecoDoLocal(null, null, null, null, null, null, cep)
                    : new EnderecoDoLocal(endereco.logradouro(), endereco.numero(), endereco.complemento(),
                    endereco.bairro(), endereco.cidade(), endereco.uf(), cep);
        }
    }

    public record HorarioDoLocal(String diaSemana, String abre, String fecha) {
    }

    /** A primeira (ordem 0) é a capa. Sem R2 configurado, a `url` é a própria chave (AD-051). */
    public record FotoDoLocal(String chave, String url, int ordem) {
    }
}
