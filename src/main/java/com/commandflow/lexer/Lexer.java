package com.commandflow.lexer;

import com.commandflow.CommandFlowException;
import com.commandflow.CommandFlowException.Phase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Analizador léxico (autómata finito determinista escrito a mano).
 * Convierte texto en tokens. Palabras reservadas y estados no distinguen mayúsculas;
 * los identificadores de dispositivo sí.
 */
public final class Lexer {

    private static final Map<String, TokenType> KEYWORDS = Map.ofEntries(
            Map.entry("ENCENDER", TokenType.ENCENDER), Map.entry("APAGAR", TokenType.APAGAR),
            Map.entry("ACTIVAR", TokenType.ACTIVAR), Map.entry("DESACTIVAR", TokenType.DESACTIVAR),
            Map.entry("CONSULTAR", TokenType.CONSULTAR), Map.entry("ABRIR", TokenType.ABRIR),
            Map.entry("CERRAR", TokenType.CERRAR), Map.entry("AJUSTAR", TokenType.AJUSTAR),
            Map.entry("LISTAR", TokenType.LISTAR), Map.entry("DISPOSITIVOS", TokenType.DISPOSITIVOS),
            Map.entry("NOTIFICAR", TokenType.NOTIFICAR), Map.entry("ENVIAR", TokenType.ENVIAR),
            Map.entry("CORREO", TokenType.CORREO), Map.entry("A", TokenType.A),
            Map.entry("MENSAJE", TokenType.MENSAJE), Map.entry("SI", TokenType.SI),
            Map.entry("ENTONCES", TokenType.ENTONCES));

    private static final Set<String> STATES = Set.of(
            "ENCENDIDO", "APAGADO", "ACTIVADA", "DESACTIVADA", "ABIERTA", "CERRADA");

    private final String src;
    private int pos = 0, line = 1, col = 1;

    public Lexer(String src) { this.src = src; }

    public List<Token> tokenize() {
        List<Token> out = new ArrayList<>();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            int startCol = col;

            if (c == '\n') {
                out.add(new Token(TokenType.NEWLINE, "\\n", line, col));
                pos++; line++; col = 1;
            } else if (c == ' ' || c == '\t' || c == '\r') {
                advance();
            } else if (c == '#') {                       // comentario hasta fin de línea
                while (pos < src.length() && src.charAt(pos) != '\n') advance();
            } else if (isLetter(c) || c == '_') {
                out.add(word(startCol));
            } else if (isDigit(c) || (c == '-' && pos + 1 < src.length() && isDigit(src.charAt(pos + 1)))) {
                out.add(number(startCol));
            } else if (c == '"') {
                out.add(string(startCol));
            } else if (c == '=') {
                if (peekNext() == '=') { advance(); advance(); out.add(new Token(TokenType.EQ, "==", line, startCol)); }
                else throw error("Operador incompleto: se esperaba '==' pero solo se encontró '='.", startCol);
            } else if (c == '!') {
                if (peekNext() == '=') { advance(); advance(); out.add(new Token(TokenType.NEQ, "!=", line, startCol)); }
                else throw error("Carácter '!' no reconocido (¿quisiste escribir '!='?).", startCol);
            } else if (c == '>' || c == '<') {
                advance();
                boolean orEqual = pos < src.length() && src.charAt(pos) == '=';
                if (orEqual) advance();
                TokenType t = c == '>' ? (orEqual ? TokenType.GTE : TokenType.GT) : (orEqual ? TokenType.LTE : TokenType.LT);
                out.add(new Token(t, "" + c + (orEqual ? "=" : ""), line, startCol));
            } else {
                throw error("Carácter '" + c + "' no reconocido.", startCol);
            }
        }
        out.add(new Token(TokenType.EOF, "", line, col));
        return out;
    }

    private Token word(int startCol) {
        int start = pos;
        while (pos < src.length() && (isLetter(src.charAt(pos)) || isDigit(src.charAt(pos)) || src.charAt(pos) == '_')) advance();
        String text = src.substring(start, pos);
        String upper = text.toUpperCase(Locale.ROOT);
        if (KEYWORDS.containsKey(upper)) return new Token(KEYWORDS.get(upper), upper, line, startCol);
        if (STATES.contains(upper)) return new Token(TokenType.ESTADO, upper, line, startCol);
        return new Token(TokenType.IDENT, text, line, startCol);
    }

    private Token number(int startCol) {
        int start = pos;
        if (src.charAt(pos) == '-') advance();
        while (pos < src.length() && isDigit(src.charAt(pos))) advance();
        if (pos + 1 < src.length() && src.charAt(pos) == '.' && isDigit(src.charAt(pos + 1))) {
            advance();
            while (pos < src.length() && isDigit(src.charAt(pos))) advance();
        }
        return new Token(TokenType.NUMBER, src.substring(start, pos), line, startCol);
    }

    private Token string(int startCol) {
        advance(); // comilla de apertura
        StringBuilder sb = new StringBuilder();
        while (pos < src.length() && src.charAt(pos) != '"' && src.charAt(pos) != '\n') {
            sb.append(src.charAt(pos));
            advance();
        }
        if (pos >= src.length() || src.charAt(pos) != '"') {
            throw error("Cadena sin cerrar: falta la comilla de cierre.", startCol);
        }
        advance(); // comilla de cierre
        return new Token(TokenType.STRING, sb.toString().strip(), line, startCol);
    }

    private void advance() { pos++; col++; }
    private char peekNext() { return pos + 1 < src.length() ? src.charAt(pos + 1) : '\0'; }
    private static boolean isLetter(char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }
    private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }

    private CommandFlowException error(String msg, int column) {
        return new CommandFlowException(Phase.LEXICO, line, msg + " (columna " + column + ")");
    }
}
