package da.gov.ru.ui.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Playwright;
import da.gov.ru.config.TestConfigProvider;
import com.microsoft.playwright.BrowserType.LaunchOptions;

import java.nio.file.Paths;
import java.util.List;

public enum Browsers {
    CHROMIUM {
        @Override
        public Browser createInstance(final Playwright playwright) {
            return playwright.chromium().launch(options());
        }
    },
    YANDEX {
        @Override
        public Browser createInstance(final Playwright playwright) {
            String path = BrowserDetector.getYandexPath(TestConfigProvider.getConfig().getYandexBrowserPath());

            LaunchOptions yandexOptions = options()
                    .setExecutablePath(Paths.get(path))
                    .setArgs(List.of(
                            "--start-maximized",  // Запуск в maximized режиме
                            "--remote-allow-origins=*",  // Разрешает все origins для remote debugging
                            "--disable-blink-features=AutomationControlled",  // Скрывает автоматизацию
                            "--disable-extensions",  // Отключает расширения
                            "--no-first-run",  // Пропускает первичную настройку
                            "--disable-web-security",  // Отключает web security (для тестирования)
                            "--disable-notifications",  // Блокирует уведомления
                            "--disable-features=TranslateUI",  // Отключает перевод страниц
                            "--disable-gpu-sandbox",
                            "--no-sandbox",
                            "--disable-dev-shm-usage"
                    ));
            return playwright.chromium().launch(yandexOptions);
        }
    };

    public LaunchOptions options() {
        return new LaunchOptions()
                .setHeadless(TestConfigProvider.getConfig().isHeadless())
                .setSlowMo(TestConfigProvider.getConfig().getSlowMotion());
    }

    public abstract Browser createInstance(final Playwright playwright);
}
