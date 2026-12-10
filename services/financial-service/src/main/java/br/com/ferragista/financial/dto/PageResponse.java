package br.com.ferragista.financial.dto;

import java.util.List;

/** Página de resultados, com paginação baseada em zero. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
