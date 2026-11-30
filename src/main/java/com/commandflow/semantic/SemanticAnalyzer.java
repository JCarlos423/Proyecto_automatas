package com.commandflow.semantic;

import com.commandflow.CommandFlowException;
import com.commandflow.CommandFlowException.Phase;
import com.commandflow.parser.Ast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Análisis semántico: existencia de dispositivos, compatibilidad operación/tipo,
 * comprobación de tipos en condiciones y estructura del correo.
 * Las "acciones semánticas" producen la representación estructurada de cada instrucción.
 */
public final class SemanticAnalyzer {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final SymbolTable table;

    public SemanticAnalyzer(SymbolTable table) { this.table = table; }

    public List<Map<String, Object>> analyze(Ast.Program program) {
        List<Map<String, Object>> actions = new ArrayList<>();
        for (Ast.Stmt s : program.statements()) actions.add(check(s));
        return actions;
    }

    private Map<String, Object> check(Ast.Stmt s) {
        Map<String, Object> a = new LinkedHashMap<>();
        switch (s) {
            case Ast.DeviceCommand c -> {
                Device d = requireDevice(c.device(), c.line());
                requireOperation(d, c.operation(), c.line());
                if (c.operation().equals("CONSULTAR")) {
                    a.put("tipo", "CONSULTA");
                } else {
                    a.put("tipo", "CONTROL_DISPOSITIVO");
                    a.put("operacion", c.operation());
                }
                a.put("dispositivo", c.device());
            }
            case Ast.SetValue v -> {
                Device d = requireDevice(v.device(), v.line());
                requireOperation(d, "AJUSTAR", v.line());
                a.put("tipo", "AJUSTE_SENSOR");
                a.put("dispositivo", v.device());
                a.put("valor", Ast.format(v.value()));
            }
            case Ast.ListDevices l -> a.put("tipo", "LISTADO");
            case Ast.Notify n -> {
                if (n.message().isBlank()) throw sem(n.line(), "El mensaje de la notificación no puede estar vacío.");
                a.put("tipo", "NOTIFICACION");
                a.put("mensaje", n.message());
            }
            case Ast.SendEmail e -> {
                if (!EMAIL.matcher(e.to()).matches()) {
                    throw sem(e.line(), "Estructura de correo inválida: '" + e.to() + "'.");
                }
                if (e.message().isBlank()) throw sem(e.line(), "El mensaje del correo no puede estar vacío.");
                a.put("tipo", "CORREO");
                a.put("destinatario", e.to());
                a.put("mensaje", e.message());
            }
            case Ast.If i -> {
                checkCondition(i.condition(), i.line());
                a.put("tipo", "CONDICIONAL");
                a.put("condicion", i.condition().toString());
                a.put("accion", check(i.action()));
            }
        }
        return a;
    }

    private void checkCondition(Ast.Condition c, int line) {
        Device d = requireDevice(c.device(), line);
        boolean numericOperator = !(c.operator().equals("==") || c.operator().equals("!="));
        if (c.state() != null) {                                   // comparación contra un estado
            if (d.type().isNumeric()) {
                throw sem(line, "'" + d.id() + "' es un sensor numérico; compáralo con un número, no con " + c.state() + ".");
            }
            if (!d.type().states().contains(c.state())) {
                throw sem(line, "El estado " + c.state() + " no es válido para " + d.id() + " (" + d.type()
                        + "). Estados válidos: " + String.join(", ", d.type().states()) + ".");
            }
            if (numericOperator) {
                throw sem(line, "Los estados solo se pueden comparar con == o !=.");
            }
        } else if (!d.type().isNumeric()) {                        // comparación numérica
            throw sem(line, "'" + d.id() + "' (" + d.type() + ") no tiene valor numérico; compáralo con un estado.");
        }
    }

    private Device requireDevice(String id, int line) {
        Device d = table.lookup(id);
        if (d == null) throw sem(line, "El dispositivo '" + id + "' no existe.");
        return d;
    }

    private void requireOperation(Device d, String op, int line) {
        if (!d.type().allows(op)) {
            throw sem(line, "'" + d.id() + "' es de tipo " + d.type() + " y no admite " + op
                    + ". Operaciones permitidas: " + String.join(", ", d.type().operations()) + ".");
        }
    }

    private static CommandFlowException sem(int line, String msg) {
        return new CommandFlowException(Phase.SEMANTICO, line, msg);
    }
}
