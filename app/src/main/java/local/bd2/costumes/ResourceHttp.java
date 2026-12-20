package local.bd2.costumes;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class ResourceHttp {
    private static final String MANIFEST = "https://raw.githubusercontent.com/"
            + UpdateCheck.REPOSITORY + "/main/resources/manifest.json";

    static String manifest() throws IOException {
        return ResourceStore.text(connect(new URL(MANIFEST), false), ResourceManifest.LIMIT);
    }

    static InputStream download(ResourceManifest.Item item) throws IOException {
        return connect(new URL(UpdateCheck.PROJECT + "/releases/download/resources-"
                + item.source + "/" + item.sha + ".bin"), true);
    }

    static boolean allowed(URL url, boolean asset) {
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null
                || (url.getPort() != -1 && url.getPort() != 443)) return false;
        String host = url.getHost();
        if (!asset) return "raw.githubusercontent.com".equalsIgnoreCase(host);
        return "github.com".equalsIgnoreCase(host) || "release-assets.githubusercontent.com".equalsIgnoreCase(host)
                || "objects.githubusercontent.com".equalsIgnoreCase(host);
    }

    private static InputStream connect(URL url, boolean asset) throws IOException {
        for (int hop = 0; hop <= 4; hop++) {
            if (!allowed(url, asset)) throw new SecurityException("Unexpected resource host");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(asset ? 20000 : 8000);
            connection.setRequestProperty("Accept-Encoding", "identity");
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            boolean opened = false;
            try {
                int status = connection.getResponseCode();
                if (status == 200) {
                    InputStream stream = connection.getInputStream();
                    opened = true;
                    return new FilterInputStream(stream) {
                        @Override public void close() throws IOException {
                            try { super.close(); } finally { connection.disconnect(); }
                        }
                    };
                }
                String next = connection.getHeaderField("Location");
                if (status < 300 || status >= 400 || next == null) throw new IOException("HTTP " + status);
                url = new URL(url, next);
            } finally {
                if (!opened) connection.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }
}
