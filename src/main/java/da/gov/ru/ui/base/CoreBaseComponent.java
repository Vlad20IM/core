package da.gov.ru.ui.base;

import com.microsoft.playwright.Page;

public abstract class CoreBaseComponent<T extends CoreBaseComponent<T>> extends Core<T> {
    private final String ROOT;

    public CoreBaseComponent(Page page, String rootSelector) {
        super(page);
        this.ROOT = rootSelector;
        checkLoaded();
    }

    private void checkLoaded(){
        getElement(ROOT);
    }
}
