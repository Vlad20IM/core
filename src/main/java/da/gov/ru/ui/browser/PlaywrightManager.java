package da.gov.ru.ui.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Browser.NewContextOptions;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import da.gov.ru.config.TestConfigProvider;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class PlaywrightManager {
    private static final Set<PlaywrightSession> SESSIONS =
            Collections.synchronizedSet(new HashSet<>());
    private record ContextResources(BrowserContext context, Page page) {}

    /**
     * Выбирает и запускает браузер на основе конфигурации.
     */
    private static Browser selectBrowser(Playwright playwright, String browserType) {
        if (browserType == null || browserType.trim().isEmpty()) {
            throw new IllegalArgumentException("Browser type must not be empty");
        }

        String browserTypeUpper = browserType.toUpperCase().trim();
        log.debug("Выбираем браузер: {}", browserTypeUpper);

        try {
            Browsers browser = Browsers.valueOf(browserTypeUpper);
            return browser.createInstance(playwright);
        } catch (IllegalArgumentException e) {
            String supportedBrowsers = String.join(", ",
                    java.util.Arrays.stream(Browsers.values())
                            .map(Enum::name)
                            .toArray(String[]::new));
            String errorMessage = String.format(
                    "Unsupported browser type: '%s'. Supported: %s",
                    browserType, supportedBrowsers);
            log.error(errorMessage);
            throw new IllegalArgumentException(errorMessage, e);
        } catch (Exception e) {
            String errorMessage = String.format("Failed to launch browser '%s': %s",
                    browserType, e.getMessage());
            log.error(errorMessage, e);
            throw new RuntimeException(errorMessage, e);
        }
    }

    /**
     * Создаёт сессию с {@link Playwright} и {@link Browser}. Контекст создаётся в {@code beforeEach}.
     */
    public static PlaywrightSession newSessionWithoutContext(String testId) {
        Playwright playwright = Playwright.create();
        try {
            Browser browser = selectBrowser(playwright, TestConfigProvider.getConfig().getBrowser());
            PlaywrightSession session = new PlaywrightSession(testId, playwright, browser, null, null);
            SESSIONS.add(session);

            log.info("✅ Создана Playwright-сессия '{}': браузер={}, headless={}",
                    testId,
                    TestConfigProvider.getConfig().getBrowser(),
                    TestConfigProvider.getConfig().isHeadless());
            return session;
        } catch (Throwable t) {
            try {
                if (playwright != null) {
                    playwright.close();
                }
            } catch (Exception ignored) {
            }
            throw t;
        }
    }

    public static void addNewContext(PlaywrightSession session, String testId) {
        addNewContext(session, testId, new NewContextOptions());
    }

    /**
     * Создаёт единственный контекст теста сразу с переданным storage state.
     */
    public static void addNewContext(PlaywrightSession session, String testId, Path storageStatePath) {
        if (storageStatePath == null) {
            throw new IllegalArgumentException("❌ storageStatePath не может быть null");
        }
        addNewContext(session, testId, new NewContextOptions().setStorageStatePath(storageStatePath));
    }

    /**
     * Создаёт единственный окончательный контекст теста. Настройки потребителя
     * дополняются core-defaults, если соответствующие поля не были заданы.
     */
    public static void addNewContext(
            PlaywrightSession session,
            String testId,
            NewContextOptions providedOptions
    ) {
        validateSession(session);
        Objects.requireNonNull(testId, "testId не может быть null");

        Browser browser = requireConnectedBrowser(session);
        NewContextOptions contextOptions = applyCoreContextDefaults(providedOptions);
        long creationTimeout = TestConfigProvider.getConfig().getBrowserContextCreationTimeout();

        log.info("🎭 Создаем контекст для теста \"{}\": браузер={}, headless={}, " +
                        "таймаут создания={} мс, storageState={}",
                testId,
                TestConfigProvider.getConfig().getBrowser(),
                TestConfigProvider.getConfig().isHeadless(),
                creationTimeout,
                contextOptions.storageStatePath != null || contextOptions.storageState != null);

        ContextResources resources = createContextWithTimeout(
                session,
                browser,
                contextOptions,
                testId,
                creationTimeout
        );
        try {
            session.updateContext(resources.context(), resources.page());
        } catch (RuntimeException | Error e) {
            invalidateCurrentThreadSession(session);
            throw e;
        }

        log.info("🚀 Новый контекст для теста \"{}\" инициализирован: baseUrl={}",
                testId, TestConfigProvider.getConfig().getUiBaseUrl());
    }

    private static Browser requireConnectedBrowser(PlaywrightSession session) {
        Browser browser = session.getBrowser();
        if (browser == null || !browser.isConnected()) {
            invalidateCurrentThreadSession(session);
            throw new IllegalStateException(
                    "Не удалось создать BrowserContext: Browser не подключён. " +
                            "Playwright-сессия признана нерабочей и будет пересоздана.",
                    null
            );
        }
        return browser;
    }

    private static NewContextOptions applyCoreContextDefaults(NewContextOptions providedOptions) {
        NewContextOptions options = providedOptions == null ? new NewContextOptions() : providedOptions;

        if (options.ignoreHTTPSErrors == null) {
            options.setIgnoreHTTPSErrors(true);
        }

        if (options.viewportSize == null) {
            if (TestConfigProvider.getConfig().isViewportFullscreen()) {
                options.setViewportSize(null);
            } else {
                options.setViewportSize(
                        TestConfigProvider.getConfig().getViewportWidth(),
                        TestConfigProvider.getConfig().getViewportHeight()
                );
            }
        }
        return options;
    }

    private static ContextResources createContextWithTimeout(
            PlaywrightSession session,
            Browser browser,
            NewContextOptions contextOptions,
            String testId,
            long timeoutMillis
    ) {
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Таймаут создания BrowserContext должен быть больше нуля");
        }

        try {
            return PlaywrightOperationTimeout.call("создание контекста " + testId, timeoutMillis, () -> {
                BrowserContext context = browser.newContext(contextOptions);
                Page page = context.newPage();
                page.setDefaultTimeout(TestConfigProvider.getConfig().getTimeout());
                return new ContextResources(context, page);
            });
        } catch (RuntimeException | Error error) {
            invalidateCurrentThreadSession(session);
            if (error instanceof Error fatalError) {
                throw fatalError;
            }
            if (error instanceof PlaywrightOperationTimeout.TimedOutException) {
                throw new IllegalStateException(
                        "Не удалось создать BrowserContext для теста \"" + testId + "\" за " +
                                timeoutMillis + " мс. Playwright-сессия признана нерабочей и будет пересоздана.",
                        error
                );
            }
            throw new IllegalStateException(
                    "Не удалось создать BrowserContext для теста \"" + testId + "\". " +
                            "Playwright-сессия признана нерабочей и будет пересоздана.",
                    error
            );
        }
    }

    private static void validateSession(PlaywrightSession session) {
        if (session == null) {
            throw new IllegalArgumentException("❌ PlaywrightSession не может быть null");
        }
        if (!session.isUsable()) {
            throw new IllegalStateException("Playwright-сессия " + session.getTestId() + " неработоспособна");
        }
    }

    static void invalidateCurrentThreadSession(PlaywrightSession session) {
        session.markBroken();
        SESSIONS.remove(session);
        session.abort();
    }

    /** Закрывает сессию и удаляет её из реестра. */
    public static void closeSession(PlaywrightSession session) {
        if (session == null) {
            return;
        }

        SESSIONS.remove(session);
        if (session.isBroken()) {
            session.abort();
        } else {
            session.close();
        }
    }

    /** Сессия пригодна: не закрыта и браузер подключён. */
    public static boolean isSessionUsable(PlaywrightSession session) {
        if (session == null || !session.isUsable()) {
            return false;
        }
        try {
            return session.getBrowser() != null && session.getBrowser().isConnected();
        } catch (Exception e) {
            log.debug("Не удалось проверить состояние Browser сессии {}: {}", session.getTestId(), e.getMessage());
            return false;
        }
    }

    /** Закрывает все сессии прогона. */
    public static void closeAllSessions() {
        List<PlaywrightSession> snapshot;
        // Снимаем снапшот и очищаем реестр под монитором, чтобы не держать
        // synchronizedSet на время закрытия (close() обращается к сетевым
        // Playwright-ресурсам и может быть долгим).
        synchronized (SESSIONS) {
            snapshot = new ArrayList<>(SESSIONS);
            SESSIONS.clear();
        }

        log.info("Закрытие всех {} Playwright-сессий...", snapshot.size());

        int closedCount = 0;
        for (PlaywrightSession session : snapshot) {
            try {
                if (!session.isClosed()) {
                    // Полное закрытие: BrowserContext + Browser + Playwright.
                    // Сессия сама владеет Browser/Playwright, поэтому освобождение
                    // ресурсов worker-потоков не зависит от ThreadLocal.
                    session.close();
                    closedCount++;
                }
            } catch (Exception e) {
                log.error("❌ Ошибка при закрытии сессии {}: {}",
                        session.getTestId(), e.getMessage());
            }
        }

        log.info("✅ Закрыто {} сессий", closedCount);
    }
}
