package br.com.mapae.locais.aplicacao;

import br.com.mapae.compartilhado.integracoes.cloudflare.ArmazenamentoService;
import br.com.mapae.locais.dominio.Categoria;
import br.com.mapae.locais.dominio.CategoriaRepository;
import br.com.mapae.locais.dominio.DadosDoLocal;
import br.com.mapae.locais.dominio.DiaSemana;
import br.com.mapae.locais.dominio.Endereco;
import br.com.mapae.locais.dominio.FaixaPreco;
import br.com.mapae.locais.dominio.HorarioFuncionamento;
import br.com.mapae.locais.dominio.Local;
import br.com.mapae.locais.dominio.LocalRepository;
import br.com.mapae.locais.dominio.SituacaoLocal;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro, consulta e manutenção dos locais pelo admin (BACK-012). As regras de cada campo ficam nas
 * anotações da requisição; aqui ficam as que dependem de outro campo ou do banco (AD-045 a AD-047).
 */
@Service
public class GestaoDeLocais {

    public static final int MAXIMO_FOTOS = 10;
    public static final int MAXIMO_CHAVE_FOTO = 500;
    public static final int MINIMO_NOME = 2;

    private static final Pattern HORA = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");
    private static final int MINUTOS_DIA = 24 * 60;
    private static final int MINUTOS_SEMANA = 7 * MINUTOS_DIA;

    private final LocalRepository locais;
    private final CategoriaRepository categorias;
    private final ArmazenamentoService armazenamento;

    public GestaoDeLocais(LocalRepository locais, CategoriaRepository categorias, ArmazenamentoService armazenamento) {
        this.locais = locais;
        this.categorias = categorias;
        this.armazenamento = armazenamento;
    }

    @Transactional
    public LocalAdmin cadastrar(long adminId, LocalInformado informado) {
        Local local = locais.saveAndFlush(Local.cadastrado(validar(informado), adminId, agora()));
        return LocalAdmin.de(local, armazenamento);
    }

    /** PUT completo, com as mesmas validações do cadastro; um corpo inválido não altera nada (GLOC-25, GLOC-26). */
    @Transactional
    public LocalAdmin editar(long adminId, long id, LocalInformado informado) {
        Local local = existente(id);
        local.editar(validar(informado), adminId, agora());
        return LocalAdmin.de(locais.saveAndFlush(local), armazenamento);
    }

    /** GLOC-30: repetir não altera nada. */
    @Transactional
    public void desativar(long adminId, long id) {
        existente(id).desativar(adminId, agora());
    }

    /** GLOC-31: repetir não altera nada. */
    @Transactional
    public void reativar(long id) {
        existente(id).reativar();
    }

    @Transactional(readOnly = true)
    public LocalAdmin buscar(long id) {
        return LocalAdmin.de(existente(id), armazenamento);
    }

    /** Página ordenada por nome (e id, para desempatar), com os filtros que vierem (GLOC-21 e GLOC-22). */
    @Transactional(readOnly = true)
    public PaginaDeLocais listar(SituacaoLocal situacao, Long categoriaId, String nome, int pagina, int tamanho) {
        Sort ordem = Sort.by("nome", "id");
        String padrao = padraoDeNome(nome);
        if ((long) pagina * tamanho > Integer.MAX_VALUE) {
            // Página além do que um deslocamento int alcança: está depois do fim, então vem vazia, com os totais
            long total = locais.listarParaAdmin(situacao, categoriaId, padrao, PageRequest.of(0, 1, ordem))
                    .getTotalElements();
            return new PaginaDeLocais(List.of(), pagina, tamanho, total, (int) ((total + tamanho - 1) / tamanho));
        }
        Page<Local> encontrados = locais.listarParaAdmin(situacao, categoriaId, padrao,
                PageRequest.of(pagina, tamanho, ordem));
        return new PaginaDeLocais(encontrados.stream().map(l -> LocalAdmin.de(l, armazenamento)).toList(),
                pagina, tamanho, encontrados.getTotalElements(), encontrados.getTotalPages());
    }

