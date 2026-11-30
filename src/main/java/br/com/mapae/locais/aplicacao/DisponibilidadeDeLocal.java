package br.com.mapae.locais.aplicacao;

import org.springframework.modulith.NamedInterface;

/**
 * Porta pública do módulo `locais` para quem registra interações com um local, como a confirmação
 * de ida e o feed (AD-048). Chame antes de gravar a interação.
 */
@NamedInterface("disponibilidade")
public interface DisponibilidadeDeLocal {

    /**
     * @return false para local inexistente, desativado ou evento encerrado; true nos outros casos,
     *         inclusive o evento futuro (GLOC-37)
     */
    boolean aceitaInteracao(long localId);
}
