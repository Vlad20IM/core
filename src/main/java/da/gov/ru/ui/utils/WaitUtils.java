package da.gov.ru.ui.utils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.WaitForSelectorState;
import da.gov.ru.config.TestConfigProvider;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.awaitility.Awaitility.await;

@Slf4j
public class WaitUtils {
    public static int getTimeout() {
        return TestConfigProvider.getConfig().getTimeout();
    }

    public static int getInterval() {
        return TestConfigProvider.getConfig().getInterval();
    }

    public static void waitForElementVisible(Locator locator) {
        locator.waitFor(new Locator.WaitForOptions()
                .setTimeout(getTimeout())
                .setState(WaitForSelectorState.VISIBLE));
    }

    public static void waitForElementHidden(Locator locator) {
        locator.waitFor(new Locator.WaitForOptions()
                .setTimeout(getTimeout())
                .setState(WaitForSelectorState.HIDDEN));
    }

    /**
     * Проверяет условие в текущем потоке, сохраняя доступ к его ThreadLocal.
     * Само условие должно иметь ограниченное время выполнения: polling не может
     * принудительно остановить бесконечный вызов в текущем потоке.
     *
     * @param condition проверка состояния
     * @param timeout максимальное время polling между завершёнными проверками
     * @param errorMessage сообщение при неуспехе
     */
    public static void waitForCondition(Supplier<Boolean> condition, Duration timeout, String errorMessage) {
        log.debug("⏳ Ожидание условия: {} (таймаут: {} мс)", errorMessage, timeout.toMillis());
        try {
            await()
                    .pollInSameThread()
                    .atMost(timeout.toMillis(), TimeUnit.MILLISECONDS)
                    .pollInterval(getInterval(), TimeUnit.MILLISECONDS)
                    .until(condition::get);
            log.debug("✅ Условие выполнено: {}", errorMessage);
        } catch (Exception e) {
            log.error("⏳ Таймаут ожидания условия: {}", errorMessage);
            throw new RuntimeException(errorMessage, e);
        }
    }
}
