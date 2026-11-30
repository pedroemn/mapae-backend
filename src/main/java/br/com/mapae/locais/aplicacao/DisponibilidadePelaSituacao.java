package br.com.mapae.locais.aplicacao;

import br.com.mapae.locais.dominio.LocalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aceita interação quando o local existe, está ATIVO e não é um evento encerrado. */
@Service
class DisponibilidadePelaSituacao implements DisponibilidadeDeLocal {

    private final LocalRepository locais;

    DisponibilidadePelaSituacao(LocalRepository locais) {
        this.locais = locais;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean aceitaInteracao(long localId) {
        return locais.disponivel(localId);
    }
}
