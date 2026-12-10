package br.com.ferragista.financial.service;

import java.util.UUID;

public record AuthenticatedUser(UUID id, UserRole role) {
}
