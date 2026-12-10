package br.com.ferragista.auth.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.auth.dto.LoginRequest;
import br.com.ferragista.auth.dto.RegisterRequest;
import br.com.ferragista.auth.dto.TokenResponse;
import br.com.ferragista.auth.dto.UpdateUserRequest;
import br.com.ferragista.auth.dto.UserResponse;
import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;
import br.com.ferragista.auth.exception.ApiException;
import br.com.ferragista.auth.repository.UserRepository;

@Service
public class AuthService {

	private static final String BEARER_PREFIX = "Bearer ";
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	/**
	 * Sem nenhum usuário cadastrado, cria o único PROPRIETARIO. Depois disso, somente
	 * um PROPRIETARIO autenticado pode cadastrar usuários, sempre como FUNCIONARIO.
	 */
	@Transactional
	public UserResponse register(RegisterRequest request, String authorizationHeader) {
		UserRole role;
		if (userRepository.count() == 0) {
			role = UserRole.PROPRIETARIO;
		}
		else {
			requireOwner(authorizationHeader);
			role = UserRole.FUNCIONARIO;
		}

		if (passwordTooLong(request.password())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
					"password: tamanho deve ser no máximo 72 bytes");
		}
		String email = User.normalizeEmail(request.email());
		if (userRepository.existsByEmail(email)) {
			throw emailAlreadyExists();
		}

		User user = new User(request.name(), email, passwordEncoder.encode(request.password()), role);
		try {
			return UserResponse.from(userRepository.saveAndFlush(user));
		}
		catch (DataIntegrityViolationException ex) {
			throw emailAlreadyExists();
		}
	}

	@Transactional(readOnly = true)
	public TokenResponse login(LoginRequest request) {
		if (passwordTooLong(request.password())) {
			throw invalidCredentials();
		}
		User user = userRepository.findByEmail(User.normalizeEmail(request.email()))
				.orElseThrow(AuthService::invalidCredentials);
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash()) || !user.isActive()) {
			throw invalidCredentials();
		}
		return TokenResponse.bearer(jwtService.generateToken(user));
	}

	@Transactional(readOnly = true)
	public List<UserResponse> listEmployees(String authorizationHeader) {
		requireOwner(authorizationHeader);
		return userRepository.findAllByRoleAndActiveTrueOrderByNameAsc(UserRole.FUNCIONARIO).stream()
				.map(UserResponse::from).toList();
	}

	@Transactional
	public UserResponse updateEmployee(UUID id, UpdateUserRequest request, String authorizationHeader) {
		requireOwner(authorizationHeader);
		User employee = findActiveEmployee(id);
		String email = User.normalizeEmail(request.email());
		if (userRepository.existsByEmailAndIdNot(email, id)) {
			throw emailAlreadyExists();
		}
		employee.setName(request.name());
		employee.setEmail(email);
		try {
			return UserResponse.from(userRepository.saveAndFlush(employee));
		}
		catch (DataIntegrityViolationException ex) {
			throw emailAlreadyExists();
		}
	}

	@Transactional
	public void deactivateEmployee(UUID id, String authorizationHeader) {
		requireOwner(authorizationHeader);
		User employee = userRepository.findById(id)
				.filter(user -> user.getRole() == UserRole.FUNCIONARIO)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Funcionário não encontrado."));
		employee.setActive(false);
		userRepository.saveAndFlush(employee);
	}

	private User findActiveEmployee(UUID id) {
		User user = userRepository.findById(id).filter(User::isActive)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Funcionário não encontrado."));
		if (user.getRole() != UserRole.FUNCIONARIO) {
			throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Funcionário não encontrado.");
		}
		return user;
	}

	private void requireOwner(String authorizationHeader) {
		if (authorizationHeader == null || !authorizationHeader.regionMatches(true, 0, BEARER_PREFIX, 0,
				BEARER_PREFIX.length())) {
			throw unauthorized();
		}
		AuthenticatedUser caller = jwtService.validate(authorizationHeader.substring(BEARER_PREFIX.length()).trim())
				.orElseThrow(AuthService::unauthorized);
		User user = userRepository.findById(caller.id()).filter(User::isActive)
				.orElseThrow(AuthService::unauthorized);
		if (user.getRole() != UserRole.PROPRIETARIO) {
			throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
					"Apenas o proprietário pode cadastrar usuários.");
		}
	}

	private static boolean passwordTooLong(String password) {
		return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
	}

	private static ApiException invalidCredentials() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Credenciais inválidas.");
	}

	private static ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Autenticação necessária.");
	}

	private static ApiException emailAlreadyExists() {
		return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Já existe um usuário com este e-mail.");
	}
}
