package da.gov.ru.ui.extension;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Browser.NewContextOptions;
import da.gov.ru.ui.browser.BrowserContextOptionsProvider;
import com.microsoft.playwright.Page;
import da.gov.ru.config.TestConfigProvider;
import da.gov.ru.ui.browser.PlaywrightManager;
import da.gov.ru.ui.browser.PlaywrightSession;
import da.gov.ru.ui.context.TestContext;
import da.gov.ru.ui.utils.ScreenshotUtils;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store.CloseableResource;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.TestWatcher;

import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

import static da.gov.ru.ui.browser.PlaywrightManager.addNewContext;
import static da.gov.ru.ui.utils.ScreenshotUtils.takeScreenshot;

/**
 * Playwright для JUnit 5: Browser на worker-поток, контекст + Page на тест.
 *
 * <p>Подробная схема вызовов — в README, раздел «UI ТЕСТИРОВАНИЕ» → «Жизненный цикл Playwright».
 */
@Slf4j
public class PlaywrightExtension implements
        BeforeEachCallback,
        ParameterResolver,
        TestWatcher {
    private static final ThreadLocal<PlaywrightSession> THREAD_SESSION = new ThreadLocal<>();
    private static final Namespace NAMESPACE = Namespace.create(PlaywrightExtension.class);
    private static final String SHUTDOWN_KEY = "playwright-shutdown";

    /** Готовит сессию потока и новый контекст — выполняется ДО @BeforeEach. */
    @Override
    public void beforeEach(ExtensionContext context) {
        registerShutdownHook(context);
        TestContext.clear();
        String testName = context.getDisplayName();
        String threadName = Thread.currentThread().getName();

        log.debug("\uD83C\uDFC1 Начало выполнения теста '{}' в потоке: {}", testName, threadName);

        PlaywrightSession session = getOrCreateThreadSession();
        String testId = session.getTestId() + "-" + testName;

        try {
            if (session.getContext() != null) {
                session.closeContext();
            }
            NewContextOptions options = provideContextOptions(context);
            addNewContext(session, testId, options);
        } catch (RuntimeException | Error error) {
            discardCurrentThreadSession(session);
            throw error;
        }

        THREAD_SESSION.set(session);

        log.info("ℹ\uFE0F Тест '{}' использует новый контекст в сессии '{}' в потоке {}",
                testName, session.getTestId(), threadName);
    }

    /** Сессия (Playwright + Browser) на worker-поток, создаётся при первом обращении. */
    private PlaywrightSession getOrCreateThreadSession() {
        PlaywrightSession session = THREAD_SESSION.get();

        if (session != null && !PlaywrightManager.isSessionUsable(session)) {
            log.warn("⚠️ Сессия '{}' больше не пригодна (закрыта или Browser отключён), создаём новую",
                    session.getTestId());
            PlaywrightManager.closeSession(session);
            THREAD_SESSION.remove();
            session = null;
        }

        if (session == null) {
            String sessionId = "pw-" + Thread.currentThread().getId();

            // Контекст будет создан в beforeEach для каждого теста
            session = PlaywrightManager.newSessionWithoutContext(sessionId);
            THREAD_SESSION.set(session);

            log.info("✅ Создана новая Playwright-сессия '{}' для потока {} (без контекста)",
                    sessionId, Thread.currentThread().getName());
        }

        return session;
    }


    /** options до newContext(): @UseBrowserContextOptions > provider теста > пустые. */
    NewContextOptions provideContextOptions(ExtensionContext context) {
        BrowserContextOptionsProvider provider = findAnnotatedProvider(context);

        if (provider == null) {
            Object testInstance = context.getTestInstance().orElse(null);
            if (testInstance instanceof BrowserContextOptionsProvider instanceProvider) {
                provider = instanceProvider;
            }
        }

        if (provider == null) {
            return new NewContextOptions();
        }

        NewContextOptions options = provider.provideContextOptions(context);
        if (options == null) {
            throw new IllegalStateException(
                    "BrowserContextOptionsProvider " + provider.getClass().getName() + " вернул null"
            );
        }
        return options;
    }

    /** Провайдер из аннотации: метод > класс. */
    private BrowserContextOptionsProvider findAnnotatedProvider(ExtensionContext context) {
        UseBrowserContextOptions annotation = context.getTestMethod()
                .map(method -> method.getAnnotation(UseBrowserContextOptions.class))
                .orElse(null);

        if (annotation == null) {
            annotation = context.getRequiredTestClass().getAnnotation(UseBrowserContextOptions.class);
        }
        if (annotation == null) {
            return null;
        }

        try {
            var constructor = annotation.value().getDeclaredConstructor();
            if (!constructor.canAccess(null)) {
                constructor.setAccessible(true);
            }
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Не удалось создать BrowserContextOptionsProvider " + annotation.value().getName(),
                    e
            );
        }
    }

    private static void discardCurrentThreadSession(PlaywrightSession session) {
        if (THREAD_SESSION.get() == session) {
            THREAD_SESSION.remove();
        }
        PlaywrightManager.closeSession(session);
    }

    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        log.debug("Тест отключен: {}", context.getDisplayName());
    }

    @Override
    public void testSuccessful(ExtensionContext context) {
        String testName = context.getDisplayName();
        log.debug("Тест успешно завершен: {}", testName);
    }

    @Override
    public void testAborted(ExtensionContext context, Throwable cause) {
        String testName = context.getDisplayName();
        log.warn("Тест прерван: {}", testName);
    }

    /** TestWatcher: скриншоты вкладок упавшего теста (контекст ещё открыт). */
    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        String testName = context.getDisplayName();
        log.info("Тест упал: {}", testName);
        if (TestConfigProvider.getConfig().isScreenshotEnabled()) {
            log.info("Cоздаем скриншот на странице с ошибкой");

            PlaywrightSession session = getSession(context);
            if (session != null) {
                attachScreenshotsForOpenPages(session, testName);
            }
        }
    }

    private void attachScreenshotsForOpenPages(PlaywrightSession session, String testName) {
        BrowserContext browserContext = session.getContext();
        if (browserContext == null) {
            log.warn("Невозможно создать скриншоты: BrowserContext отсутствует");
            return;
        }

        List<Page> pages;
        try {
            pages = new ArrayList<>(browserContext.pages());
        } catch (Exception e) {
            log.warn("Не удалось получить список вкладок для скриншотов: {}", e.getMessage());
            return;
        }

        int openPageNumber = 0;
        for (Page page : pages) {
            if (page == null || page.isClosed()) {
                continue;
            }

            openPageNumber++;
            try {
                ScreenshotUtils.attachScreenshotToAllure(
                        takeScreenshot(page),
                        "Fail_" + testName + "_tab_" + openPageNumber
                );
            } catch (Exception e) {
                log.warn("Не удалось создать скриншот вкладки {}: {}", openPageNumber, e.getMessage());
            }
        }
    }

    /** Один CloseableResource в root-store: закроет все сессии в конце прогона. */
    private static void registerShutdownHook(ExtensionContext context) {
        context.getRoot().getStore(NAMESPACE)
                .getOrComputeIfAbsent(SHUTDOWN_KEY, key -> new ShutdownHook(), ShutdownHook.class);
    }

    /** JUnit вызовет один раз после всех тестов. */
    private static final class ShutdownHook implements CloseableResource {
        @Override
        public void close() {
            log.info("\n" + "=".repeat(80)
                    + "\n\uD83C\uDFC1 ВСЕ ТЕСТЫ ЗАВЕРШЕНЫ"
                    + "\n\uD83D\uDD12 Закрытие всех Playwright-сессий\n"
                    + "=".repeat(80));
            closeAllSessions();
        }
    }

    /** Закрывает сессии всех потоков (только из ShutdownHook). */
    public static void closeAllSessions() {
        PlaywrightManager.closeAllSessions();
        THREAD_SESSION.remove();
    }

    /** Сессия текущего потока из ThreadLocal (аргумент не используется). */
    public PlaywrightSession getSession(ExtensionContext context) {
        return THREAD_SESSION.get();
    }

    /** То же, но мёртвую сессию инвалидирует и возвращает null. */
    public static PlaywrightSession getCurrentThreadSession() {
        PlaywrightSession session = THREAD_SESSION.get();
        if (session != null && !PlaywrightManager.isSessionUsable(session)) {
            discardCurrentThreadSession(session);
            return null;
        }
        return session;
    }

    /** Поддерживаемые параметры: Session, Page, BrowserContext, TestContext. */
    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        Class<?> type = parameterContext.getParameter().getType();
        return type.equals(PlaywrightSession.class)
                || type.equals(com.microsoft.playwright.Page.class) // можно просить напрямую Playwright `Page`
                || type.equals(com.microsoft.playwright.BrowserContext.class) // или `BrowserContext`
                || type.equals(TestContext.class);
    }

    /** Отдаёт параметр из сессии, подготовленной beforeEach. */
    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        Class<?> type = parameterContext.getParameter().getType();
        if (type.equals(TestContext.class)) {
            return new TestContext();
        }
        PlaywrightSession session = THREAD_SESSION.get();
        if (session == null) {
            throw new IllegalStateException("❌ PlaywrightSession не найдена для теста. Убедитесь, что PlaywrightExtension зарегистрирован.");
        }

        if (type.equals(PlaywrightSession.class)) {
            return session;
        }
        if (type.equals(com.microsoft.playwright.Page.class)) {
            Page page = session.getPage();
            if (page == null) {
                throw new IllegalStateException("❌ Page не создана. Контекст должен быть создан в beforeEach.");
            }
            return page;
        }
        if (type.equals(com.microsoft.playwright.BrowserContext.class)) {
            BrowserContext context = session.getContext();
            if (context == null) {
                throw new IllegalStateException("❌ BrowserContext не создан. Контекст должен быть создан в beforeEach.");
            }
            return context;
        }
        throw new IllegalStateException("❌ Unsupported parameter type: " + type);
    }
}
