package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Role;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.security.AuthContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("[a-zA-Z0-9_.-]{3,30}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;

    public AuthService(UserRepository userRepository, PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    /**
     * Регистрация нового читателя. Логин и e-mail приводятся к нижнему регистру.
     */
    @Transactional
    public User register(String fullName, String username, String email, String password) {
        String cleanName = fullName == null ? "" : fullName.trim();
        String cleanUsername = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);

        if (cleanName.length() < 2 || cleanName.length() > 120) {
            throw new BusinessException("Укажите имя и фамилию (от 2 до 120 символов).");
        }
        if (!USERNAME_PATTERN.matcher(cleanUsername).matches()) {
            throw new BusinessException("Логин должен содержать 3–30 латинских букв, цифр, точек, дефисов или подчёркиваний.");
        }
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches() || cleanEmail.length() > 160) {
            throw new BusinessException("Укажите корректный адрес электронной почты.");
        }
        if (password == null || password.length() < 6) {
            throw new BusinessException("Пароль должен содержать не менее 6 символов.");
        }
        if (password.length() > 100) {
            throw new BusinessException("Пароль слишком длинный.");
        }
        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new BusinessException("Пользователь с таким логином уже зарегистрирован.");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new BusinessException("Этот адрес электронной почты уже используется.");
        }

        User user = new User();
        user.setFullName(cleanName);
        user.setUsername(cleanUsername);
        user.setEmail(cleanEmail);
        user.setPasswordHash(passwordHasher.hash(password));
        user.setRole(Role.USER);
        user.setEnabled(true);
        return userRepository.save(user);
    }

    /**
     * Проверка логина (можно вводить логин или e-mail) и пароля.
     */
    @Transactional(readOnly = true)
    public User authenticate(String login, String password) {
        String cleanLogin = login == null ? "" : login.trim();
        if (cleanLogin.isEmpty() || password == null || password.isEmpty()) {
            throw new BusinessException("Введите логин и пароль.");
        }
        User user = userRepository.findByUsernameIgnoreCase(cleanLogin)
                .or(() -> userRepository.findByEmailIgnoreCase(cleanLogin))
                .orElseThrow(() -> new BusinessException("Неверный логин или пароль."));
        if (!user.isEnabled() || !passwordHasher.matches(password, user.getPasswordHash())) {
            throw new BusinessException("Неверный логин или пароль.");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Пользователь не найден."));
    }

    /**
     * Возвращает текущего пользователя из сессии Vaadin.
     */
    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Long userId = AuthContext.getUserId();
        if (userId == null) {
            throw new BusinessException("Сессия истекла. Войдите в систему заново.");
        }
        User user = findById(userId);
        if (!user.isEnabled()) {
            throw new BusinessException("Учётная запись заблокирована.");
        }
        return user;
    }

    public boolean isAdmin(User user) {
        return user != null && user.getRole() == Role.ADMIN;
    }
}
