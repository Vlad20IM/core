package da.gov.ru.db;

import da.gov.ru.config.Stand;
import org.jooq.SQLDialect;

import java.util.Locale;

/** Конфигурация подключения к БД: url, креды, параметры пула. */
public interface DatabaseConfig {

    /** Имя конфигурации — префикс ключей в {@code .env} (например {@code EVENT_PLANNING}). */
    String name();

    /** URL подключения к БД. */
    default String getUrl() {
        return resolveCredential("URL");
    }

    /** Имя пользователя БД. */
    default String getUsername() {
        return resolveCredential("USER");
    }

    /** Пароль БД. */
    default String getPassword() {
        return resolveCredential("PASSWORD");
    }

    /** Имя класса JDBC-драйвера (по умолчанию PostgreSQL). */
    default String getDriverClassName() {
        return "org.postgresql.Driver";
    }

    /** SQL-диалект, определяемый по префиксу URL (по умолчанию PostgreSQL). */
    default SQLDialect getSqlDialect() {
        String url = getUrl();
        if (url.startsWith("jdbc:postgresql:")) return SQLDialect.POSTGRES;
        if (url.startsWith("jdbc:mysql:")) return SQLDialect.MYSQL;
        if (url.startsWith("jdbc:h2:")) return SQLDialect.H2;
        if (url.startsWith("jdbc:sqlite:")) return SQLDialect.SQLITE;
        return SQLDialect.POSTGRES;
    }

    /** Максимальный размер пула (по умолчанию 10). */
    default int getMaxPoolSize() { return 10; }

    /** Минимальное количество idle-соединений (по умолчанию 5). */
    default int getMinimumIdle() { return 5; }

    /** Таймаут подключения в мс (по умолчанию 30 с). */
    default long getConnectionTimeoutMs() { return 30000; }

    /** Таймаут простоя соединения в мс (по умолчанию 10 мин). */
    default long getIdleTimeoutMs() { return 600000; }

    /** Максимальное время жизни соединения в мс (по умолчанию 30 мин). */
    default long getMaxLifetimeMs() { return 1800000; }

    /** Разрешение креда БД по ключу DB_&lt;ИМЯ&gt;_&lt;ПАРАМЕТР&gt;. */
    private String resolveCredential(String param) {
        String value = CredentialResolver.dbCredential(name(), param);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "❌ Кред БД не найден: DB_" + name().toUpperCase(Locale.ROOT) + "_" + param.toUpperCase(Locale.ROOT)
                            + " (стенд " + Stand.get().getName() + "). Проверьте файл кредов, -D или окружение.");
        }
        return value.trim();
    }
}
