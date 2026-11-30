package br.com.mapae.administracao.web;

import br.com.mapae.administracao.aplicacao.ContasDeAdministrador;
import br.com.mapae.compartilhado.seguranca.Autenticador.LoginRequest;
import br.com.mapae.compartilhado.seguranca.Autenticador.RespostaLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Administradores", description = "Login da equipe administrativa")
@RequestMapping("/api/v1")
public class AdminsController {

    private final ContasDeAdministrador contas;

    public AdminsController(ContasDeAdministrador contas) {
        this.contas = contas;
    }

    @Operation(summary = "Login do administrador",
            description = "O campo login aceita email ou username, sem diferenciar maiúsculas. "
                    + "Devolve o JWT com perfil ADMIN para o cabeçalho Authorization: Bearer.")
    @PostMapping("/auth/admins/login")
    public RespostaLogin entrar(@Valid @RequestBody LoginRequest corpo) {
        return contas.entrar(corpo.login(), corpo.senha());
    }
}
