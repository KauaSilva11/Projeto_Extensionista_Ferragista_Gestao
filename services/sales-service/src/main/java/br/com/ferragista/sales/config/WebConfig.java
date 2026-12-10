package br.com.ferragista.sales.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import br.com.ferragista.sales.service.JwtService;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final JwtService jwtService;

	public WebConfig(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new JwtAuthenticationInterceptor(jwtService)).addPathPatterns("/api/**");
	}
}
