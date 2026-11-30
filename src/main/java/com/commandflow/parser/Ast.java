package com.commandflow.parser;

import java.util.List;

/** Árbol sintáctico abstracto (AST) del lenguaje de CommandFlow. */
public final class Ast {
    private Ast() {}

    public sealed interface Stmt permits DeviceCommand, ListDevices, Notify, SendEmail, SetValue, If {
        int line();
    }

    public record Program(List<Stmt> statements) {}

    /** ENCENDER | APAGAR | ACTIVAR | DESACTIVAR | CONSULTAR | ABRIR | CERRAR + dispositivo. */
    public record DeviceCommand(String operation, String device, int line) implements Stmt {}

    public record ListDevices(int line) implements Stmt {}

    public record Notify(String message, int line) implements Stmt {}

    public record SendEmail(String to, String message, int line) implements Stmt {}

    /** AJUSTAR sensor A número. */
    public record SetValue(String device, double value, int line) implements Stmt {}

    /** Comparación: dispositivo (operador) estado | número. Exactamente uno de state/number es no nulo. */
    public record Condition(String device, String operator, String state, Double number) {
        public String operandText() { return state != null ? state : format(number); }
        @Override public String toString() { return device + " " + operator + " " + operandText(); }
    }

    public record If(Condition condition, Stmt action, int line) implements Stmt {}

    public static String format(double v) {
        return v == Math.rint(v) && !Double.isInfinite(v) ? Long.toString((long) v) : Double.toString(v);
    }

    // ---------- Representación textual del árbol ----------

    public static String render(Program program) {
        StringBuilder sb = new StringBuilder("PROGRAMA\n");
        for (Stmt s : program.statements()) render(s, 1, sb);
        return sb.toString().stripTrailing();
    }

    private static void line(StringBuilder sb, int depth, String text) {
        sb.append("  ".repeat(depth)).append(text).append('\n');
    }

    private static void render(Stmt s, int d, StringBuilder sb) {
        switch (s) {
            case DeviceCommand c -> { line(sb, d, c.operation()); line(sb, d + 1, c.device()); }
            case ListDevices l -> line(sb, d, "LISTAR");
            case Notify n -> { line(sb, d, "NOTIFICAR"); line(sb, d + 1, "\"" + n.message() + "\""); }
            case SendEmail e -> {
                line(sb, d, "ENVIAR_CORREO");
                line(sb, d + 1, "destinatario: \"" + e.to() + "\"");
                line(sb, d + 1, "mensaje: \"" + e.message() + "\"");
            }
            case SetValue v -> { line(sb, d, "AJUSTAR"); line(sb, d + 1, v.device()); line(sb, d + 1, format(v.value())); }
            case If i -> {
                line(sb, d, "SI");
                line(sb, d + 1, "CONDICIÓN");
                line(sb, d + 2, i.condition().operator());
                line(sb, d + 3, i.condition().device());
                line(sb, d + 3, i.condition().operandText());
                line(sb, d + 1, "ACCIÓN");
                render(i.action(), d + 2, sb);
            }
        }
    }
}
