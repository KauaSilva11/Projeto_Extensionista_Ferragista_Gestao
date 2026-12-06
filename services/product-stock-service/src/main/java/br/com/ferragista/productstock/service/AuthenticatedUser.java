package br.com.ferragista.productstock.service;

import java.util.UUID;

public record AuthenticatedUser(UUID id, UserRole role) {
}
