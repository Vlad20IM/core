package da.gov.ru.config;

import org.aeonbits.owner.Accessible;
import org.aeonbits.owner.Config;

import static org.aeonbits.owner.Config.DefaultValue;
import static org.aeonbits.owner.Config.DisableFeature;
import static org.aeonbits.owner.Config.DisableableFeature.VARIABLE_EXPANSION;
import static org.aeonbits.owner.Config.Key;

/**
 * OWNER-маппинг стандартных ключей {@link TestConfig}.
 * <p>
 * Используется только внутри {@link PropertiesTestConfig}: OWNER отвечает за
 * преобразование типов, имена ключей и значения по умолчанию. Подстановка
 * переменных отключена, чтобы сохранить прежнее поведение конфигурации.
 * </p>
 */
@DisableFeature(VARIABLE_EXPANSION)
interface OwnerTestConfig extends Config, Accessible {

    @Key("ui.base.url")
    @DefaultValue("")
    String getUiBaseUrl();

    @Key("api.base.url")
    @DefaultValue("")
    String getApiBaseUrl();

    @Key("browser")
    @DefaultValue("chromium")
    String getBrowser();

    @Key("screenshot.enabled")
    @DefaultValue("true")
    boolean isScreenshotEnabled();

    @Key("headless")
    @DefaultValue("true")
    boolean isHeadless();

    @Key("timeout")
    @DefaultValue("30000")
    int getTimeout();

    @Key("interval")
    @DefaultValue("500")
    int getInterval();

    @Key("browser.context.creation.timeout")
    @DefaultValue("60000")
    int getBrowserContextCreationTimeout();

    @Key("browser.cleanup.timeout")
    @DefaultValue("10000")
    int getBrowserCleanupTimeout();

    @Key("slow.motion")
    @DefaultValue("0.0")
    double getSlowMotion();

    @Key("viewport.width")
    @DefaultValue("1920")
    int getViewportWidth();

    @Key("viewport.height")
    @DefaultValue("1080")
    int getViewportHeight();

    @Key("viewport.fullscreen")
    @DefaultValue("false")
    boolean isViewportFullscreen();

    @Key("yandex.browser.path")
    @DefaultValue("")
    String getYandexBrowserPath();
}
