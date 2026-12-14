package by.strimka.web.security;

import by.strimka.storage.UserAccount;
import by.strimka.storage.UserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Загружает пользователя из SQLite для проверки пароля при входе.
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private static final String ROLE = "USER";

    private final UserRepository repository;

    /**
     * Создаёт сервис поверх репозитория пользователей.
     */
    public AppUserDetailsService(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount account = repository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("пользователь не найден"));
        return User.withUsername(account.username())
                .password(account.passwordHash())
                .roles(ROLE)
                .build();
    }
}
