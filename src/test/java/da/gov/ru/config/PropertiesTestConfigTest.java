package da.gov.ru.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropertiesTestConfigTest {

    private static final List<String> SYSTEM_KEYS = List.of(
            "test.config.file", "STAND", "test.config.profile",
            "ui.base.url", "api.base.url", "browser", "headless", "timeout", "interval",
            "slow.motion", "viewport.width", "viewport.height", "viewport.fullscreen",
            "screenshot.enabled", "browser.context.creation.timeout", "browser.cleanup.timeout",
            "yandex.browser.path", "custom.key");

    @BeforeEach
    void useTestConfigFile() {
        System.setProperty("test.config.file", "config.properties");
    }

    @AfterEach
    void clearSystemProperties() {
        SYSTEM_KEYS.forEach(System::clearProperty);
    }

    @Test
    void readsFileAndConvertsTypes() {
        TestConfig config = new PropertiesTestConfig();

        assertThat(config.getUiBaseUrl()).isEqualTo("https://example.com");
        assertThat(config.getBrowser()).isEqualTo("firefox");
        assertThat(config.isHeadless()).isFalse();
        assertThat(config.getTimeout()).isEqualTo(1234);
        assertThat(config.getSlowMotion()).isEqualTo(12.5);
        assertThat(config.getViewportWidth()).isEqualTo(800);
        assertThat(config.getViewportHeight()).isEqualTo(1080);
        assertThat(config.getBrowserContextCreationTimeout()).isEqualTo(60000);
    }

    @Test
    void systemPropertiesOverrideFile() {
        System.setProperty("browser", "webkit");
        System.setProperty("timeout", "99");

        TestConfig config = new PropertiesTestConfig();

        assertThat(config.getBrowser()).isEqualTo("webkit");
        assertThat(config.getTimeout()).isEqualTo(99);
    }

    @Test
    void usesDefaultsWhenFileIsMissing() {
        System.setProperty("test.config.file", "missing-config.properties");

        TestConfig config = new PropertiesTestConfig();

        assertThat(config.getBrowser()).isEqualTo("chromium");
        assertThat(config.isHeadless()).isTrue();
        assertThat(config.getTimeout()).isEqualTo(30000);
        assertThat(config.getViewportWidth()).isEqualTo(1920);
    }

    @Test
    void keepsCustomPropertyExtensionPoint() {
        PropertiesTestConfig config = new PropertiesTestConfig();

        assertThat(config.getProperty("custom.key", "fallback")).isEqualTo("from-file");
        assertThat(config.getProperty("absent.key", "fallback")).isEqualTo("fallback");
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        System.setProperty("browser.cleanup.timeout", "0");

        assertThatThrownBy(PropertiesTestConfig::new)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("browser.cleanup.timeout");
    }
}
