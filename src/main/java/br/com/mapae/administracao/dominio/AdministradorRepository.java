package br.com.mapae.administracao.dominio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdministradorRepository extends JpaRepository<Administrador, Long> {

    /** Username e email são gravados em minúsculas; o parâmetro já chega em minúsculas. */
    @Query("SELECT a FROM Administrador a WHERE a.acesso.username = :login OR a.acesso.email = :login")
    Optional<Administrador> buscarPorLogin(@Param("login") String login);
}
