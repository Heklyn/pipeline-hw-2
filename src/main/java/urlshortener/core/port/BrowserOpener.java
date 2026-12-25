package urlshortener.core.port;

import java.io.IOException;

public interface BrowserOpener {

    void open(String url) throws IOException;
}
