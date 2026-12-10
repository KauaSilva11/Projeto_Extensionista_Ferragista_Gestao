package br.com.ferragista.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;

class JwtServiceTests {

	private static final String SECRET = "0123456789abcdef0123456789abcdef";

	private final JwtService jwtService = new JwtService(SECRET, 60);

	@Test
	void generatedTokenIsValidAndCarriesIdAndRole() {
		User user = new User("Ana", "ana@ferragista.com", "hash", UserRole.PROPRIETARIO);

		Optional<AuthenticatedUser> result = jwtService.validate(jwtService.generateToken(user));

		assertTrue(result.isPresent());
		assertEquals(user.getId(), result.get().id());
		assertEquals(UserRole.PROPRIETARIO, result.get().role());
	}

	@Test
	void rejectsTokenSignedWithAnotherSecret() {
		User user = new User("Ana", "ana@ferragista.com", "hash", UserRole.PROPRIETARIO);
		String token = new JwtService("fedcba9876543210fedcba9876543210", 60).generateToken(user);

		assertTrue(jwtService.validate(token).isEmpty());
	}

	@Test
	void rejectsMalformedToken() {
		assertTrue(jwtService.validate("nao-e-um-jwt").isEmpty());
	}

	@Test
	void rejectsShortSecretAndInvalidExpiration() {
		assertThrows(IllegalStateException.class, () -> new JwtService("curta", 60));
		assertThrows(IllegalStateException.class, () -> new JwtService(SECRET, 0));
	}
}
