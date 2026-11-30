package com.commandflow;

import static org.junit.jupiter.api.Assertions.*;

import com.commandflow.ir.IrGenerator;
import com.commandflow.ir.IrInstruction;
import com.commandflow.lexer.Lexer;
import com.commandflow.optimizer.Optimizer;
import com.commandflow.parser.Parser;
import com.commandflow.semantic.SymbolTable;
import com.commandflow.vm.EmailService;
import com.commandflow.vm.InMemoryRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class OptimizerTest {

    private List<IrInstruction> ir(String src) {
        return new IrGenerator().generate(new Parser(new Lexer(src).tokenize()).parse());
    }

    private List<String> optimized(String src) {
        return new Optimizer().optimize(ir(src)).code().stream().map(IrInstruction::toString).toList();
    }

    @Test
    void eliminaInstruccionesRedundantes() {
        assertEquals(List.of("SET_STATE led1 ENCENDIDO", "HALT"), optimized("ENCENDER led1\nENCENDER led1"));
    }

    @Test
    void eliminaAsignacionesSobrescritas() {
        assertEquals(List.of("SET_STATE led1 APAGADO", "HALT"), optimized("ENCENDER led1\nAPAGAR led1"));
    }

    @Test
    void unaLecturaIntermediaImpideEliminar() {
        assertEquals(4, optimized("ENCENDER led1\nCONSULTAR led1\nAPAGAR led1").size());
        assertTrue(optimized("ENCENDER led1\nCONSULTAR led1\nAPAGAR led1").contains("SET_STATE led1 ENCENDIDO"));
    }

    @Test
    void unaNotificacionIntermediaImpideEliminar() {
        assertTrue(optimized("ENCENDER led1\nNOTIFICAR \"x\"\nAPAGAR led1").contains("SET_STATE led1 ENCENDIDO"));
    }

    @Test
    void nuncaEliminaNiReordenaEnvioDeCorreo() {
        List<String> out = optimized("ENVIAR CORREO A \"a@b.com\" MENSAJE \"x\"\nENVIAR CORREO A \"a@b.com\" MENSAJE \"x\"");
        assertEquals(2, out.stream().filter(s -> s.startsWith("SEND_EMAIL")).count());
    }

    @Test
    void noOptimizaAtravesDeSaltos() {
        // La asignación dentro del condicional no se funde con la anterior.
        List<String> out = optimized("ENCENDER led1\nSI led2 == ENCENDIDO ENTONCES APAGAR led1");
        assertTrue(out.contains("SET_STATE led1 ENCENDIDO") && out.contains("SET_STATE led1 APAGADO"));
    }

    /** Prueba de equivalencia: con y sin optimización el estado final y los efectos externos coinciden. */
    @Test
    void lasOptimizacionesConservanElComportamiento() {
        String[] programas = {
            "ENCENDER led1\nENCENDER led1",
            "ENCENDER led1\nAPAGAR led1",
            "ENCENDER led1\nAPAGAR led1\nENCENDER led1\nENCENDER ventilador1\nAPAGAR ventilador1",
            "AJUSTAR temperatura A 31\nAJUSTAR temperatura A 40\nSI temperatura > 35 ENTONCES ENCENDER ventilador1",
            "ENCENDER led1\nSI led1 == ENCENDIDO ENTONCES APAGAR led1\nAPAGAR led1",
            "ABRIR puerta_principal\nCERRAR puerta_principal\nNOTIFICAR \"listo\"\nABRIR puerta_principal",
            "ENCENDER luz_sala\nENVIAR CORREO A \"a@b.com\" MENSAJE \"hola\"\nAPAGAR luz_sala\nAPAGAR luz_sala",
        };
        for (String p : programas) {
            Result con = ejecutar(p, true), sin = ejecutar(p, false);
            assertEquals(sin.estados, con.estados, "Estados distintos en: " + p);
            assertEquals(sin.correos, con.correos, "Correos distintos en: " + p);
            assertEquals(sin.notificaciones, con.notificaciones, "Notificaciones distintas en: " + p);
        }
    }

    private record Result(String estados, List<String> correos, long notificaciones) {}

    private Result ejecutar(String programa, boolean optimizar) {
        List<String> correos = new ArrayList<>();
        EmailService fake = (to, msg) -> correos.add(to + "|" + msg);
        InMemoryRepository repo = new InMemoryRepository();
        CommandFlowEngine engine = new CommandFlowEngine(SymbolTable.smartHome(), fake, repo);
        Map<String, Object> r = engine.process(programa, optimizar);
        assertEquals(true, r.get("ok"), String.valueOf(r.get("error")));
        String estados = engine.devices().stream().map(d -> d.get("id") + "=" + d.get("estado")).collect(Collectors.joining(","));
        long notif = repo.history(100).stream().filter(e -> e.get("tipo").equals("NOTIFICACION")).count();
        return new Result(estados, correos, notif);
    }
}
