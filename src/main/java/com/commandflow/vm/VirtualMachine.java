package com.commandflow.vm;

import com.commandflow.ir.IrInstruction;
import com.commandflow.ir.OpCode;
import com.commandflow.semantic.Device;
import com.commandflow.semantic.SymbolTable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Máquina virtual: ejecuta el código intermedio contra los dispositivos simulados.
 * Para SET_STATE: identifica la operación, obtiene el dispositivo, valida el estado solicitado,
 * actualiza el estado, guarda el resultado y notifica a la interfaz (mensajes + persistencia).
 */
public final class VirtualMachine {

        private static final String NOTIFY_TO = "notificaciones@smarthome.local";
    private final SymbolTable table;
    private final EmailService email;
    private final DeviceRepository repo;

    public VirtualMachine(SymbolTable table, EmailService email, DeviceRepository repo) {
        this.table = table;
        this.email = email;
        this.repo = repo;
    }

    public ExecutionResult run(List<IrInstruction> code) {
        List<String> out = new ArrayList<>();
        Set<Device> changed = new LinkedHashSet<>();
        Map<String, Integer> labels = new HashMap<>();
        for (int i = 0; i < code.size(); i++) {
            if (code.get(i).op() == OpCode.LABEL) labels.put(code.get(i).a(), i);
        }

        String acc = null;          // acumulador: último estado leído
        boolean flag = false;       // resultado de la última comparación
        String error = null;
        int pc = 0, steps = 0;

        try {
            loop:
            while (pc < code.size()) {
                if (++steps > 10_000) throw new IllegalStateException("Se superó el límite de pasos de ejecución.");
                IrInstruction ins = code.get(pc++);
                switch (ins.op()) {
                    case GET_STATE -> {
                        Device d = device(ins.a());
                        acc = d.state();
                        if ("REPORT".equals(ins.b())) out.add(d.id() + " está " + describe(d) + ".");
                    }
                    case SET_STATE -> {
                        Device d = device(ins.a());
                        validate(d, ins.b());
                        if (sameValue(d, ins.b())) {
                            out.add("Aviso: " + d.id() + (d.type().isNumeric() ? " ya tiene el valor " : " ya está ")
                                    + describe(d) + "; no se realizó ningún cambio.");
                        } else {
                            d.setState(ins.b());
                            changed.add(d);
                            out.add(d.id() + " ahora está " + describe(d) + ".");
                        }
                    }
                    case COMPARE -> flag = compare(acc, ins.a(), ins.b());
                    case JUMP_IF_FALSE -> { if (!flag) pc = labels.get(ins.a()); }
                    case LABEL -> { }
                    case NOTIFY -> {
                        repo.logEvent("NOTIFICACION", ins.a(), true);
                        out.add("Notificación registrada: " + ins.a());
                        try {
                            email.send(NOTIFY_TO, ins.a());
                            out.add("Notificación enviada a Mailpit (" + NOTIFY_TO + ").");
                        } catch (IOException e) {
                            out.add("Aviso: no se pudo enviar la notificación a Mailpit (" + e.getMessage() + ").");
                        }
                    }
                    case SEND_EMAIL -> {
                        try {
                            email.send(ins.a(), ins.b());
                        } catch (IOException e) {
                            throw new IllegalStateException("No se pudo enviar el correo a " + ins.a() + ": " + e.getMessage(), e);
                        }
                        repo.logEvent("CORREO", "Para " + ins.a() + ": " + ins.b(), true);
                        out.add("Correo enviado a " + ins.a() + " (visible en el servidor SMTP de pruebas).");
                    }
                    case LIST_DEVICES -> {
                        for (Device d : table.all()) {
                            out.add(String.format("%-18s %-11s %s", d.id(), d.type(), describe(d)));
                        }
                    }
                    case HALT -> { break loop; }
                }
            }
        } catch (RuntimeException e) {
            error = e.getMessage();
        } finally {
            changed.forEach(repo::saveDevice);
        }
        return new ExecutionResult(out, error);
    }

    private Device device(String id) {
        Device d = table.lookup(id);
        if (d == null) throw new IllegalStateException("Dispositivo desconocido en tiempo de ejecución: " + id);
        return d;
    }

    private void validate(Device d, String value) {
        if (d.type().isNumeric()) {
            try { Double.parseDouble(value); }
            catch (NumberFormatException e) { throw new IllegalStateException("Valor numérico inválido para " + d.id() + ": " + value); }
        } else if (!d.type().states().contains(value)) {
            throw new IllegalStateException("Estado inválido para " + d.id() + ": " + value);
        }
    }

        /** ¿El dispositivo ya está en el valor solicitado? (compara numéricamente en los sensores) */
    private static boolean sameValue(Device d, String value) {
        if (d.type().isNumeric()) return Double.parseDouble(d.state()) == Double.parseDouble(value);
        return d.state().equals(value);
    }

    private static String describe(Device d) {
        return d.type().isNumeric() ? d.state() + " °C" : d.state();
    }

    private static boolean compare(String left, String op, String right) {
        try {
            double l = Double.parseDouble(left), r = Double.parseDouble(right);
            return switch (op) {
                case "==" -> l == r; case "!=" -> l != r; case ">" -> l > r;
                case "<" -> l < r; case ">=" -> l >= r; case "<=" -> l <= r;
                default -> throw new IllegalStateException("Operador desconocido: " + op);
            };
        } catch (NumberFormatException notNumeric) {
            return switch (op) {
                case "==" -> left.equals(right);
                case "!=" -> !left.equals(right);
                default -> throw new IllegalStateException("Operador " + op + " no aplicable a estados.");
            };
        }
    }
}
