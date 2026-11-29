package br.com.mapae.compartilhado.integracoes.cloudflare;

import java.time.Duration;

/** Usado quando o R2 não está configurado: a foto sai só com a chave, e o resto não está disponível. */
class ArmazenamentoSemR2 implements ArmazenamentoService {

    @Override
    public String obterUrlPublica(String chaveObjeto) {
        return chaveObjeto;
    }

    @Override
    public String gerarUrlPreAssinadaParaVisualizacao(String chaveObjeto, Duration duracao) {
        throw semR2();
    }

    @Override
    public String gerarUrlPreAssinadaParaUpload(String chaveObjeto, String contentType, Duration duracao) {
        throw semR2();
    }

    @Override
    public void excluirArquivo(String chaveObjeto) {
        throw semR2();
    }

    private static IllegalStateException semR2() {
        return new IllegalStateException("O R2 não está configurado (CLOUDFLARE_R2_BUCKET)");
    }
}
