package dev.NoCoPa.SpriteAdder;


import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.util.Base64;

final class ImageConverter {
    static String toBase64(String url, int maxBytes) throws IOException {
        return Base64.getEncoder().encodeToString(download(url, maxBytes));
    }

    static byte[] download(String url, int maxBytes) throws IOException {
        URI uri = URI.create(url);
        for (int redirect = 0; redirect < 4; redirect++) {
            check(uri);
            HttpURLConnection c = (HttpURLConnection) uri.toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(5000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "SpriteAdder/1.0.0");
            try {
                int status = c.getResponseCode();
                if (status >= 300 && status < 400 && c.getHeaderField("Location") != null) {
                    uri = uri.resolve(c.getHeaderField("Location"));
                    continue;
                }
                if (status != 200) throw new IOException("HTTP " + status);
                try (InputStream in = c.getInputStream()) {
                    byte[] data = in.readNBytes(maxBytes + 1);
                    if (data.length > maxBytes) throw new IOException("image is too large");
                    if (!isImage(data)) throw new IOException("not a PNG or JPG image");
                    return data;
                }
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    static void check(URI uri) throws IOException {
        String scheme = uri.getScheme();
        if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) || uri.getHost() == null) {
            throw new IOException("only http/https URLs are allowed");
        }
        for (InetAddress a : InetAddress.getAllByName(uri.getHost())) {
            if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                    || a.isSiteLocalAddress() || a.isMulticastAddress()
                    || (a.getAddress().length == 16 && (a.getAddress()[0] & 0xfe) == 0xfc)) {
                throw new IOException("private addresses are not allowed");
            }
        }
    }

    static boolean isImage(byte[] d) {
        boolean png = d.length > 8 && (d[0] & 255) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
        boolean jpg = d.length > 3 && (d[0] & 255) == 0xFF && (d[1] & 255) == 0xD8 && (d[2] & 255) == 0xFF;
        return png || jpg;
    }
}
