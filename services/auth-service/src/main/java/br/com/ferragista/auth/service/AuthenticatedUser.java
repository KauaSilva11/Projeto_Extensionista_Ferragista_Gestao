package br.com.ferragista.auth.service;

import java.util.UUID;

import br.com.ferragista.auth.entity.UserRole;

public record AuthenticatedUser(UUID id, UserRole role) {
}
