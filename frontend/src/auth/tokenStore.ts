/** Token de acesso lido pelo cliente HTTP a cada chamada. Fica fora do React para não depender do ciclo de render. */
let current: string | null = null

export const tokenStore = {
  get: (): string | null => current,
  set: (token: string | null): void => {
    current = token
  },
}
