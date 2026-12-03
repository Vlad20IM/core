package da.gov.ru.ui.extension;

import da.gov.ru.ui.browser.BrowserContextOptionsProvider;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Регистрирует provider настроек {@code BrowserContext} для класса или метода теста.
 */
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface UseBrowserContextOptions {
    Class<? extends BrowserContextOptionsProvider> value();
}
