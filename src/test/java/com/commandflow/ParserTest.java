package com.commandflow;

import static org.junit.jupiter.api.Assertions.*;

import com.commandflow.lexer.Lexer;
import com.commandflow.parser.Ast;
import com.commandflow.parser.Parser;
import org.junit.jupiter.api.Test;

class ParserTest {

    private Ast.Program parse(String src) { return new Parser(new Lexer(src).tokenize()).parse(); }

    @Test
    void instruccionSimpleValida() {
        Ast.Program p = parse("APAGAR led1");
        assertEquals(new Ast.DeviceCommand("APAGAR", "led1", 1), p.statements().get(0));
    }

    @Test
    void programaConVariasLineasYLineasVacias() {
        assertEquals(3, parse("ENCENDER led1\n\nENCENDER led2\r\nLISTAR DISPOSITIVOS\n").statements().size());
    }

    @Test
    void faltaIdentificadorEsErrorSintactico() {
        CommandFlowException e = assertThrows(CommandFlowException.class, () -> parse("ENCENDER"));
        assertEquals(CommandFlowException.Phase.SINTACTICO, e.phase());
        assertTrue(e.getMessage().startsWith("Se esperaba un identificador de dispositivo"));
    }

    @Test
    void condicionalProduceArbolEsperado() {
        Ast.Program p = parse("SI led1 == ENCENDIDO ENTONCES APAGAR led1");
        Ast.If node = (Ast.If) p.statements().get(0);
        assertEquals("led1", node.condition().device());
        assertEquals("==", node.condition().operator());
        assertEquals("ENCENDIDO", node.condition().state());
        assertEquals(new Ast.DeviceCommand("APAGAR", "led1", 1), node.action());
        assertTrue(Ast.render(p).contains("CONDICIÓN"));
    }

    @Test
    void correoCompleto() {
        Ast.SendEmail e = (Ast.SendEmail) parse("ENVIAR CORREO A \"a@b.com\" MENSAJE \"Hola\"").statements().get(0);
        assertEquals("a@b.com", e.to());
        assertEquals("Hola", e.message());
    }

    @Test
    void condicionalesAnidadosNoPermitidos() {
        assertThrows(CommandFlowException.class,
                () -> parse("SI led1 == ENCENDIDO ENTONCES SI led2 == ENCENDIDO ENTONCES APAGAR led1"));
    }

    @Test
    void dosInstruccionesEnLaMismaLineaSonError() {
        assertThrows(CommandFlowException.class, () -> parse("ENCENDER led1 ENCENDER led2"));
    }
}
