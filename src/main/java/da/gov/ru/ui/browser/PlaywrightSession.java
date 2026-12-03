package da.gov.ru.ui.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import da.gov.ru.config.TestConfigProvider;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * Сессия Playwright, содержащая все необходимые компоненты для работы с браузером
 */
@Slf4j
public class PlaywrightSession implements AutoCloseable {
    @Getter
    private final String testId;
    private final Playwright playwright;
    @Getter
    private final Browser browser;
    @Getter
    private volatile BrowserContext context;
    @Getter
    private volatile Page page;
    @Getter
    private volatile boolean closed = false;
    @Getter
    private volatile boolean broken = false;
    private boolean transportClosed;

    public PlaywrightSession(String testId,
                             Playwright playwright,
                             Browser browser,
                             BrowserContext context,
                             Page page) {
        this.testId = testId;
        this.playwright = playwright;
        this.browser = browser;
        this.context = context;
        this.page = page;
    }

    /**
     * Обновляет контекст и страницу для сессии.
     * Используется для создания нового чистого контекста для каждого теста.
     *
     * @param newContext новый BrowserContext
     * @param newPage новая Page
     */
    public synchronized void updateContext(BrowserContext newContext, Page newPage) {
        if (closed || broken) {
            throw new IllegalStateException("Playwright-сессия " + testId + " неработоспособна");
        }
        // Старый контекст должен быть закрыт перед вызовом этого метода
        // через closeContext() в PlaywrightExtension.beforeEach()
        this.context = newContext;
        this.page = newPage;
        log.debug("✅ Контекст и страница обновлены для сессии {}", testId);
    }

    public boolean isUsable() {
        return !closed && !broken;
    }

    public void markBroken() {
        broken = true;
    }

    /**
     * Закрывает только контекст сессии.
     * Browser и Playwright не закрываются, так как они переиспользуются между тестами.
     */
    public void closeContext() {
        BrowserContext contextToClose;
        // Синхронизация для предотвращения гонок при одновременном закрытии из разных потоков.
        // Забираем ссылку на контекст и обнуляем её атомарно — только один поток реально закроет контекст.
        synchronized (this) {
            if (closed || context == null) {
                return;
            }
            contextToClose = context;
            context = null;
            page = null;
        }

        try {
            PlaywrightOperationTimeout.run("закрытие контекста " + testId, cleanupTimeout(), contextToClose::close);
        } catch (RuntimeException | Error error) {
            markBroken();
            abort();
            if (error instanceof Error fatalError) throw fatalError;
            throw new IllegalStateException(
                    "Не удалось закрыть BrowserContext сессии " + testId +
                            ". Сессия признана нерабочей и будет пересоздана.", error);
        }
    }

    /** Закрывает контекст, Browser и Playwright. Вызывать после завершения работы с сессией. */
    @Override
    public void close() {
        BrowserContext contextToClose;
        // Синхронизация для предотвращения гонок при одновременном закрытии из разных потоков
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
            contextToClose = context;
            context = null;
            page = null;
        }

        try {
            PlaywrightOperationTimeout.run("закрытие сессии " + testId, cleanupTimeout(), () -> {
                if (contextToClose != null) contextToClose.close();
                if (browser != null && browser.isConnected()) browser.close();
            });
        } catch (RuntimeException error) {
            markBroken();
            log.warn("Не удалось штатно закрыть сессию {}: {}", testId, error.getMessage());
        } finally {
            closeTransport();
        }
    }

    /**
     * Аварийно разрывает транспорт Playwright без protocol-вызовов
     * {@code BrowserContext.close()} и {@code Browser.close()}.
     */
    public void abort() {
        synchronized (this) {
            if (closed) {
                return;
            }
            broken = true;
            closed = true;
            context = null;
            page = null;
        }

        log.warn("Аварийное завершение повреждённой Playwright-сессии {}", testId);
        closeTransport();
    }

    private int cleanupTimeout() {
        return TestConfigProvider.getConfig().getBrowserCleanupTimeout();
    }

    private void closeTransport() {
        synchronized (this) {
            if (transportClosed) return;
            transportClosed = true;
        }
        if (playwright == null) return;
        try {
            PlaywrightOperationTimeout.run("закрытие Driver " + testId, cleanupTimeout(), playwright::close);
        } catch (RuntimeException error) {
            log.warn("Не удалось завершить Driver сессии {}: {}", testId, error.getMessage());
        }
    }
}
