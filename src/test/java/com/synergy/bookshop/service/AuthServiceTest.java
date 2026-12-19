package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Role;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordHasher passwordHasher;

    @Test
    void registerNormalizesInputHashesPasswordAndAllowsLoginByUsernameOrEmail() {
        User user = authService.register("  Мария Иванова ", "  Maria.Ivanova ", "  Maria@Example.COM ",
                "secret123");

        assertThat(user.getId()).isNotNull();
        assertThat(user.getFullName()).isEqualTo("Мария Иванова");
        assertThat(user.getUsername()).isEqualTo("maria.ivanova");
        assertThat(user.getEmail()).isEqualTo("maria@example.com");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.isEnabled()).isTrue();
        assertThat(user.getPasswordHash()).isNotEqualTo("secret123");
        assertThat(user.getPasswordHash()).startsWith("120000$").contains("$");
        assertThat(passwordHasher.matches("secret123", user.getPasswordHash())).isTrue();

        assertThat(authService.authenticate("maria.ivanova", "secret123").getId()).isEqualTo(user.getId());
        assertThat(authService.authenticate("MARIA.IVANOVA", "secret123").getId()).isEqualTo(user.getId());
        assertThat(authService.authenticate("maria@example.com", "secret123").getId()).isEqualTo(user.getId());
        assertThat(authService.authenticate(" Maria@Example.com ", "secret123").getId()).isEqualTo(user.getId());
        assertThat(authService.isAdmin(user)).isFalse();
    }

    @Test
    void registerRejectsInvalidFieldsAndDuplicates() {
        assertThatThrownBy(() -> authService.register("A", "valid_login", "valid@example.com", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("имя и фамилию");
        assertThatThrownBy(() -> authService.register("Имя Фамилия", "ab", "valid@example.com", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Логин");
        assertThatThrownBy(() -> authService.register("Имя Фамилия", "кириллица", "valid@example.com", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Логин");
        assertThatThrownBy(() -> authService.register("Имя Фамилия", "valid_login", "not-an-email", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("электронной почты");
        assertThatThrownBy(() -> authService.register("Имя Фамилия", "valid_login", "valid@example.com", "12345"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не менее 6 символов");
        assertThatThrownBy(() -> authService.register("Имя Фамилия", "valid_login", "valid@example.com", null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не менее 6 символов");

        authService.register("Первый Читатель", "first_reader", "first@example.com", "secret123");

        assertThatThrownBy(() -> authService.register("Второй Читатель", "FIRST_READER", "second@example.com", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("логином уже зарегистрирован");
        assertThatThrownBy(() -> authService.register("Второй Читатель", "second_reader", "FIRST@example.com", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("почты уже используется");
    }

    @Test
    void authenticateRejectsWrongCredentialsBlankInputAndDisabledAccounts() {
        User user = authService.register("Пётр Читатель", "petr_reader", "petr@example.com", "secret123");

        assertThatThrownBy(() -> authService.authenticate("petr_reader", "wrong-password"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Неверный логин или пароль");
        assertThatThrownBy(() -> authService.authenticate("unknown_user", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Неверный логин или пароль");
        assertThatThrownBy(() -> authService.authenticate("", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Введите логин и пароль");
        assertThatThrownBy(() -> authService.authenticate("petr_reader", ""))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Введите логин и пароль");
        assertThatThrownBy(() -> authService.authenticate(null, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Введите логин и пароль");

        user.setEnabled(false);
        userRepository.saveAndFlush(user);
        assertThatThrownBy(() -> authService.authenticate("petr_reader", "secret123"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Неверный логин или пароль");
    }

    @Test
    void isAdminRecognizesOnlyAdministrators() {
        User admin = TestData.admin(userRepository, passwordHasher, "auth_admin");
        User reader = authService.register("Обычный Читатель", "plain_reader", "plain@example.com", "secret123");

        assertThat(authService.isAdmin(admin)).isTrue();
        assertThat(authService.isAdmin(reader)).isFalse();
        assertThat(authService.isAdmin(null)).isFalse();
        assertThat(authService.findById(admin.getId()).getRole()).isEqualTo(Role.ADMIN);
        assertThatThrownBy(() -> authService.findById(404_404L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не найден");
    }

    @Test
    void passwordHashesUseUniqueSalt() {
        String first = passwordHasher.hash("same-password");
        String second = passwordHasher.hash("same-password");

        assertThat(first).isNotEqualTo(second);
        assertThat(passwordHasher.matches("same-password", first)).isTrue();
        assertThat(passwordHasher.matches("same-password", second)).isTrue();
        assertThat(passwordHasher.matches("other-password", first)).isFalse();
        assertThat(passwordHasher.matches("same-password", "not-a-hash")).isFalse();
        assertThat(passwordHasher.matches("same-password", null)).isFalse();
    }
}
