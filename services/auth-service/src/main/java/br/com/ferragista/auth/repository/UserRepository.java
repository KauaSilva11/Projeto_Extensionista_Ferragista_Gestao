package br.com.ferragista.auth.repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;

public interface UserRepository extends JpaRepository<User, UUID> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByEmailAndIdNot(String email, UUID id);

	List<User> findAllByRoleAndActiveTrueOrderByNameAsc(UserRole role);
}
