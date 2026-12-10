package br.com.ferragista.financial.service;

/**
 * Resultado de uma criação idempotente: {@code created} é verdadeiro na primeira criação ({@code 201}) e falso
 * quando a mesma chave com os mesmos dados originais foi reenviada ({@code 200}).
 */
public record CreationResult<T>(T body, boolean created) {
}
