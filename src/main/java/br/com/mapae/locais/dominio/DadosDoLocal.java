package br.com.mapae.locais.dominio;

import java.time.Instant;
import java.util.List;

/** Dados editáveis do local, já validados pelo serviço (AD-045 a AD-047). */
public record DadosDoLocal(String nome, String descricao, Categoria categoria, Endereco endereco, String cep,
                           double latitude, double longitude, List<HorarioFuncionamento> horarios,
                           FaixaPreco faixaPreco, List<String> fotos, Instant inicio, Instant fim) {
}
