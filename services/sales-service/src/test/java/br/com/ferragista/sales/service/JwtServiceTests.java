package br.com.ferragista.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.nimbusds.jose.JWSAlgorithm;

import br.com.ferragista.sales.TestTokens;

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
		String token = TestTokens.token(TestTokens.SECRET, "FUNCIONARIO", Instant.now().minusSeconds(5));
		assertThat(jwtService.validate(token)).isEmpty();
	}

	@Test
	void rejectsWrongSignature() {
		String token = TestTokens.token("ffffffffffffffffffffffffffffffff", "FUNCIONARIO",
				Instant.now().plusSeconds(600));
		assertThat(jwtService.validate(token)).isEmpty();
	}

	@Test
	void rejectsOtherAlgorithms() {
		// Mesma chave, mas HS512: o serviço só aceita HS256 (a chave precisa ter 64 bytes para assinar HS512).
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
