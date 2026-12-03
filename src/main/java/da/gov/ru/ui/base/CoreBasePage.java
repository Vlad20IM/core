package da.gov.ru.ui.base;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.qameta.allure.Allure;
import io.qameta.allure.AllureLifecycle;
import io.qameta.allure.Step;
import lombok.extern.slf4j.Slf4j;
import da.gov.ru.ui.utils.PageInfo;

@Slf4j
public abstract class CoreBasePage<T extends CoreBasePage<T>> extends Core<T> {
    public CoreBasePage(Page page) {
        super(page);
        waitForPageToLoad();
    }

    @Step("➡\uFE0F Перейти на страницу")
    public <P extends CoreBasePage<P>> P goToPage(Class<P> pageClass) {
        try {
            PageInfo annotation = pageClass.getAnnotation(PageInfo.class);

            if (annotation == null) {
                String errorMessage = "Аннотация @PageInfo отсутствует на странице " + pageClass.getSimpleName();
                log.error("❌ {}", errorMessage);
                throw new IllegalStateException(errorMessage);
            }

            String pageName = annotation.title();

            // Создание инстанса страницы
            P pageInstance = pageClass.getDeclaredConstructor(Page.class).newInstance(page);

            // Обновление название шага в Allure
            AllureLifecycle lifecycle = Allure.getLifecycle();
            lifecycle.updateStep(step -> {
                step.setName("➡\uFE0F Перейти на страницу \"" + pageName + "\"");
            });

            // Проверка, что страница загрузилась
            try {
                pageInstance.checkLoaded();
            }
            catch (Exception e) {
                log.error("❌ Страница \"{}\" не загрузилась после перехода", pageName, e);
                throw new RuntimeException("Страница \"" + pageName + "\" не загрузилась после перехода", e);
            }
            log.info("➡\uFE0F Перешли на страницу \"{}\"", pageName);

            return pageInstance;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Failed to create page instance: " + pageClass.getSimpleName(), e);
        }
    }

    protected void waitForPageToLoad() {
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
    }

    public abstract void checkLoaded();
}
