package com.jvond.simubank.shared.pagination;

import java.util.List;

/**
 * <p><strong>en-US:</strong> An immutable page of results, without a total-record count.</p>
 * <p><strong>pt-BR:</strong> Uma página imutável de resultados, sem contagem total de registros.</p>
 *
 * @param items en-US: items in this page; pt-BR: itens desta página
 * @param page en-US: zero-based page index; pt-BR: índice da página iniciado em zero
 * @param size en-US: requested page size; pt-BR: tamanho solicitado da página
 * @param <T> en-US: item type; pt-BR: tipo do item
 */
public record Pagination<T>(List<T> items, int page, int size) {
    public Pagination {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("Page must be nonnegative and size must be positive.");
        }
        items = List.copyOf(items);
        if (items.size() > size) {
            throw new IllegalArgumentException("The number of items cannot exceed the requested page size.");
        }
    }
}
