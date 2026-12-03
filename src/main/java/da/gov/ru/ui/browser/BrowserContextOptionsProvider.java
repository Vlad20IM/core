package da.gov.ru.ui.browser;

import com.microsoft.playwright.Browser;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Расширение проекта-потребителя для настройки единственного контекста теста.
 *
 * <p>Метод вызывается в worker-потоке непосредственно перед созданием
 * {@code BrowserContext}. Реализация может подготовить общий storage state под
 * своей короткой блокировкой, но не должна сама создавать или заменять контекст.</p>
 */
@FunctionalInterface
public interface BrowserContextOptionsProvider {

    /**
     * Подготавливает настройки контекста в worker-потоке перед его созданием.
     * Незаданные настройки дополняются значениями qa-core. Реализация не должна
     * создавать BrowserContext самостоятельно или разделять изменяемые настройки
     * между параллельными вызовами.
     *
     * @param context контекст JUnit текущего теста
     * @return настройки нового BrowserContext; не {@code null}
     * @throws IllegalStateException если подготовить настройки невозможно;
     *         исключение завершает подготовку текущего теста
     */
    Browser.NewContextOptions provideContextOptions(ExtensionContext context);
}
