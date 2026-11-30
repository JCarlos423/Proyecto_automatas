package com.commandflow.semantic;

import java.util.List;

/** Tipos de dispositivo con sus operaciones permitidas y estados válidos. */
public enum DeviceType {
    LED(List.of("ENCENDER", "APAGAR", "CONSULTAR"), List.of("ENCENDIDO", "APAGADO")),
    VENTILADOR(List.of("ENCENDER", "APAGAR", "CONSULTAR"), List.of("ENCENDIDO", "APAGADO")),
    ALARMA(List.of("ACTIVAR", "DESACTIVAR", "CONSULTAR"), List.of("ACTIVADA", "DESACTIVADA")),
    PUERTA(List.of("ABRIR", "CERRAR", "CONSULTAR"), List.of("ABIERTA", "CERRADA")),
    SENSOR(List.of("AJUSTAR", "CONSULTAR"), List.of());   // estados numéricos

    private final List<String> operations;
    private final List<String> states;

    DeviceType(List<String> operations, List<String> states) {
        this.operations = operations;
        this.states = states;
    }

    public List<String> operations() { return operations; }
    public List<String> states() { return states; }
    public boolean isNumeric() { return states.isEmpty(); }
    public boolean allows(String op) { return operations.contains(op); }

    /** Estado resultante de aplicar una operación de control (null si no cambia estado). */
    public static String resultingState(String op) {
        return switch (op) {
            case "ENCENDER" -> "ENCENDIDO";
            case "APAGAR" -> "APAGADO";
            case "ACTIVAR" -> "ACTIVADA";
            case "DESACTIVAR" -> "DESACTIVADA";
            case "ABRIR" -> "ABIERTA";
            case "CERRAR" -> "CERRADA";
            default -> null;
        };
    }
}
