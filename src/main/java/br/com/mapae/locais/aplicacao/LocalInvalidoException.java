package br.com.mapae.locais.aplicacao;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Regra entre campos do local: 400 com cada campo em `campos`, como o erro de anotação. */
public class LocalInvalidoException extends ErrorResponseException {

    public LocalInvalidoException(Map<String, String> campos) {
        super(HttpStatus.BAD_REQUEST, problema(campos), null);
    }

    private static ProblemDetail problema(Map<String, String> campos) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Campos inválidos: " + String.join(", ", campos.keySet()));
        problema.setProperty("campos", campos);
        return problema;
    }
}
