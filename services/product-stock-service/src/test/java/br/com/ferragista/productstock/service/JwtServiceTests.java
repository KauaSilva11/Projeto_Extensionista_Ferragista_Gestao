package br.com.ferragista.productstock.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.ferragista.productstock.TestTokens;

class JwtServiceTests {

	private final JwtService jwtService = new JwtService(TestTokens.SECRET);

	@Test
	void acceptsValidTokenAndReadsRole() {
		Optional<AuthenticatedUser> user = jwtService.validate(TestTokens.valid("FUNCIONARIO"));

		assertTrue(user.isPresent());
		assertEquals(UserRole.FUNCIONARIO, user.get().role());
	}

	@Test
	void rejectsTokenSignedWithAnotherSecret() {
		String token = TestTokens.token("fedcba9876543210fedcba9876543210", "PROPRIETARIO",
				Instant.now().plusSeconds(600));

		assertTrue(jwtService.validate(token).isEmpty());
	}

	@Test
	void rejectsExpiredToken() {
		String token = TestTokens.token(TestTokens.SECRET, "PROPRIETARIO", Instant.now().minusSeconds(5));

		assertTrue(jwtService.validate(token).isEmpty());
	}

	@Test
	void rejectsUnknownRoleAndMalformedToken() {
		assertTrue(jwtService.validate(TestTokens.valid("ADMIN")).isEmpty());
		assertTrue(jwtService.validate("nao-e-um-jwt").isEmpty());
	}

	@Test
	void rejectsShortSecret() {
		assertThrows(IllegalStateException.class, () -> new JwtService("curta"));
	}
}
