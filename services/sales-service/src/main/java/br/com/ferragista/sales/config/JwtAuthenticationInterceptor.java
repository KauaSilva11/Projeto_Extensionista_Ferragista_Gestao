package br.com.ferragista.sales.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.service.AuthenticatedUser;
import br.com.ferragista.sales.service.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Exige um JWT válido nas rotas protegidas. Vendas podem ser operadas pelos dois perfis (proprietário e
 * funcionário), então basta o token ser válido.
 */
public class JwtAuthenticationInterceptor implements HandlerInterceptor {

	public static final String USER_ATTRIBUTE = "br.com.ferragista.sales.config.JwtAuthenticationInterceptor.user";

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtService jwtService;

	public JwtAuthenticationInterceptor(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
			throw unauthorized();
		}
		AuthenticatedUser user = jwtService.validate(header.substring(BEARER_PREFIX.length()).trim())
				.orElseThrow(JwtAuthenticationInterceptor::unauthorized);
		request.setAttribute(USER_ATTRIBUTE, user);
		return true;
	}

	private static ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Autenticação necessária.");
	}
}
