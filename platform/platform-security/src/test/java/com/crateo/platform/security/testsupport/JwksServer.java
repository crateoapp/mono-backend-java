package com.crateo.platform.security.testsupport;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Stands in for AuthModule's JWKS endpoint: serves a fixed JWKS on a free local port, using the JDK's built-in HTTP
 * server.
 */
public final class JwksServer implements AutoCloseable {

    private static final String PATH = "/keys";
    private static final String URI_FORMAT = "http://%s:%d%s";
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String JSON = "application/json";
    private static final int ANY_PORT = 0;
    private static final int DEFAULT_BACKLOG = 0;
    private static final int OK = 200;
    private static final int STOP_DELAY_SECONDS = 0;

    private final HttpServer server;

    /**
     * Starts serving {@code jwks}.
     *
     * @param jwks the JWKS JSON
     */
    public JwksServer(String jwks) {
        byte[] body = jwks.getBytes(StandardCharsets.UTF_8);
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), ANY_PORT),
                    DEFAULT_BACKLOG);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext(PATH, exchange -> respond(exchange, body));
        server.start();
    }

    /**
     * Returns the URL of the JWKS.
     *
     * @return the URL
     */
    public URI uri() {
        InetSocketAddress address = server.getAddress();
        return URI.create(String.format(URI_FORMAT, address.getHostString(), address.getPort(), PATH));
    }

    /**
     * Stops the server.
     */
    @Override
    public void close() {
        server.stop(STOP_DELAY_SECONDS);
    }

    /**
     * Answers one request with the JWKS.
     *
     * @param exchange the request
     * @param body     the JWKS bytes
     * @throws IOException when the response can't be written
     */
    private static void respond(HttpExchange exchange, byte[] body) throws IOException {
        exchange.getResponseHeaders().add(CONTENT_TYPE, JSON);
        exchange.sendResponseHeaders(OK, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
