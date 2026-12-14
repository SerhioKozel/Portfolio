package by.strimka.web.service;

import by.strimka.storage.UserRepository;
import by.strimka.web.exception.UsernameTakenException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Регистрация учётных записей. Хранит только BCrypt-хеш пароля.
 */
@Service
public class UserAccountService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Создаёт сервис поверх репозитория и кодировщика паролей.
     */
    public UserAccountService(UserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Создаёт учётную запись. Занятое имя даёт {@link UsernameTakenException}.
     *
     * @param username имя пользователя
     * @param email необязательный email
     * @param password пароль в открытом виде; сохраняется только хеш
     */
    public void register(String username, String email, String password) {
        String name = username.trim();
        if (repository.existsByUsername(name)) {
            throw new UsernameTakenException();
        }
        String mail = email == null || email.isBlank() ? null : email.trim();
        try {
            repository.insert(name, mail, passwordEncoder.encode(password));
        } catch (DataIntegrityViolationException exception) {
            // Гонка двух регистраций: уникальный индекс не дал создать дубликат.
            throw new UsernameTakenException();
        }
    }
}
