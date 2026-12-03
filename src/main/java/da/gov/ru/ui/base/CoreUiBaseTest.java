package da.gov.ru.ui.base;

import com.microsoft.playwright.options.WaitUntilState;
import io.qameta.allure.Step;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import da.gov.ru.ui.extension.PlaywrightExtension;
import da.gov.ru.ui.browser.PlaywrightSession;
import da.gov.ru.config.TestConfigProvider;
import com.microsoft.playwright.Page;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@ExtendWith(PlaywrightExtension.class)
public abstract class CoreUiBaseTest {
    private PlaywrightSession session; // хранит ссылку на сессию, чтобы потомки не думали о внедрении зависимостей
    private String baseUrl = TestConfigProvider.getConfig().getUiBaseUrl();


    @BeforeEach
    public void captureSession(PlaywrightSession session) {
        this.session = session; // JUnit передаёт объект из расширения перед каждым тестом
    }

    @AfterEach
    public void shutdown() {
        if (session != null) {
            log.info("\uD83C\uDFC1 Конец теста: {}", session.getTestId());
        }
    }

    @Step("Открыть страницу по ссылке \"{this.baseUrl}{path}\"")
    protected <T extends CoreBasePage<T>> T openPage(String path, Class<T> pageClass) {
        Page page = navigatePage(path);

        try {
            T pageInstance = pageClass.getDeclaredConstructor(Page.class).newInstance(page);
            try {
                pageInstance.checkLoaded();
            }
            catch (Exception e) {
                log.error("❌ Страница не загрузилась после навигации");
                throw new RuntimeException("❌ Страница не загрузилась после навигации", e);
            }
            log.info("✅ Страница успешно загружена");
            return pageInstance;
        } catch (Exception e) {
            throw new RuntimeException("Ошибка создания страницы: " + pageClass.getSimpleName(), e);
        }
    }

    protected Page navigatePage(String path) {
        String fullUrl = baseUrl + path;
        log.info("\uD83D\uDD13 Открытие: {}",  fullUrl);
        Page page = session.getPage();
        page.navigate(fullUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
        return page;
    }
}