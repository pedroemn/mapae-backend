package br.com.mapae.locais.dominio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LocalRepository extends JpaRepository<Local, Long> {

    /** Username e email da loja são gravados em minúsculas; o parâmetro já chega em minúsculas. */
    @Query("SELECT l FROM Local l WHERE l.acesso.username = :login OR l.acesso.email = :login")
    Optional<Local> buscarLojaPorLogin(@Param("login") String login);

    boolean existsByAcessoUsername(String username);

    boolean existsByAcessoEmail(String email);

    /**
     * Lista do admin: todos os locais, inclusive desativados, eventos encerrados e lojas (GLOC-21).
     * Cada filtro nulo é ignorado. `nome` chega em minúsculas, sem acentos, com os curingas
     * escapados por barra invertida e entre `%`.
     */
    @Query("""
            SELECT l FROM Local l
            WHERE (:situacao IS NULL OR l.situacao = :situacao)
              AND (:categoriaId IS NULL OR l.categoria.id = :categoriaId)
              AND (:nome IS NULL OR lower(function('unaccent', l.nome)) LIKE :nome ESCAPE '\\')
            """)
    Page<Local> listarParaAdmin(@Param("situacao") SituacaoLocal situacao,
                                @Param("categoriaId") Long categoriaId,
                                @Param("nome") String nome,
                                Pageable pagina);

    @Query(value = """
            SELECT l.id AS "id",
                   l.nome AS "nome",
                   ST_Y(CAST(l.posicao AS geometry)) AS "latitude",
                   ST_X(CAST(l.posicao AS geometry)) AS "longitude"
            FROM local l
            WHERE CAST(l.posicao AS geometry) && ST_MakeEnvelope(:oeste, :sul, :leste, :norte, 4326)
              AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now())
            ORDER BY l.id
            LIMIT :limite
            """, nativeQuery = true)
    List<LocalNaArea> buscarNaArea(@Param("oeste") double oeste,
                                   @Param("sul") double sul,
                                   @Param("leste") double leste,
                                   @Param("norte") double norte,
                                   @Param("limite") int limite);

    @Query(value = """
            SELECT l.id AS "id",
                   l.nome AS "nome",
                   ST_Y(CAST(l.posicao AS geometry)) AS "latitude",
                   ST_X(CAST(l.posicao AS geometry)) AS "longitude",
                   CAST(NULL AS double precision) AS "distanciaMetros"
            FROM local l
            WHERE l.posicao IS NOT NULL
              AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now())
            ORDER BY l.id
            LIMIT :limite
            """, nativeQuery = true)
    List<LocalProximo> listar(@Param("limite") int limite);

    @Query(value = """
            SELECT l.id AS "id",
                   l.nome AS "nome",
                   ST_Y(CAST(l.posicao AS geometry)) AS "latitude",
                   ST_X(CAST(l.posicao AS geometry)) AS "longitude",
                   ST_Distance(l.posicao, CAST(ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) AS geography)) AS "distanciaMetros"
            FROM local l
            WHERE l.posicao IS NOT NULL
              AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now())
            ORDER BY "distanciaMetros", l.id
            LIMIT :limite
            """, nativeQuery = true)
    List<LocalProximo> buscarPorDistancia(@Param("latitude") double latitude,
                                          @Param("longitude") double longitude,
                                          @Param("limite") int limite);

    @Query(value = """
            SELECT l.id AS "id",
                   l.nome AS "nome",
                   ST_Y(CAST(l.posicao AS geometry)) AS "latitude",
                   ST_X(CAST(l.posicao AS geometry)) AS "longitude",
                   ST_Distance(l.posicao, CAST(ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) AS geography)) AS "distanciaMetros"
            FROM local l
            WHERE ST_DWithin(l.posicao, CAST(ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) AS geography), :raioMetros)
              AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now())
            ORDER BY "distanciaMetros", l.id
            LIMIT :limite
            """, nativeQuery = true)
    List<LocalProximo> buscarProximos(@Param("latitude") double latitude,
                                      @Param("longitude") double longitude,
                                      @Param("raioMetros") double raioMetros,
                                      @Param("limite") int limite);

    /** Mesmo critério das consultas do mapa, sem exigir posição (AD-048, GLOC-37). */
    @Query(value = """
            SELECT EXISTS (
                SELECT 1 FROM local l
                WHERE l.id = :id AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now()))
            """, nativeQuery = true)
    boolean disponivel(@Param("id") long id);

    interface LocalNaArea {
        Long getId();

        String getNome();

        double getLatitude();

        double getLongitude();
    }

    interface LocalProximo extends LocalNaArea {
        /** Nulo quando a consulta não informou coordenadas. */
        Double getDistanciaMetros();
    }
}
