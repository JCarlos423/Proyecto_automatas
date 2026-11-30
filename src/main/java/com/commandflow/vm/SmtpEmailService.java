package com.commandflow.vm;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

/** Cliente SMTP mínimo (sin dependencias) pensado para un servidor de pruebas como Mailpit. */
public final class SmtpEmailService implements EmailService {

    private final String host;
    private final int port;

    public SmtpEmailService(String host, int port) {
        this.host = host;
        this.port = port;
    }

    @Override
    public void send(String to, String message) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 4000);
            socket.setSoTimeout(6000);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);

            expect(in, "220");
            command(out, in, "EHLO commandflow.local", "250");
            command(out, in, "MAIL FROM:<commandflow@smarthome.local>", "250");
            command(out, in, "RCPT TO:<" + to + ">", "250");
            command(out, in, "DATA", "354");

            String body = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                    .encodeToString(message.getBytes(StandardCharsets.UTF_8));
            String data = "From: CommandFlow <commandflow@smarthome.local>\r\n"
                    + "To: <" + to + ">\r\n"
                    + "Subject: Mensaje de CommandFlow SmartHome\r\n"
                    + "Date: " + DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now()) + "\r\n"
                    + "MIME-Version: 1.0\r\n"
                    + "Content-Type: text/plain; charset=UTF-8\r\n"
                    + "Content-Transfer-Encoding: base64\r\n\r\n"
                    + body + "\r\n.\r\n";
            out.write(data);
            out.flush();
            expect(in, "250");
            command(out, in, "QUIT", "221");
        }
    }

    private void command(Writer out, BufferedReader in, String cmd, String okCode) throws IOException {
        out.write(cmd + "\r\n");
        out.flush();
        expect(in, okCode);
    }

    /** Lee una respuesta SMTP (posiblemente multilínea) y verifica su código. */
    private void expect(BufferedReader in, String code) throws IOException {
        String line;
        do {
            line = in.readLine();
            if (line == null) throw new IOException("El servidor SMTP cerró la conexión inesperadamente.");
        } while (line.length() >= 4 && line.charAt(3) == '-');
        if (!line.startsWith(code)) throw new IOException("Respuesta SMTP inesperada: " + line);
    }
}
