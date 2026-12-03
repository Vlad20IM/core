package da.gov.ru.config;

/** Конфигурация проекта, определяемая потребителем библиотеки. */
public interface TestConfig {
    String getUiBaseUrl();
    String getApiBaseUrl();
    String getBrowser();
    boolean isScreenshotEnabled();
    boolean isHeadless();
    int getTimeout();
    /**
     * Максимальное время создания {@code BrowserContext} и первой страницы.
     * Отдельно от обычного Playwright timeout, так как {@code Browser.newContext()}
     * не поддерживает собственный timeout.
     */
    default int getBrowserContextCreationTimeout() {
        return 60000;
    }
    /** Максимальное время одного этапа закрытия ресурсов Playwright, в миллисекундах. */
    default int getBrowserCleanupTimeout() {
        return 10000;
    }
    int getInterval();
    double getSlowMotion();
    int getViewportHeight();
    int getViewportWidth();
    boolean isViewportFullscreen();
    String getYandexBrowserPath();
}
