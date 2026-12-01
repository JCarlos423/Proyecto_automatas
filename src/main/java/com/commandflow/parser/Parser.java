package com.commandflow.parser;

import com.commandflow.CommandFlowException;
import com.commandflow.CommandFlowException.Phase;
import com.commandflow.lexer.Token;
import com.commandflow.lexer.TokenType;

import java.util.ArrayList;
import java.util.List;

/**
 * Analizador sintáctico descendente recursivo (LL(1)) para la gramática de CommandFlow.
 * Cada método corresponde a una producción de la gramática documentada en el README.
 */
public final class Parser {

    private final List<Token> tokens;
    private int p = 0;

    public Parser(List<Token> tokens) { this.tokens = tokens; }

    // programa = { NL } instruccion { NL { NL } instruccion } { NL } EOF
    public Ast.Program parse() {
        List<Ast.Stmt> list = new ArrayList<>();
        skipNewlines();
        while (!check(TokenType.EOF)) {
            list.add(statement(true));
            if (!check(TokenType.EOF)) {
                if (!check(TokenType.NEWLINE)) {
                    throw error("Se esperaba el fin de la instrucción, pero se encontró " + describe(peek()) + ".");
                }
                skipNewlines();
            }
        }
        if (list.isEmpty()) throw new CommandFlowException(Phase.SINTACTICO, 1, "No hay instrucciones que ejecutar.");
        return new Ast.Program(list);
    }

    private Ast.Stmt statement(boolean allowIf) {
        Token t = peek();
        TokenType type = t.type();

        if (type.isDeviceCommand()) {                    // CMD IDENT
            advance();
            Token id = expect(TokenType.IDENT, "un identificador de dispositivo");
            return new Ast.DeviceCommand(type.name(), id.lexeme(), t.line());
        }
        switch (type) {
            case LISTAR -> {                             // LISTAR DISPOSITIVOS
                advance();
                expect(TokenType.DISPOSITIVOS, "la palabra DISPOSITIVOS");
                return new Ast.ListDevices(t.line());
            }
            case NOTIFICAR -> {                          // NOTIFICAR STRING
                advance();
                Token msg = expect(TokenType.STRING, "un mensaje entre comillas");
                return new Ast.Notify(msg.lexeme(), t.line());
            }
            case ENVIAR -> {                             // ENVIAR CORREO A STRING MENSAJE STRING
                advance();
                expect(TokenType.CORREO, "la palabra CORREO");
                expect(TokenType.A, "la palabra A");
                Token to = expect(TokenType.STRING, "el destinatario entre comillas");
                expect(TokenType.MENSAJE, "la palabra MENSAJE");
                Token msg = expect(TokenType.STRING, "el mensaje entre comillas");
                return new Ast.SendEmail(to.lexeme(), msg.lexeme(), t.line());
            }
            case AJUSTAR -> {                            // AJUSTAR IDENT A NUMBER
                advance();
                Token id = expect(TokenType.IDENT, "un identificador de sensor");
                expect(TokenType.A, "la palabra A");
                Token n = expect(TokenType.NUMBER, "un valor numérico");
                return new Ast.SetValue(id.lexeme(), Double.parseDouble(n.lexeme()), t.line());
            }
            case SI -> {                                 // SI condicion ENTONCES instruccion_simple
                if (!allowIf) throw error("No se permiten condicionales anidados (SI dentro de SI).");
                advance();
                Ast.Condition cond = condition();
                expect(TokenType.ENTONCES, "la palabra ENTONCES");
                return new Ast.If(cond, statement(false), t.line());
            }
            default -> throw error("Se esperaba un comando (ENCENDER, APAGAR, ACTIVAR, DESACTIVAR, CONSULTAR, "
                    + "ABRIR, CERRAR, AJUSTAR, LISTAR, NOTIFICAR, ENVIAR o SI), pero se encontró " + describe(t) + ".");
        }
    }

    // condicion = IDENT OP_REL ( ESTADO | NUMBER )
    private Ast.Condition condition() {
        Token id = expect(TokenType.IDENT, "un identificador de dispositivo en la condición");
        Token op = peek();
        if (!op.type().isRelational()) {
            throw error("Se esperaba un operador de comparación (==, !=, >, <, >=, <=), pero se encontró " + describe(op) + ".");
        }
        advance();
        Token v = peek();
        if (v.type() == TokenType.ESTADO) { advance(); return new Ast.Condition(id.lexeme(), op.lexeme(), v.lexeme(), null); }
        if (v.type() == TokenType.NUMBER) { advance(); return new Ast.Condition(id.lexeme(), op.lexeme(), null, Double.parseDouble(v.lexeme())); }
        throw error("Se esperaba un estado (p. ej. ENCENDIDO) o un número, pero se encontró " + describe(v) + ".");
    }

    // ---------- utilidades ----------

    private Token expect(TokenType type, String what) {
        if (check(type)) return advance();
        throw error("Se esperaba " + what + ", pero se encontró " + describe(peek()) + ".");
    }

    private boolean check(TokenType t) { return peek().type() == t; }
    private Token peek() { return tokens.get(p); }
    private Token advance() { return tokens.get(p++); }
    private void skipNewlines() { while (check(TokenType.NEWLINE)) p++; }

    private static String describe(Token t) {
        return switch (t.type()) {
            case EOF -> "el final del texto";
            case NEWLINE -> "el final de la línea";
            default -> "'" + t.lexeme() + "'";
        };
    }

    private CommandFlowException error(String msg) {
        return new CommandFlowException(Phase.SINTACTICO, peek().line(), msg);
    }
}
