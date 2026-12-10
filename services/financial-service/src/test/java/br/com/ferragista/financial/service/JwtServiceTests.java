package br.com.ferragista.financial.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.nimbusds.jose.JWSAlgorithm;

import br.com.ferragista.financial.TestTokens;

class JwtServiceTests {

	private final JwtService jwtService = new JwtService(TestTokens.SECRET);

	@Test
	void acceptsValidTokenForBothRoles() {
		assertThat(jwtService.validate(TestTokens.valid("PROPRIETARIO"))).get()
				.extracting(AuthenticatedUser::role).isEqualTo(UserRole.PROPRIETARIO);
		assertThat(jwtService.validate(TestTokens.valid("FUNCIONARIO"))).get()
				.extracting(AuthenticatedUser::role).isEqualTo(UserRole.FUNCIONARIO);
	}

	@Test
	void rejectsExpiredToken() {
		assertThat(jwtService.validate(TestTokens.token(TestTokens.SECRET, "FUNCIONARIO",
				Instant.now().minusSeconds(5)))).isEmpty();
	}

	@Test
	void rejectsWrongSignature() {
		assertThat(jwtService.validate(TestTokens.token("ffffffffffffffffffffffffffffffff", "FUNCIONARIO",
				Instant.now().plusSeconds(600)))).isEmpty();
	}

	@Test
	void rejectsOtherAlgorithms() {
		String longSecret = TestTokens.SECRET + TestTokens.SECRET;
		String token = TestTokens.token(longSecret, JWSAlgorithm.HS512, "FUNCIONARIO",
				Instant.now().plusSeconds(600));
		assertThat(new JwtService(longSecret).validate(token)).isEmpty();
	}

	@Test
	void rejectsUnknownRoleAndGarbage() {
		assertThat(jwtService.validate(TestTokens.valid("ADMIN"))).isEmpty();
		assertThat(jwtService.validate("nao-e-um-jwt")).isEmpty();
	}

	@Test
	void refusesShortSecret() {
		assertThatThrownBy(() -> new JwtService("curta")).isInstanceOf(IllegalStateException.class);
	}
}
