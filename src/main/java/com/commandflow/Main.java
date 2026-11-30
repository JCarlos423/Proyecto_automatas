package com.commandflow;

import com.commandflow.semantic.SymbolTable;
import com.commandflow.vm.DeviceRepository;
import com.commandflow.vm.InMemoryRepository;
import com.commandflow.vm.JdbcRepository;
import com.commandflow.vm.SmtpEmailService;
import com.commandflow.web.WebServer;

/** Punto de entrada. Configuración por variables de entorno (ver README). */
public final class Main {

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(env("PORT", "8080"));
        String smtpHost = env("SMTP_HOST", "localhost");
        int smtpPort = Integer.parseInt(env("SMTP_PORT", "1025"));

        DeviceRepository repo = connectDatabase();
        CommandFlowEngine engine = new CommandFlowEngine(SymbolTable.smartHome(), new SmtpEmailService(smtpHost, smtpPort), repo);

        new WebServer(port, engine).start();
        System.out.println("CommandFlow SmartHome en http://localhost:" + port);
        System.out.println("  Persistencia : " + engine.storage());
        System.out.println("  SMTP de pruebas: " + smtpHost + ":" + smtpPort);
    }

    private static DeviceRepository connectDatabase() throws InterruptedException {
        String url = System.getenv("DB_URL");
        if (url == null || url.isBlank()) {
            System.err.println("DB_URL no configurada: usando almacenamiento en memoria.");
            return new InMemoryRepository();
        }
        String user = env("DB_USER", "commandflow"), pass = env("DB_PASSWORD", "commandflow");
        for (int attempt = 1; attempt <= 15; attempt++) {            // PostgreSQL puede tardar en arrancar
            try {
                return new JdbcRepository(url, user, pass);
            } catch (Exception e) {
                System.err.println("Esperando a PostgreSQL (" + attempt + "/15): " + e.getMessage());
                Thread.sleep(2000);
            }
        }
        System.err.println("No fue posible conectar con PostgreSQL: usando almacenamiento en memoria.");
        return new InMemoryRepository();
    }

    private static String env(String key, String fallback) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? fallback : v;
    }
}
