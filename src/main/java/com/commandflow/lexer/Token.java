package com.commandflow.lexer;

public record Token(TokenType type, String lexeme, int line, int column) {
    @Override
    public String toString() {
        return switch (type) {
            case IDENT, STRING, NUMBER, ESTADO -> type + "(" + lexeme + ")";
            case NEWLINE -> "NEWLINE";
            case EOF -> "EOF";
            default -> type.name();
        };
    }
}
