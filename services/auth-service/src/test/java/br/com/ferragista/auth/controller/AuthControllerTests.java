package br.com.ferragista.auth.controller;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.auth.exception.GlobalExceptionHandler;
import br.com.ferragista.auth.service.AuthService;

class AuthControllerTests {

	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new AuthController(mock(AuthService.class)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

	@Test
	void invalidRegistrationReturnsDocumentedErrorFormat() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Ana\",\"email\":\"nao-e-email\",\"password\":\"curta\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.path").value("/api/v1/auth/register"))
				.andExpect(jsonPath("$.timestamp").exists())
				.andExpect(jsonPath("$.message").exists());
	}

	@Test
	void loginWithoutBodyReturnsBadRequest() throws Exception {
		mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}
}
