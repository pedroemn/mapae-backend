package br.com.mapae.locais.dominio;

import br.com.mapae.compartilhado.seguranca.DadosDeAcesso;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

@Entity
@Table(name = "local")
public class Local {

    private static final GeometryFactory WGS84 = new GeometryFactory(new PrecisionModel(), 4326);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String nome;

    /** Nula na loja recém-cadastrada: ela só aparece no mapa depois de ter posição. */
    @JdbcTypeCode(SqlTypes.GEOGRAPHY)
    private Point posicao;

    @Column(length = 8)
    private String cep;

    /** Tipo do estabelecimento em texto livre, como "bar". */
    @Column(length = 50)
    private String tipo;

    /** Nulo nos locais criados antes das contas de loja. */
    @Embedded
    private DadosDeAcesso acesso;

    // Dados mantidos pelo admin (AD-045 a AD-047). Anuláveis no banco: os locais antigos não os têm.

    @Column(length = 2000)
    private String descricao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Embedded
    private Endereco endereco;

    @Enumerated(EnumType.STRING)
    @Column(name = "faixa_preco", length = 20)
    private FaixaPreco faixaPreco;

    /** Período do evento; nulo nas outras categorias. */
    private Instant inicio;

    private Instant fim;

    @ElementCollection
    @CollectionTable(name = "local_horario", joinColumns = @JoinColumn(name = "local_id"))
    @BatchSize(size = 100)
    private List<HorarioFuncionamento> horarios = new ArrayList<>();

    /** Chaves dos objetos no R2; a posição na lista é a coluna `ordem`, e a primeira é a capa. */
    @ElementCollection
    @BatchSize(size = 100)
    @CollectionTable(name = "local_foto", joinColumns = @JoinColumn(name = "local_id"))
    @OrderColumn(name = "ordem")
    @Column(name = "chave", nullable = false, length = 500)
    private List<String> fotos = new ArrayList<>();

    // Situação e histórico (AD-043, AD-049). Os ids são de admin, sem chave estrangeira (AD-005).

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoLocal situacao = SituacaoLocal.ATIVO;

    @Column(name = "criado_por")
    private Long criadoPor;

    @Column(name = "atualizado_por")
    private Long atualizadoPor;

    @Column(name = "desativado_por")
    private Long desativadoPor;

    @Column(name = "local_criado_em")
    private Instant criadoEm;

    @Column(name = "local_atualizado_em")
    private Instant atualizadoEm;

    @Column(name = "desativado_em")
    private Instant desativadoEm;

    protected Local() {
    }

    /** Loja criada pelo cadastro, ainda sem posição. */
    public static Local loja(String username, String nome, String email, String cep, String tipo, String senhaHash) {
        Local local = new Local();
        local.nome = nome;
        local.cep = cep;
        local.tipo = tipo;
        local.acesso = DadosDeAcesso.novos(username, email, senhaHash, TipoPerfil.LOJA);
        return local;
    }

    public Local(String nome, double latitude, double longitude) {
        this.nome = nome;
        this.posicao = WGS84.createPoint(new Coordinate(longitude, latitude));
    }

    /** Local cadastrado pelo admin: ATIVO e sem login de loja (AD-042). */
    public static Local cadastrado(DadosDoLocal dados, long adminId, Instant agora) {
        Local local = new Local();
        local.aplicar(dados);
        local.criadoPor = adminId;
        local.criadoEm = agora;
        local.atualizadoPor = adminId;
        local.atualizadoEm = agora;
        return local;
    }

    /**
     * Edição pelo admin (AD-050): substitui os dados editáveis e registra quem e quando. A situação
     * continua a mesma, e o login da loja (`acesso`) não é tocado (GLOC-28, GLOC-29).
     */
    public void editar(DadosDoLocal dados, long adminId, Instant agora) {
        aplicar(dados);
        atualizadoPor = adminId;
        atualizadoEm = agora;
    }

    /**
     * Tira o local do mapa e das interações, sem apagar nada (AD-043, AD-049). Idempotente: se já está
     * desativado, não altera quem desativou nem quando. O login da loja não muda.
     */
    public void desativar(long adminId, Instant agora) {
        if (situacao == SituacaoLocal.DESATIVADO) {
            return;
        }
        situacao = SituacaoLocal.DESATIVADO;
        desativadoPor = adminId;
        desativadoEm = agora;
    }

    /** Volta o local para o mapa e limpa o histórico de desativação. Idempotente. */
    public void reativar() {
        if (situacao == SituacaoLocal.ATIVO) {
            return;
        }
        situacao = SituacaoLocal.ATIVO;
        desativadoPor = null;
        desativadoEm = null;
    }

    /** Substitui todos os dados editáveis; a conta da loja e a situação não mudam. */
    private void aplicar(DadosDoLocal dados) {
        nome = dados.nome();
        descricao = dados.descricao();
        categoria = dados.categoria();
        endereco = dados.endereco();
        cep = dados.cep();
        posicao = WGS84.createPoint(new Coordinate(dados.longitude(), dados.latitude()));
        horarios.clear();
        horarios.addAll(dados.horarios());
        faixaPreco = dados.faixaPreco();
        fotos.clear();
        fotos.addAll(dados.fotos());
        inicio = dados.inicio();
        fim = dados.fim();
    }

    public boolean temPosicao() {
        return posicao != null;
    }

    public boolean isLoja() {
        return acesso != null;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public double getLatitude() {
        return posicao.getY();
    }

    public double getLongitude() {
        return posicao.getX();
    }

    public String getCep() {
        return cep;
    }

    public String getTipo() {
        return tipo;
    }

    public DadosDeAcesso getAcesso() {
        return acesso;
    }

    public String getDescricao() {
        return descricao;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public Endereco getEndereco() {
        return endereco;
    }

    public FaixaPreco getFaixaPreco() {
        return faixaPreco;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public List<HorarioFuncionamento> getHorarios() {
        return List.copyOf(horarios);
    }

    public List<String> getFotos() {
        return List.copyOf(fotos);
    }

    public SituacaoLocal getSituacao() {
        return situacao;
    }

    public Long getCriadoPor() {
        return criadoPor;
    }

    public Long getAtualizadoPor() {
        return atualizadoPor;
    }

    public Long getDesativadoPor() {
        return desativadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public Instant getDesativadoEm() {
        return desativadoEm;
    }
}
