package br.com.ferragista.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.ferragista.auth.dto.LoginRequest;
import br.com.ferragista.auth.dto.RegisterRequest;
import br.com.ferragista.auth.dto.UserResponse;
import br.com.ferragista.auth.entity.User;
import br.com.ferragista.auth.entity.UserRole;
import br.com.ferragista.auth.exception.ApiException;
import br.com.ferragista.auth.repository.UserRepository;

class AuthServiceTests {

	private final UserRepository repository = mock(UserRepository.class);
	private final PasswordEncoder encoder = new BCryptPasswordEncoder();
	private final JwtService jwtService = new JwtService("0123456789abcdef0123456789abcdef", 60);
	private final AuthService service = new AuthService(repository, encoder, jwtService);

	@BeforeEach
	void setUp() {
		when(repository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));
	}

	private static RegisterRequest request(String email) {
		return new RegisterRequest("Maria", email, "senha-1234");
	}

	private User owner() {
		User owner = new User("Dono", "dono@ferragista.com", encoder.encode("senha-1234"), UserRole.PROPRIETARIO);
		when(repository.findById(owner.getId())).thenReturn(Optional.of(owner));
		return owner;
	}

	@Test
	void firstRegistrationCreatesOwnerWithHashedPasswordAndNormalizedEmail() {
		when(repository.count()).thenReturn(0L);

		UserResponse response = service.register(request("  Maria@Ferragista.COM "), null);

		assertEquals(UserRole.PROPRIETARIO, response.role());
		assertEquals("maria@ferragista.com", response.email());
		org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
		verify(repository).saveAndFlush(captor.capture());
		assertNotEquals("senha-1234", captor.getValue().getPasswordHash());
		assertEquals(true, encoder.matches("senha-1234", captor.getValue().getPasswordHash()));
	}

	@Test
	void registrationWithExistingUsersRequiresAuthentication() {
		when(repository.count()).thenReturn(1L);

		ApiException ex = assertThrows(ApiException.class, () -> service.register(request("a@b.com"), null));

		assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void ownerRegistersEmployeeRegardlessOfAnyRequestedRole() {
		when(repository.count()).thenReturn(1L);
		User owner = owner();
		String header = "Bearer " + jwtService.generateToken(owner);

		UserResponse response = service.register(request("func@ferragista.com"), header);

		assertEquals(UserRole.FUNCIONARIO, response.role());
	}

	@Test
	void employeeCannotRegisterUsers() {
		when(repository.count()).thenReturn(2L);
		User employee = new User("Func", "f@ferragista.com", "hash", UserRole.FUNCIONARIO);
		when(repository.findById(employee.getId())).thenReturn(Optional.of(employee));
		String header = "Bearer " + jwtService.generateToken(employee);

		ApiException ex = assertThrows(ApiException.class, () -> service.register(request("x@y.com"), header));

		assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
	}

	@Test
	void duplicateEmailReturnsConflict() {
		when(repository.count()).thenReturn(0L);
		when(repository.existsByEmail("maria@ferragista.com")).thenReturn(true);

		ApiException ex = assertThrows(ApiException.class,
				() -> service.register(request("MARIA@ferragista.com"), null));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
	}

	@Test
	void loginReturnsValidTokenForActiveUser() {
		User user = new User("Maria", "maria@ferragista.com", encoder.encode("senha-1234"), UserRole.FUNCIONARIO);
		when(repository.findByEmail("maria@ferragista.com")).thenReturn(Optional.of(user));

		String token = service.login(new LoginRequest(" Maria@Ferragista.com", "senha-1234")).accessToken();

		assertEquals(user.getId(), jwtService.validate(token).orElseThrow().id());
	}

	@Test
	void loginRejectsWrongPasswordUnknownEmailAndInactiveUserWithSameError() {
		User inactive = new User("Ina", "ina@ferragista.com", encoder.encode("senha-1234"), UserRole.FUNCIONARIO);
		inactive.setActive(false);
		User active = new User("Ana", "ana@ferragista.com", encoder.encode("senha-1234"), UserRole.FUNCIONARIO);
		when(repository.findByEmail("ina@ferragista.com")).thenReturn(Optional.of(inactive));
		when(repository.findByEmail("ana@ferragista.com")).thenReturn(Optional.of(active));
		when(repository.findByEmail("nao@ferragista.com")).thenReturn(Optional.empty());

		for (LoginRequest bad : new LoginRequest[] {
				new LoginRequest("ina@ferragista.com", "senha-1234"),
				new LoginRequest("ana@ferragista.com", "errada-123"),
				new LoginRequest("nao@ferragista.com", "senha-1234") }) {
			ApiException ex = assertThrows(ApiException.class, () -> service.login(bad));
			assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
			assertEquals("Credenciais inválidas.", ex.getMessage());
		}
	}
}
