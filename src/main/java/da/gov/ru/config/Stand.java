package da.gov.ru.config;

import lombok.extern.slf4j.Slf4j;

/**
 * Текущий стенд: {@code -DSTAND} → переменная {@code STAND} → {@code dev}.
 * Определяет, какой файл кредов читать: {@code .env.<стенд>} или {@code .env}.
 */
@Slf4j
public final class Stand {
    private static final String STAND_PROPERTY = "STAND";
    private static final String DEFAULT_STAND = "dev";

    private static volatile Stand instance;

    private final String name;
    private final boolean configured;

    private Stand() {
        String explicit = readExplicit();
        this.configured = explicit != null;
        this.name = configured ? explicit : DEFAULT_STAND;
        log.info("🌍 Стенд: {}", name);
    }

    /** Актуальный стенд; создаётся при первом обращении. */
    public static Stand get() {
        Stand current = instance;
        if (current == null) {
            synchronized (Stand.class) {
                current = instance;
                if (current == null) {
                    current = new Stand();
                    instance = current;
                }
            }
        }
        return current;
    }

    /** Стенд задан явно через {@code -DSTAND} или переменную окружения. */
    public static boolean isConfigured() {
        return get().configured;
    }

    /** Имя стенда, например {@code qa-2}. */
    public String getName() {
        return name;
    }

    private static String readExplicit() {
        String value = System.getProperty(STAND_PROPERTY);
        if (isUnset(value)) {
            value = System.getenv(STAND_PROPERTY);
        }
        return isUnset(value) ? null : value.trim();
    }

    private static boolean isUnset(String value) {
        return value == null || value.isBlank() || value.trim().startsWith("${");
    }
}
