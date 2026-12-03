package da.gov.ru.ui.browser;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Ограничивает прерываемую операцию без переноса Playwright в другой поток. */
@Slf4j
final class PlaywrightOperationTimeout {
    private static final ScheduledThreadPoolExecutor WATCHDOG = createWatchdog();

    private PlaywrightOperationTimeout() {}

    static <T> T call(String operation, long timeoutMillis, Supplier<T> action) {
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Таймаут операции Playwright должен быть больше нуля");
        }
        Guard guard = new Guard(Thread.currentThread());
        ScheduledFuture<?> timeoutTask = WATCHDOG.schedule(() -> {
            if (guard.timeout()) {
                log.error("Операция Playwright '{}' превысила {} мс", operation, timeoutMillis);
            }
        }, timeoutMillis, TimeUnit.MILLISECONDS);
        try {
            T result = action.get();
            if (!guard.complete()) {
                throw new TimedOutException(operation, timeoutMillis, null);
            }
            return result;
        } catch (RuntimeException | Error error) {
            boolean timedOut = guard.finish();
            if (timedOut && !(error instanceof Error)) {
                throw new TimedOutException(operation, timeoutMillis, error);
            }
            throw error;
        } finally {
            guard.finish();
            timeoutTask.cancel(false);
        }
    }

    static void run(String operation, long timeoutMillis, Runnable action) {
        call(operation, timeoutMillis, () -> {
            action.run();
            return null;
        });
    }

    private static ScheduledThreadPoolExecutor createWatchdog() {
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, action -> {
            Thread thread = new Thread(action, "playwright-operation-watchdog");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    static final class TimedOutException extends RuntimeException {
        private TimedOutException(String operation, long timeoutMillis, Throwable cause) {
            super("Операция Playwright '" + operation + "' не завершилась за " + timeoutMillis + " мс", cause);
        }
    }

    private static final class Guard {
        private final Thread owner;
        private boolean completed;
        private boolean timedOut;

        private Guard(Thread owner) {
            this.owner = owner;
        }

        synchronized boolean timeout() {
            if (completed) return false;
            timedOut = true;
            // Под тем же монитором, что и finish: поздний interrupt невозможен.
            owner.interrupt();
            return true;
        }

        synchronized boolean complete() {
            completed = true;
            return !timedOut;
        }

        synchronized boolean finish() {
            completed = true;
            boolean result = timedOut;
            timedOut = false;
            if (result) Thread.interrupted();
            return result;
        }
    }
}
