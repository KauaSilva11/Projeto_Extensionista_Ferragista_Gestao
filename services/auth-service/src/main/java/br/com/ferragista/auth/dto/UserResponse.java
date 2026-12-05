package br.com.ferragista.auth.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;

public record UserResponse(
		UUID id,
		String name,
		String email,
		UserRole role,
		boolean active,
		Instant createdAt) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.isActive(),
				user.getCreatedAt());
	}
}