    private Local existente(long id) {
        return locais.findById(id).orElseThrow(() -> new LocalNaoEncontradoException(id));
    }

    private DadosDoLocal validar(LocalInformado informado) {
        Map<String, String> campos = new LinkedHashMap<>();
        // O @Size da requisição mede o texto cru; o nome gravado é aparado, então o mínimo vale depois do trim
        if (informado.nome().trim().length() < MINIMO_NOME) {
            campos.put("nome", "deve ter de " + MINIMO_NOME + " a 200 caracteres, sem contar os espaços das pontas");
        }
        Categoria categoria = categorias.findById(informado.categoriaId()).orElse(null);
        if (categoria == null) {
            campos.put("categoriaId", "categoria não existe");
        }
        List<HorarioInformado> horariosInformados = informado.horarios() == null ? List.of() : informado.horarios();
        List<HorarioFuncionamento> horarios = horarios(horariosInformados, campos);
        List<String> fotos = fotos(informado.fotos() == null ? List.of() : informado.fotos(), campos);
        if (categoria != null && categoria.isEvento()) {
            if (informado.inicio() == null) {
                campos.put("inicio", "obrigatório para a categoria evento");
            }
            if (informado.fim() == null) {
                campos.put("fim", "obrigatório para a categoria evento");
            }
            if (informado.inicio() != null && informado.fim() != null && !informado.fim().isAfter(informado.inicio())) {
                campos.put("fim", "deve ser depois de inicio");
            }
            if (!horariosInformados.isEmpty()) {
                campos.putIfAbsent("horarios", "evento não tem horário de funcionamento; use inicio e fim");
            }
        } else if (categoria != null) {
            if (informado.inicio() != null) {
                campos.put("inicio", "só vale para a categoria evento");
            }
            if (informado.fim() != null) {
                campos.put("fim", "só vale para a categoria evento");
            }
        }
        if (!campos.isEmpty()) {
            throw new LocalInvalidoException(campos);
        }
        return new DadosDoLocal(informado.nome().trim(), informado.descricao().trim(), categoria,
                informado.endereco(), informado.cep(), informado.latitude(), informado.longitude(), horarios,
                informado.faixaPreco(), fotos, informado.inicio(), informado.fim());
    }

    /** Cada faixa é conferida sozinha e depois contra as outras, na semana inteira (GLOC-16). */
    private static List<HorarioFuncionamento> horarios(List<HorarioInformado> informados, Map<String, String> campos) {
        List<HorarioFuncionamento> horarios = new ArrayList<>();
        for (int i = 0; i < informados.size(); i++) {
            String erro = erroDaFaixa(informados.get(i));
            if (erro != null) {
                campos.put("horarios", "faixa " + (i + 1) + ": " + erro);
                return List.of();
            }
            HorarioInformado h = informados.get(i);
            horarios.add(new HorarioFuncionamento(DiaSemana.valueOf(h.diaSemana()), LocalTime.parse(h.abre()),
                    LocalTime.parse(h.fecha())));
        }
        for (int i = 0; i < horarios.size(); i++) {
            for (int j = i + 1; j < horarios.size(); j++) {
                if (sobrepoem(horarios.get(i), horarios.get(j))) {
                    campos.put("horarios", "as faixas " + (i + 1) + " e " + (j + 1) + " se sobrepõem");
                    return List.of();
                }
            }
        }
        return horarios;
    }

    private static String erroDaFaixa(HorarioInformado faixa) {
        if (faixa == null) {
            return "vazia";
        }
        if (faixa.diaSemana() == null || Arrays.stream(DiaSemana.values()).noneMatch(d -> d.name().equals(faixa.diaSemana()))) {
            return "diaSemana deve ser SEGUNDA, TERCA, QUARTA, QUINTA, SEXTA, SABADO ou DOMINGO";
        }
        if (faixa.abre() == null || !HORA.matcher(faixa.abre()).matches()) {
            return "abre deve estar em HH:mm";
        }
        if (faixa.fecha() == null || !HORA.matcher(faixa.fecha()).matches()) {
            return "fecha deve estar em HH:mm";
        }
        if (faixa.abre().equals(faixa.fecha())) {
            return "abre e fecha não podem ser iguais";
        }
        return null;
    }

