package br.com.mapae.administracao.aplicacao;

import br.com.mapae.administracao.dominio.Administrador;
import br.com.mapae.administracao.dominio.AdministradorRepository;
import br.com.mapae.compartilhado.seguranca.Autenticador;
import br.com.mapae.compartilhado.seguranca.Autenticador.RespostaLogin;
import br.com.mapae.compartilhado.seguranca.DadosDeAcesso;
import br.com.mapae.compartilhado.seguranca.ProvedorDeConta;
import br.com.mapae.compartilhado.seguranca.TipoPerfil;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Login e conta do admin. Não há cadastro público: a primeira conta nasce na subida (AD-040). */
@Service
public class ContasDeAdministrador implements ProvedorDeConta {

    static final String USERNAME_INICIAL = "admin";
    static final String NOME_INICIAL = "Administrador";

    private final AdministradorRepository administradores;
    private final PasswordEncoder senhas;
    private final Autenticador autenticador;

    public ContasDeAdministrador(AdministradorRepository administradores, PasswordEncoder senhas,
                                 Autenticador autenticador) {
        this.administradores = administradores;
        this.senhas = senhas;
        this.autenticador = autenticador;
    }

    /** Cria o admin `admin` só quando a tabela está vazia; devolve false quando já existe algum. */
    @Transactional
    public boolean criarInicialSeNaoHouver(String email, String senha) {
        if (administradores.count() > 0) {
            return false;
        }
        administradores.saveAndFlush(new Administrador(USERNAME_INICIAL, NOME_INICIAL, email, senhas.encode(senha)));
        return true;
    }

    @Transactional(readOnly = true)
    public RespostaLogin entrar(String login, String senha) {
        Optional<Administrador> admin = administradores.buscarPorLogin(DadosDeAcesso.minusculas(login));
        return autenticador.autenticar(admin.map(Administrador::getId).orElse(null),
                admin.map(Administrador::getAcesso).orElse(null), senha);
    }

    @Override
    public TipoPerfil perfil() {
        return TipoPerfil.ADMIN;
    }

    @Override
    @Transactional(readOnly = true)
    public DadosDaConta buscar(long id) {
        Administrador admin = existente(id);
        DadosDeAcesso acesso = admin.getAcesso();
        return new DadosDaConta(admin.getId(), acesso.getUsername(), admin.getNome(), acesso.getEmail(), null,
                acesso.getTipoPerfil(), acesso.getStatus(), acesso.isPrimeiroAcesso(), acesso.getCriadoEm(),
                acesso.getAtualizadoEm(), null, null, null, null);
    }

    @Override
    @Transactional
    public void concluirPrimeiroAcesso(long id) {
        existente(id).getAcesso().concluirPrimeiroAcesso();
    }

    @Override
    @Transactional
    public void trocarSenha(long id, String senhaAtual, String novaSenha) {
        autenticador.trocarSenha(existente(id).getAcesso(), senhaAtual, novaSenha);
    }

    private Administrador existente(long id) {
        return administradores.findById(id).orElseThrow(ContaNaoEncontradaException::new);
    }
}
