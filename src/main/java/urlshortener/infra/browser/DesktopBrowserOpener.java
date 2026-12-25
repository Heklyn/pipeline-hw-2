package urlshortener.infra.browser;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import urlshortener.core.port.BrowserOpener;

public class DesktopBrowserOpener implements BrowserOpener {

    @Override
    public void open(String url) throws IOException {
        if (!Desktop.isDesktopSupported()) {
            throw new IOException("Открытие браузера не поддерживается");
        }

        Desktop desktop = Desktop.getDesktop();

        if (!desktop.isSupported(Desktop.Action.BROWSE)) {
            throw new IOException("Открытие URL не поддерживается");
        }

        desktop.browse(URI.create(url));
    }
}
