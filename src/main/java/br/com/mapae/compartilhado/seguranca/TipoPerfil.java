package br.com.mapae.compartilhado.seguranca;

/**
 * Definido pelo servidor: o cadastro de usuário gera USUARIO e o de loja gera LOJA.
 * ADMIN não tem cadastro público; a primeira conta nasce na subida (AD-040).
 */
public enum TipoPerfil {
    USUARIO,
    LOJA,
    ADMIN
}
