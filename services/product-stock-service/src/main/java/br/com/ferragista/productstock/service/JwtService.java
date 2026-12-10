package br.com.ferragista.productstock.service;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Valida o JWT emitido pelo Auth Service (HS256, mesma {@code JWT_SECRET}). Não emite tokens. */
@Service
public class JwtService {

	private static final int MIN_SECRET_BYTES = 32;

	private final byte[] secret;

	public JwtService(@Value("${jwt.secret}") String secret) {
		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET deve ter pelo menos " + MIN_SECRET_BYTES + " bytes.");
		}
		this.secret = bytes;
	}

	/** Retorna o usuário do token, ou vazio se o token for inválido, adulterado ou expirado. */
	public Optional<AuthenticatedUser> validate(String token) {
		try {
			SignedJWT jwt = SignedJWT.parse(token);
			if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(new MACVerifier(secret))) {
				return Optional.empty();
			}
			JWTClaimsSet claims = jwt.getJWTClaimsSet();
			Date expirationTime = claims.getExpirationTime();
			if (expirationTime == null || !expirationTime.toInstant().isAfter(Instant.now())) {
				return Optional.empty();
			}
			UUID id = UUID.fromString(claims.getSubject());
			UserRole role = UserRole.valueOf(claims.getStringClaim("role"));
			return Optional.of(new AuthenticatedUser(id, role));
		}
		catch (ParseException | JOSEException | IllegalArgumentException | NullPointerException ex) {
			return Optional.empty();
		}
	}
}
