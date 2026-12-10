import { ApiError, NetworkError } from '../api/http.ts'
import type { StockShortage } from '../api/types.ts'

/** Mensagem exibida ao usuário para qualquer erro de chamada à API. Não mostra detalhes internos. */
export function errorMessage(error: unknown): string {
  if (error instanceof NetworkError) {
    return 'Não foi possível conectar ao servidor. Verifique a conexão e se o API Gateway está disponível.'
  }
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return error.code === 'INVALID_CREDENTIALS' ? error.message : 'Sua sessão expirou ou é inválida. Entre novamente.'
    }
    if (error.status === 403) {
      return 'Você não tem permissão para esta operação.'
    }
    if (error.status === 502 || error.status === 503 || error.status === 504) {
      return error.message || 'Serviço temporariamente indisponível.'
    }
    return error.message
  }
  return 'Ocorreu um erro inesperado.'
}

/** Itens sem estoque suficiente em um `409 INSUFFICIENT_STOCK`, ou lista vazia se `detalhes` não tiver esse formato. */
export function shortagesOf(error: unknown): StockShortage[] {
  if (!(error instanceof ApiError) || !Array.isArray(error.detalhes)) {
    return []
  }
  return error.detalhes.filter(
    (item): item is StockShortage =>
      typeof item === 'object' &&
      item !== null &&
      typeof (item as StockShortage).produtoId === 'string' &&
      typeof (item as StockShortage).quantidadeSolicitada === 'number' &&
      typeof (item as StockShortage).quantidadeDisponivel === 'number',
  )
}

/**
 * Venda que ficou sem resultado confirmado (`PENDENTE_RECONCILIACAO`) ou cancelada: a API devolve `saleId` e
 * `estado` no erro. Nesses casos o usuário não deve repetir a venda sem antes conferir a lista de vendas.
 */
export function saleOutcomeOf(error: unknown): { saleId: string; estado: string } | null {
  if (error instanceof ApiError && error.saleId && error.estado) {
    return { saleId: error.saleId, estado: error.estado }
  }
  return null
}
