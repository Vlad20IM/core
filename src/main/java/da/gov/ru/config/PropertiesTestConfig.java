package da.gov.ru.config;

import lombok.extern.slf4j.Slf4j;
import org.aeonbits.owner.ConfigFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Реализация по умолчанию.
 * Приоритет: системные свойства (-D) > файл config.properties > default.
 * <p>
 * Выбор файла и приоритет источников остаются здесь; типы, ключи и значения
 * по умолчанию описаны в {@link OwnerTestConfig} с помощью OWNER.
 * </p>
 **/
@Slf4j
public class PropertiesTestConfig implements TestConfig {
    private static final String DEFAULT_CONFIG_FILE = "config.properties";
    private static final String CONFIG_FILE_SYSTEM_PROPERTY = "test.config.file";

    /** Сырые свойства, загруженные из файла конфигурации. */
    protected final Properties props;

    private final OwnerTestConfig delegate;

    /** Загружает конфигурацию из config.properties и системных свойств. */
    public PropertiesTestConfig() {
        this.props = loadProperties();
        this.delegate = ConfigFactory.create(OwnerTestConfig.class, asImports(props));

        requirePositive(delegate.getBrowserContextCreationTimeout(), "browser.context.creation.timeout");
        requirePositive(delegate.getBrowserCleanupTimeout(), "browser.cleanup.timeout");

        log.info("✅ Конфигурация загружена ({}): ui.base.url={}, api.base.url={}, browser={}, "
                        + "screenshot.enabled={}, headless={}, timeout={}, browser.context.creation.timeout={}, "
                        + "browser.cleanup.timeout={}, interval={}, slow.motion={}, viewport.width={}, "
                        + "viewport.height={}, viewport.fullscreen={}, yandex.browser.path={}",
                resolveConfigFileName(), delegate.getUiBaseUrl(), delegate.getApiBaseUrl(), delegate.getBrowser(),
                delegate.isScreenshotEnabled(), delegate.isHeadless(), delegate.getTimeout(),
                delegate.getBrowserContextCreationTimeout(), delegate.getBrowserCleanupTimeout(),
                delegate.getInterval(), delegate.getSlowMotion(), delegate.getViewportWidth(),
                delegate.getViewportHeight(), delegate.isViewportFullscreen(), delegate.getYandexBrowserPath());
    }

    @Override
    public String getUiBaseUrl() {
        return delegate.getUiBaseUrl();
    }

    @Override
    public String getApiBaseUrl() {
        return delegate.getApiBaseUrl();
    }

    @Override
    public String getBrowser() {
        return delegate.getBrowser();
    }

    @Override
    public boolean isScreenshotEnabled() {
        return delegate.isScreenshotEnabled();
    }

    @Override
    public boolean isHeadless() {
        return delegate.isHeadless();
    }

    @Override
    public int getTimeout() {
        return delegate.getTimeout();
    }

    @Override
    public int getBrowserContextCreationTimeout() {
        return delegate.getBrowserContextCreationTimeout();
    }

    @Override
    public int getBrowserCleanupTimeout() {
        return delegate.getBrowserCleanupTimeout();
    }

    @Override
    public int getInterval() {
        return delegate.getInterval();
    }

    @Override
    public double getSlowMotion() {
        return delegate.getSlowMotion();
    }

    @Override
    public int getViewportWidth() {
        return delegate.getViewportWidth();
    }

    @Override
    public int getViewportHeight() {
        return delegate.getViewportHeight();
    }

    @Override
    public boolean isViewportFullscreen() {
        return delegate.isViewportFullscreen();
    }

    @Override
    public String getYandexBrowserPath() {
        return delegate.getYandexBrowserPath();
    }

    /**
     * Значение произвольного ключа конфига с приоритетом: системное свойство (-D) > файл > default.
     * Точка расширения: позволяет читать свои кастомные ключи из того же config.properties
     * без повторной загрузки файла (удобно при наследовании или композиции).
     */
    public final String getProperty(String key, String defaultValue) {
        String fromSys = System.getProperty(key);
        if (fromSys != null && !fromSys.isEmpty()) {
            return fromSys;
        }
        String fromFile = props.getProperty(key);
        if (fromFile != null && !fromFile.isEmpty()) {
            return fromFile;
        }
        return defaultValue;
    }

    /**
     * Импорт для OWNER: файл, поверх него — системные свойства.
     * Пустые значения считаются незаданными, как и в прежней реализации.
     */
    private static Map<String, String> asImports(Properties props) {
        Map<String, String> values = new HashMap<>();
        Properties system = System.getProperties();
        putAll(values, props);
        putAll(values, system);
        return values;
    }

    private static void putAll(Map<String, String> target, Properties source) {
        for (String key : source.stringPropertyNames()) {
            String value = source.getProperty(key);
            if (value != null && !value.isEmpty()) {
                target.put(key, value);
            }
        }
    }

    private static void requirePositive(int value, String key) {
        if (value <= 0) {
            throw new IllegalStateException(String.format(
                    "❌ Значение '%s' должно быть больше нуля: '%s'", key, value));
        }
    }

    /** Читает properties-файл из classpath. */
    private static Properties loadProperties() {
        String fileName = resolveConfigFileName();
        Properties props = new Properties();

        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = PropertiesTestConfig.class.getClassLoader();
        }

        try (InputStream in = cl.getResourceAsStream(fileName)) {
            if (in == null) {
                log.warn("⚠\uFE0F Файл '{}' не найден в classpath. " +
                        "Будут использоваться только системные свойства и значения по умолчанию. " +
                        "Положите '{}' в src/test/resources вашего проекта или передайте параметры через -D.",
                        fileName, fileName);
            } else {
                try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
                log.debug("✅ Файл конфигурации '{}' успешно загружен ({} ключей)", fileName, props.size());
            }
        } catch (IOException e) {
            throw new IllegalStateException("❌ Не удалось прочитать файл конфигурации '" + fileName + "'", e);
        }

        return props;
    }

    /**
     * Приоритет выбора файла конфига:
     * -Dtest.config.file > -DSTAND > -Dtest.config.profile > config.properties.
     */
    private static String resolveConfigFileName() {
        String explicitFile = System.getProperty(CONFIG_FILE_SYSTEM_PROPERTY);
        if (explicitFile != null && !explicitFile.isBlank()) {
            return explicitFile.trim();
        }

        // Стенд задан явно (-DSTAND или env STAND) — конфиг профиля config-<stand>.properties
        if (Stand.isConfigured()) {
            return "config-" + Stand.get().getName() + ".properties";
        }

        String profile = System.getProperty("test.config.profile");
        if (profile != null && !profile.isBlank() && !profile.trim().startsWith("${")) {
            return "config-" + profile.trim() + ".properties";
        }
        return DEFAULT_CONFIG_FILE;
    }
}
