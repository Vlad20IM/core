package da.gov.ru.config;

import da.gov.ru.db.CredentialResolver;

import java.util.Objects;

/**
 * Учётные записи из .env.
 */
public final class Accounts {

    private static final String LOGIN_PREFIX = "LOGIN_";
    private static final String PASSWORD_PREFIX = "PASS_";

    private Accounts() {
    }

    /** Суффикс ключей в .env, когда он отличается от имени константы enum. */
    public interface EnvKey {
        String envSuffix();
    }

    /** Логин и пароль УЗ: из системных свойств, переменных окружения или .env. */
    public static Credentials get(Enum<?> account) {
        Objects.requireNonNull(account, "УЗ не задана");

        String suffix = account instanceof EnvKey keyed ? keyed.envSuffix() : account.name();
        if (suffix == null || suffix.isBlank()) {
            throw new IllegalStateException("У УЗ " + account + " пустой суффикс ключей .env");
        }

        String login = CredentialResolver.resolve(LOGIN_PREFIX + suffix);
        String password = CredentialResolver.resolve(PASSWORD_PREFIX + suffix);

        if ((login == null || login.isBlank()) || (password == null || password.isBlank())) {
            throw new IllegalStateException(
                    "Для УЗ '" + account + "' не заданы креды. Нужны "
                            + LOGIN_PREFIX + suffix + " и " + PASSWORD_PREFIX + suffix
                            + " в .env, -D или переменных окружения");
        }
        return new Credentials(login, password);
    }

    /** Логин и пароль УЗ. */
    public record Credentials(String login, String password) {
    }
}
