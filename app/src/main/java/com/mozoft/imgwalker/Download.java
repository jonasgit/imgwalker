package com.mozoft.imgwalker;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** An open http(s) download. */
class Download implements Closeable {
    private static final int CONNECT_TIMEOUT = 30000; // ms
    private static final int READ_TIMEOUT = 2 * 30000; // ms
    private static final int MAX_REDIRECTS = 10;

    private final HttpURLConnection connection;

    private Download(HttpURLConnection connection) {
        this.connection = connection;
    }

    static boolean isWebUrl(URL url) {
        String protocol = url.getProtocol();
        return (protocol.equalsIgnoreCase("http") || protocol.equalsIgnoreCase("https"))
                && !url.getHost().isEmpty();
    }

    /**
     * Opens the address. HttpURLConnection does not follow redirects from http to https,
     * which is what most old links lead to, so redirects are followed here.
     */
    static Download open(String address) throws IOException {
        URL url = new URL(address);
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            if (!isWebUrl(url)) {
                throw new IOException("Not a web address: " + url);
            }
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            boolean keep = false;
            try {
                connection.setConnectTimeout(CONNECT_TIMEOUT);
                connection.setReadTimeout(READ_TIMEOUT);
                connection.setInstanceFollowRedirects(false);
                int status = connection.getResponseCode();
                if (status >= 200 && status < 300) {
                    keep = true;
                    return new Download(connection);
                }
                String location = connection.getHeaderField("Location");
                if (status < 300 || status >= 400 || location == null) {
                    throw new IOException("HTTP status " + status);
                }
                url = new URL(url, location);
            } finally {
                if (!keep) {
                    connection.disconnect();
                }
            }
        }
        throw new IOException("Too many redirects");
    }

    /** The address that was finally reached, after any redirects. */
    URL getUrl() {
        return connection.getURL();
    }

    String getContentType() {
        return connection.getContentType();
    }

    /** The content, cut off after maxBytes. */
    InputStream getStream(int maxBytes) throws IOException {
        return new FilterInputStream(connection.getInputStream()) {
            private int left = maxBytes;

            @Override
            public int read() throws IOException {
                if (left <= 0) {
                    return -1;
                }
                int b = super.read();
                if (b >= 0) {
                    left--;
                }
                return b;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                if (length == 0) {
                    return 0;
                }
                if (left <= 0) {
                    return -1;
                }
                int count = super.read(buffer, offset, Math.min(length, left));
                if (count > 0) {
                    left -= count;
                }
                return count;
            }
        };
    }

    /** All of the content. Fails if it is longer than maxBytes. */
    byte[] getBytes(int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        try (InputStream in = getStream(maxBytes + 1)) {
            int count;
            while ((count = in.read(buffer)) >= 0) {
                out.write(buffer, 0, count);
            }
        }
        if (out.size() > maxBytes) {
            throw new IOException("Too big");
        }
        return out.toByteArray();
    }

    @Override
    public void close() {
        connection.disconnect();
    }
}
