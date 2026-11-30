package com.commandflow;

import static org.junit.jupiter.api.Assertions.*;

import com.commandflow.vm.SmtpEmailService;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Servidor SMTP falso mínimo para verificar el protocolo sin depender de Mailpit. */
class SmtpEmailServiceTest {

    @Test
    void envia_un_correo_siguiendo_el_protocolo_smtp() throws Exception {
        List<String> received = new ArrayList<>();
        try (ServerSocket server = new ServerSocket(0)) {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                    out.write("220 fake ready\r\n"); out.flush();
                    boolean data = false;
                    String line;
                    while ((line = in.readLine()) != null) {
                        received.add(line);
                        if (data) { if (line.equals(".")) { data = false; out.write("250 queued\r\n"); out.flush(); } continue; }
                        if (line.startsWith("EHLO")) out.write("250-fake\r\n250 8BITMIME\r\n");
                        else if (line.equals("DATA")) { data = true; out.write("354 go\r\n"); }
                        else if (line.equals("QUIT")) { out.write("221 bye\r\n"); out.flush(); break; }
                        else out.write("250 ok\r\n");
                        out.flush();
                    }
                } catch (IOException ignored) { }
            });
            t.start();
            new SmtpEmailService("localhost", server.getLocalPort()).send("usuario@ejemplo.com", "Hola, ¿qué tal?");
            t.join(3000);
        }
        assertTrue(received.contains("RCPT TO:<usuario@ejemplo.com>"));
        String b64 = received.stream().filter(l -> l.matches("[A-Za-z0-9+/=]{8,}")).findFirst().orElseThrow();
        assertEquals("Hola, ¿qué tal?", new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8));
    }

    @Test
    void servidorNoDisponibleLanzaIOException() {
        assertThrows(IOException.class, () -> new SmtpEmailService("localhost", 1).send("a@b.com", "x"));
    }
}
