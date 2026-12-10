package br.com.ferragista.financial.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import br.com.ferragista.financial.service.JwtService;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final JwtService jwtService;

	public WebConfig(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		// A ordem de registro é a ordem de execução: primeiro o JWT (401), depois o perfil (403).
		registry.addInterceptor(new JwtAuthenticationInterceptor(jwtService))
				.addPathPatterns("/internal/**", "/api/**");
		registry.addInterceptor(new OwnerOnlyInterceptor())
				.addPathPatterns("/api/v1/financial/cash-flow", "/api/v1/financial/reports");
	}
}
