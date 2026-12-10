package br.com.ferragista.financial.config;

import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.service.AuthenticatedUser;
import br.com.ferragista.financial.service.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Restringe a rota ao proprietário (fluxo de caixa e relatórios, RN07). Deve rodar depois do
 * {@link JwtAuthenticationInterceptor}, que identifica o usuário: sem token a resposta é 401; com perfil de
 * funcionário, 403.
 */
public class OwnerOnlyInterceptor implements HandlerInterceptor {

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		Object user = request.getAttribute(JwtAuthenticationInterceptor.USER_ATTRIBUTE);
		if (!(user instanceof AuthenticatedUser authenticated)) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Autenticação necessária.");
		}
		if (authenticated.role() != UserRole.PROPRIETARIO) {
			throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Acesso restrito ao proprietário.");
		}
		return true;
	}
}
