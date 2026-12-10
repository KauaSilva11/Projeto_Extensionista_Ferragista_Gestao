import { ApiError } from '../api/http.ts'
import { newIdempotencyKey } from './numbers.ts'

/**
 * Chave de idempotência de um formulário de criação (receita manual ou despesa). A mesma chave é reutilizada
 * enquanto o resultado da criação for desconhecido (falha de rede ou erro 5xx), para que repetir o envio não crie
 * um segundo lançamento. Muda depois de sucesso e depois de uma resposta 4xx, que mostra que nada foi criado com
 * aquela chave (ou que ela já pertence a outros dados).
 */
export class IdempotencyKeyHolder {
  private current: string

  constructor(generate: () => string = newIdempotencyKey) {
    this.generate = generate
    this.current = generate()
  }

  private generate: () => string

  get key(): string {
    return this.current
  }

  onSuccess(): void {
    this.current = this.generate()
  }

  onFailure(error: unknown): void {
    if (error instanceof ApiError && error.status >= 400 && error.status < 500) {
      this.current = this.generate()
    }
  }
}
