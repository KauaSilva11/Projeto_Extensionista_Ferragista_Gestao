package br.com.ferragista.sales.service;

import java.util.UUID;

public record AuthenticatedUser(UUID id, UserRole role) {
}
