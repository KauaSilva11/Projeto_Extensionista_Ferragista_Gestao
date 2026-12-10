package br.com.ferragista.auth.service;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;

@Service
public class JwtService {

	private static final int MIN_SECRET_BYTES = 32;

	private final byte[] secret;
	private final Duration expiration;

	public JwtService(@Value("${jwt.secret}") String secret,
			@Value("${jwt.expiration-minutes}") long expirationMinutes) {
		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET deve ter pelo menos " + MIN_SECRET_BYTES + " bytes.");
		}
		if (expirationMinutes <= 0) {
			throw new IllegalStateException("JWT_EXPIRATION_MINUTES deve ser maior que zero.");
		}
		this.secret = bytes;
		this.expiration = Duration.ofMinutes(expirationMinutes);
	}

	public String generateToken(User user) {
		Instant now = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.subject(user.getId().toString())
				.claim("email", user.getEmail())
				.claim("role", user.getRole().name())
				.issueTime(Date.from(now))
				.expirationTime(Date.from(now.plus(expiration)))
				.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		try {
			jwt.sign(new MACSigner(secret));
		}
		catch (JOSEException ex) {
			throw new IllegalStateException("Falha ao assinar o token.", ex);
		}
		return jwt.serialize();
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
