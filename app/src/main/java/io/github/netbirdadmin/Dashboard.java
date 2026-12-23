package io.github.netbirdadmin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

final class Dashboard {
    private static final Pattern PAGE = Pattern.compile(
        "/(?:(?:oauth2|nb-auth|nb-silent-auth|peers?|groups?|networks?|network-routes|access-control|activity|agent-network"
        + "|control-center|customers|dns|error|events|exit-nodes|install|integrations|invite|msp|plans"
        + "|posture-checks|reverse-proxy|settings|setup|setup-keys|team|tenants)(?:/.*)?)?");

    private static String origin(URI uri) {
        String host = uri.getHost();
        int port = uri.getPort();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                || port == 0 || port > 65535 || uri.getRawAuthority().endsWith(":") || host.contains("%"))
            throw new IllegalArgumentException();
        return "https://" + host.toLowerCase(Locale.ROOT) + (port == -1 || port == 443 ? "" : ":" + port);
    }

    static String parse(String input) {
        String value = input.trim();
        URI uri = URI.create(value.contains("://") ? value : "https://" + value);
        if (uri.getRawQuery() != null || uri.getRawFragment() != null || !uri.getRawPath().matches("/?"))
            throw new IllegalArgumentException();
        return origin(uri);
    }

    static boolean allows(String server, String url, boolean document) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            if (!origin(uri).equals(server)) return false;
            if (!document) return true;
            String path = uri.getPath();
            if (path.isEmpty()) return true;
            if (path.contains("\\") || path.contains("//") || path.contains("%")) return false;
            for (String part : path.split("/")) if (part.equals(".") || part.equals("..")) return false;
            return PAGE.matcher(path).matches();
        } catch (IllegalArgumentException ex) { return false; }
    }

    // Inspect only the public landing page. Never forward cookies or follow redirects.
    static boolean verify(String server) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) URI.create(server + "/").toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(7000);
        connection.setReadTimeout(7000);
        connection.setRequestProperty("Accept", "text/html");
        try {
            if (connection.getResponseCode() != 200 || connection.getContentType() == null ||
                    !connection.getContentType().toLowerCase(Locale.ROOT).startsWith("text/html")) return false;
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                while (out.size() < 131072) {
                    int count = input.read(buffer);
                    if (count < 0) break;
                    out.write(buffer, 0, count);
                    String html = new String(out.toByteArray(), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                    if (html.contains("<title>netbird dashboard</title>") && html.contains("/_next/static/")
                            && (html.contains("netbird combines a configuration-free") || html.contains("fill-netbird"))) return true;
                }
                return false;
            }
        } finally { connection.disconnect(); }
    }
}
