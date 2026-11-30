package com.commandflow.web;

import com.commandflow.CommandFlowEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/** API REST + archivos estáticos con el servidor HTTP incluido en el JDK. */
public final class WebServer {

    private static final int MAX_BODY = 64 * 1024;
    private final HttpServer server;

    public WebServer(int port, CommandFlowEngine engine) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(4));

        server.createContext("/", ex -> {
            if (!ex.getRequestURI().getPath().equals("/")) { send(ex, 404, "text/plain; charset=utf-8", "No encontrado"); return; }
            try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
                send(ex, 200, "text/html; charset=utf-8", new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        });
        server.createContext("/api/devices", ex -> {
            if (!method(ex, "GET")) return;
            sendJson(ex, 200, Json.write(engine.devices()));
        });
        server.createContext("/api/history", ex -> {
            if (!method(ex, "GET")) return;
            sendJson(ex, 200, Json.write(engine.history()));
        });
        server.createContext("/api/execute", ex -> {
            if (!method(ex, "POST")) return;
            String query = ex.getRequestURI().getQuery();
            boolean optimize = query == null || !query.contains("optimize=false");
            String body = readBody(ex);
            if (body == null) { sendJson(ex, 413, "{\"error\":\"Cuerpo demasiado grande\"}"); return; }
            sendJson(ex, 200, Json.write(engine.process(body, optimize)));
        });
        server.createContext("/api/reset", ex -> {
            if (!method(ex, "POST")) return;
            engine.reset();
            sendJson(ex, 200, Json.write(engine.devices()));
        });
    }

    public void start() { server.start(); }

    private static boolean method(HttpExchange ex, String expected) throws IOException {
        if (ex.getRequestMethod().equals(expected)) return true;
        sendJson(ex, 405, "{\"error\":\"Método no permitido\"}");
        return false;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        byte[] data = ex.getRequestBody().readNBytes(MAX_BODY + 1);
        return data.length > MAX_BODY ? null : new String(data, StandardCharsets.UTF_8);
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        send(ex, status, "application/json; charset=utf-8", json);
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (var os = ex.getResponseBody()) { os.write(bytes); }
    }
}
