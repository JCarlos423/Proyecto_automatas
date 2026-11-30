package com.commandflow;

import static org.junit.jupiter.api.Assertions.*;

import com.commandflow.lexer.Lexer;
import com.commandflow.lexer.Token;
import com.commandflow.lexer.TokenType;
import java.util.List;
import org.junit.jupiter.api.Test;

class LexerTest {

    @Test
    void reconoceComandoEIdentificador() {
        List<Token> t = new Lexer("ENCENDER led1").tokenize();
        assertEquals(TokenType.ENCENDER, t.get(0).type());
        assertEquals(TokenType.IDENT, t.get(1).type());
        assertEquals("led1", t.get(1).lexeme());
        assertEquals(TokenType.EOF, t.get(2).type());
    }

    @Test
    void palabrasReservadasNoDistinguenMayusculas() {
        assertEquals(TokenType.APAGAR, new Lexer("apagar led1").tokenize().get(0).type());
    }

    @Test
    void reconoceOperadoresNumerosYCadenas() {
        List<Token> t = new Lexer("SI temperatura >= 30.5 ENTONCES NOTIFICAR \"hola\"").tokenize();
        assertEquals(TokenType.GTE, t.get(2).type());
        assertEquals(TokenType.NUMBER, t.get(3).type());
        assertEquals("hola", t.get(6).lexeme());
    }

    @Test
    void caracterInvalidoEsErrorLexico() {
        CommandFlowException e = assertThrows(CommandFlowException.class, () -> new Lexer("ENCENDER led1@").tokenize());
        assertEquals(CommandFlowException.Phase.LEXICO, e.phase());
        assertTrue(e.getMessage().contains("Carácter '@' no reconocido."));
    }

    @Test
    void cadenaSinCerrarEsErrorLexico() {
        assertThrows(CommandFlowException.class, () -> new Lexer("NOTIFICAR \"hola").tokenize());
    }

    @Test
    void igualSimpleEsErrorLexico() {
        assertThrows(CommandFlowException.class, () -> new Lexer("SI led1 = ENCENDIDO ENTONCES APAGAR led1").tokenize());
    }
}
