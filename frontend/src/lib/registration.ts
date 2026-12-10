import type { RegisterRequest } from '../api/types.ts'

export interface RegistrationForm {
  name: string
  email: string
  password: string
  confirm?: string
}

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/** Regras do cadastro do Auth (seção 12.1): nome até 255, e-mail válido até 255, senha de 8 a 72 caracteres (e 72 bytes em UTF-8). */
export function validateRegistration(
  form: RegistrationForm,
): { request: RegisterRequest } | { errors: Record<string, string> } {
  const errors: Record<string, string> = {}
  const name = form.name.trim()
  const email = form.email.trim()
  if (!name) {
    errors.name = 'Informe o nome.'
  } else if (name.length > 255) {
    errors.name = 'O nome pode ter no máximo 255 caracteres.'
  }
  if (!email) {
    errors.email = 'Informe o e-mail.'
  } else if (email.length > 255 || !EMAIL.test(email)) {
    errors.email = 'Informe um e-mail válido.'
  }
  if (form.password.length < 8 || form.password.length > 72) {
    errors.password = 'A senha deve ter de 8 a 72 caracteres.'
  } else if (new TextEncoder().encode(form.password).length > 72) {
    errors.password = 'A senha deve ter no máximo 72 bytes (evite muitos caracteres acentuados).'
  }
  if (form.confirm !== undefined && form.confirm !== form.password) {
    errors.confirm = 'A confirmação não é igual à senha.'
  }
  if (Object.keys(errors).length > 0) {
    return { errors }
  }
  return { request: { name, email, password: form.password } }
}
