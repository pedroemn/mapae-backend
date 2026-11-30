package br.com.mapae.locais.aplicacao;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class LocalNaoEncontradoException extends ErrorResponseException {

    public LocalNaoEncontradoException(long id) {
        super(HttpStatus.NOT_FOUND, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "Local " + id + " não encontrado"), null);
    }
}
