package br.com.ferragista.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;

import br.com.ferragista.auth.dto.LoginRequest;
import br.com.ferragista.auth.dto.RegisterRequest;
import br.com.ferragista.auth.dto.TokenResponse;
import br.com.ferragista.auth.dto.UpdateUserRequest;
import br.com.ferragista.auth.dto.UserResponse;
import br.com.ferragista.auth.service.AuthService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request,
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
		return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request, authorization));
	}

	@PostMapping("/login")
	public TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@GetMapping("/users")
	public List<UserResponse> listEmployees(
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
		return authService.listEmployees(authorization);
	}

	@PutMapping("/users/{id}")
	public UserResponse updateEmployee(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request,
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
		return authService.updateEmployee(id, request, authorization);
	}

	@DeleteMapping("/users/{id}")
	public ResponseEntity<Void> deactivateEmployee(@PathVariable UUID id,
			@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
		authService.deactivateEmployee(id, authorization);
		return ResponseEntity.noContent().build();
	}
}
