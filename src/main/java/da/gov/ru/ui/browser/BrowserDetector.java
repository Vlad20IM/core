package da.gov.ru.ui.browser;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Paths;

@Slf4j
public final class BrowserDetector {

    private BrowserDetector() {}

    /** Стандартные пути к Yandex Browser для разных ОС */
    private static final String[] WINDOWS_PATHS = {
            System.getenv("LOCALAPPDATA") + "/Yandex/YandexBrowser/Application/browser.exe",
            System.getenv("PROGRAMFILES") + "/Yandex/YandexBrowser/Application/browser.exe",
            System.getenv("PROGRAMFILES(X86)") != null
                    ? System.getenv("PROGRAMFILES(X86)") + "/Yandex/YandexBrowser/Application/browser.exe"
                    : null,
            System.getProperty("user.home") + "/AppData/Local/Yandex/YandexBrowser/Application/browser.exe"
    };

    private static final String[] LINUX_PATHS = {
            System.getProperty("user.home") + "/.local/share/yandex-browser/browser",
            "/usr/bin/yandex-browser",
            "/opt/yandex/browser/browser"
    };

    private static final String[] MACOS_PATHS = {
            "/Applications/Yandex.app/Contents/MacOS/Yandex",
            System.getProperty("user.home") + "/Applications/Yandex.app/Contents/MacOS/Yandex"
    };

    /**
     * Автоматически определяет путь к Yandex Browser на основе ОС.
     */
    public static String autoDetectYandexBrowserPath() {
        String os = System.getProperty("os.name").toLowerCase();
        String[] pathsToCheck;

        if (os.contains("win")) {
            pathsToCheck = WINDOWS_PATHS;
        } else if (os.contains("linux")) {
            pathsToCheck = LINUX_PATHS;
        } else if (os.contains("mac")) {
            pathsToCheck = MACOS_PATHS;
        } else {
            log.warn("⚠️ Неподдерживаемая ОС для автоматического определения: {}", os);
            return null;
        }

        log.debug("🔍 Поиск Yandex Browser в стандартных расположениях для ОС: {}", os);
        for (String path : pathsToCheck) {
            if (path != null && isValidBrowserPath(path)) {
                log.debug("✅ Найден браузер по пути: {}", path);
                return path;
            }
        }

        log.debug("❌ Браузер не найден в стандартных расположениях");
        return null;
    }

    /**
     * Возвращает путь к Yandex Browser: сначала из конфигурации, затем автодетект.
     *
     * @param configuredPath путь из конфигурации (может быть null или пустым)
     * @throws IllegalStateException если браузер не найден
     */
    public static String getYandexPath(String configuredPath) {
        log.debug("🔍 Поиск Yandex Browser");

        if (configuredPath != null && !configuredPath.trim().isEmpty()) {
            if (isValidBrowserPath(configuredPath)) {
                log.info("✅ Используется путь к браузеру из конфигурации: {}", configuredPath);
                return configuredPath;
            }
            log.warn("⚠️ Путь из конфигурации невалиден: {}. Пытаемся найти автоматически...", configuredPath);
        }

        String autoDetectedPath = autoDetectYandexBrowserPath();
        if (autoDetectedPath != null) {
            log.info("✅ Автоматически определён путь к браузеру: {}", autoDetectedPath);
            return autoDetectedPath;
        }

        log.error("❌ Yandex Browser не найден!");
        throw new IllegalStateException("❌ Yandex Browser не найден! Проверьте конфигурацию или установите браузер.");
    }

    /**
     * Проверяет, является ли путь валидным (файл существует и доступен).
     */
    public static boolean isValidBrowserPath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return false;
        }
        try {
            return Files.exists(Paths.get(path)) && Files.isRegularFile(Paths.get(path));
        } catch (Exception e) {
            log.debug("❌ Ошибка при проверке пути {}: {}", path, e.getMessage());
            return false;
        }
    }
}