    /**
     * Cada faixa vira um intervalo [início, fim) em minutos da semana; a que passa da meia-noite termina
     * no dia seguinte, e a de domingo que passa da meia-noite encosta na segunda (por isso o deslocamento
     * de uma semana). Faixas que só se encostam, como 10:00-12:00 e 12:00-14:00, não se sobrepõem.
     */
    private static boolean sobrepoem(HorarioFuncionamento a, HorarioFuncionamento b) {
        int[] x = intervalo(a);
        int[] y = intervalo(b);
        for (int deslocamento : new int[] {-MINUTOS_SEMANA, 0, MINUTOS_SEMANA}) {
            if (x[0] < y[1] + deslocamento && y[0] + deslocamento < x[1]) {
                return true;
            }
        }
        return false;
    }

    private static int[] intervalo(HorarioFuncionamento faixa) {
        int abre = faixa.abre().getHour() * 60 + faixa.abre().getMinute();
        int fecha = faixa.fecha().getHour() * 60 + faixa.fecha().getMinute();
        int inicio = faixa.diaSemana().ordinal() * MINUTOS_DIA + abre;
        int duracao = fecha > abre ? fecha - abre : MINUTOS_DIA - abre + fecha;
        return new int[] {inicio, inicio + duracao};
    }

    /** De 0 a 10 chaves não vazias e sem repetir; a ordem da lista é a ordem das fotos (GLOC-17). */
    private static List<String> fotos(List<String> informadas, Map<String, String> campos) {
        if (informadas.size() > MAXIMO_FOTOS) {
            campos.put("fotos", "no máximo " + MAXIMO_FOTOS + " fotos");
            return List.of();
        }
        List<String> fotos = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        for (int i = 0; i < informadas.size(); i++) {
            String chave = informadas.get(i) == null ? "" : informadas.get(i).trim();
            if (chave.isEmpty()) {
                campos.put("fotos", "a foto " + (i + 1) + " está vazia");
                return List.of();
            }
            if (chave.length() > MAXIMO_CHAVE_FOTO) {
                campos.put("fotos", "a foto " + (i + 1) + " passa de " + MAXIMO_CHAVE_FOTO + " caracteres");
                return List.of();
            }
            if (!vistas.add(chave)) {
                campos.put("fotos", "a foto " + chave + " está repetida");
                return List.of();
            }
            fotos.add(chave);
        }
        return fotos;
    }

    /** Minúsculas, sem acentos e com %, _ e \ escapados, para o LIKE com unaccent do repositório. */
    static String padraoDeNome(String nome) {
        if (nome == null || nome.isBlank()) {
            return null;
        }
        String semAcento = Normalizer.normalize(nome.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String escapado = semAcento.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escapado + "%";
    }

    private static Instant agora() {
        // O PostgreSQL guarda microssegundos
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** O que o admin informou; os campos de um só valor já passaram pelas anotações da requisição. */
    public record LocalInformado(String nome, String descricao, Long categoriaId, Endereco endereco, String cep,
                                 double latitude, double longitude, List<HorarioInformado> horarios,
                                 FaixaPreco faixaPreco, List<String> fotos, Instant inicio, Instant fim) {
    }

    /** Faixa como veio no corpo, em texto, para o erro sair em `campos.horarios`. */
    public record HorarioInformado(String diaSemana, String abre, String fecha) {
    }

    public record PaginaDeLocais(List<LocalAdmin> itens, int pagina, int tamanho, long totalItens,
                                 int totalPaginas) {
    }
}
