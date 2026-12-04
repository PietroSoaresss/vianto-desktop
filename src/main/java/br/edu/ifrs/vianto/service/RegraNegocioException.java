package br.edu.ifrs.vianto.service;

/** Falha de validação ou de regra de negócio, com mensagem pronta para o usuário. */
public class RegraNegocioException extends RuntimeException {
    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
