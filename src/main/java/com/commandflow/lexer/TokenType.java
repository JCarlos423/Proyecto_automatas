package com.commandflow.lexer;

public enum TokenType {
    // Comandos y palabras reservadas
    ENCENDER, APAGAR, ACTIVAR, DESACTIVAR, CONSULTAR, ABRIR, CERRAR, AJUSTAR,
    LISTAR, DISPOSITIVOS, NOTIFICAR, ENVIAR, CORREO, A, MENSAJE, SI, ENTONCES,
    // Valores
    ESTADO, IDENT, STRING, NUMBER,
    // Operadores relacionales
    EQ, NEQ, GT, LT, GTE, LTE,
    // Control
    NEWLINE, EOF;

    public boolean isDeviceCommand() {
        return switch (this) {
            case ENCENDER, APAGAR, ACTIVAR, DESACTIVAR, CONSULTAR, ABRIR, CERRAR -> true;
            default -> false;
        };
    }

    public boolean isRelational() {
        return switch (this) {
            case EQ, NEQ, GT, LT, GTE, LTE -> true;
            default -> false;
        };
    }
}
