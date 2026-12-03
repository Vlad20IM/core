package da.gov.ru.ui.utils;

import com.microsoft.playwright.Page;
import io.qameta.allure.Allure;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;

@Slf4j
public class ScreenshotUtils {
    /**
     * Делает скриншот страницы и возвращает массив байтов
     */
    public static byte[] takeScreenshot(Page page) {
        if (page == null) {
            log.warn("\uD83D\uDD04 Попытка создать скриншот при null Page");
            throw new IllegalArgumentException("Page не может быть null");
        }

        try {
            log.debug("\uD83D\uDD04 Создание скриншота страницы");
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions()
                    .setFullPage(true) // скриншот всей страницы, включая прокрутку
                    .setPath(null)); // не сохраняем в файл, только получаем байты

            log.debug("✅ Скриншот успешно создан, размер: {} байт", screenshot.length);
            return screenshot;
        } catch (Exception e) {
            log.error("❌ Ошибка при создании скриншота", e);
            throw new RuntimeException("Не удалось создать скриншот: " + e.getMessage(), e);
        }
    }

    /**
     * Делает скриншот и прикрепляет его к Allure отчету
     *
     * @param screenshot byte[] скриншота
     * @param attachmentName имя вложения в Allure отчете
     */
    public static void attachScreenshotToAllure(byte[] screenshot, String attachmentName) {
        if (screenshot == null) {
            log.warn("⚠️ Попытка прикрепить пустой скриншот к Allure отчету");
            return;
        }
        try {
            Allure.addAttachment(
                    attachmentName != null ? attachmentName : "Screenshot",
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png"
            );
            log.debug("✅ Скриншот прикреплен к Allure отчету: {}", attachmentName);
        } catch (Exception e) {
            log.error("❌ Не удалось прикрепить скриншот к Allure отчету", e);
            // Не пробрасываем исключение, чтобы не сломать тест
        }
    }
}