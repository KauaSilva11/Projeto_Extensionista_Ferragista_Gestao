package br.com.ferragista.financial;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Gera tokens no formato do Auth Service para os testes. */
public final class TestTokens {

	public static final String SECRET = "0123456789abcdef0123456789abcdef";

	private TestTokens() {
	}

	public static String token(String secret, JWSAlgorithm algorithm, String role, Instant expiration) {
		try {
			JWTClaimsSet claims = new JWTClaimsSet.Builder()
					.subject(UUID.randomUUID().toString())
					.claim("email", "ana@ferragista.com")
					.claim("role", role)
					.issueTime(new Date())
					.expirationTime(Date.from(expiration))
					.build();
			SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims);
			jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
			return jwt.serialize();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	public static String token(String secret, String role, Instant expiration) {
		return token(secret, JWSAlgorithm.HS256, role, expiration);
	}

	public static String valid(String role) {
		return token(SECRET, role, Instant.now().plusSeconds(600));
	}
}
