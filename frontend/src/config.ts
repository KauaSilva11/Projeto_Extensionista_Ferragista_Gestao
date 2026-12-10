/** Base das chamadas de API: vazia (mesma origem, com proxy para o API Gateway) ou a URL do Gateway. */
export const API_BASE_URL: string = (import.meta.env.VITE_API_BASE_URL ?? '').trim().replace(/\/+$/, '')
