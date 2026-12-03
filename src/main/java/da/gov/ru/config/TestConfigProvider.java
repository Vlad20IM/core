package da.gov.ru.config;

import lombok.extern.slf4j.Slf4j;

import java.util.Objects;

/** Синглтон-провайдер TestConfig: автозагрузка из config.properties или программная установка через setConfig(). */
@Slf4j
public class TestConfigProvider {

    private static volatile TestConfig config;

    /** Программная установка конфига. Вызывать до первого getConfig(). */
    public static void setConfig(TestConfig testConfig) {
        Objects.requireNonNull(testConfig, "TestConfig cannot be null");
        synchronized (TestConfigProvider.class) {
            if (config != null) {
                throw new IllegalStateException(
                        "⚠️ TestConfig уже инициализирован (" + config.getClass().getName() + "). " +
                                "Повторная установка запрещена — вызывайте setConfig() до первого getConfig().");
            }
            config = testConfig;
        }
        log.info("✅ Конфигурация установлена программно: {}", testConfig.getClass().getName());
    }

    /** Возвращает конфиг. Если не задан — создаёт PropertiesTestConfig из config.properties. */
    public static TestConfig getConfig() {
        TestConfig c = config;
        if (c == null) {
            synchronized (TestConfigProvider.class) {
                c = config;
                if (c == null) {
                    log.debug("⚠️ TestConfig не задан явно — выполняется автозагрузка из config.properties");
                    c = new PropertiesTestConfig();
                    config = c;
                }
            }
        }
        return c;
    }

    /** Конфиг уже инициализирован. */
    public static boolean isConfigSet() {
        return config != null;
    }
}
