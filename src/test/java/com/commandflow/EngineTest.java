package com.commandflow;

import static org.junit.jupiter.api.Assertions.*;

import com.commandflow.semantic.SymbolTable;
import com.commandflow.vm.EmailService;
import com.commandflow.vm.InMemoryRepository;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Escenarios funcionales obligatorios del documento (sección 16) + extras de SmartHome. */
class EngineTest {

    static final class FakeEmail implements EmailService {
        final List<String> sent = new ArrayList<>();
        boolean fail = false;
        @Override public void send(String to, String message) throws IOException {
            if (fail) throw new IOException("SMTP caído");
            sent.add(to + "|" + message);
        }
    }

    CommandFlowEngine engine;
    FakeEmail email;

    @BeforeEach
    void setUp() {
        email = new FakeEmail();
        engine = new CommandFlowEngine(SymbolTable.smartHome(), email, new InMemoryRepository());
    }

    Map<String, Object> run(String src) { return engine.process(src, true); }

    String stateOf(String id) {
        return engine.devices().stream().filter(d -> d.get("id").equals(id)).findFirst().orElseThrow().get("estado").toString();
    }

    @SuppressWarnings("unchecked")
    List<String> output(Map<String, Object> r) { return (List<String>) r.get("salida"); }

    @Test void encenderLed() { assertEquals(true, run("ENCENDER led1").get("ok")); assertEquals("ENCENDIDO", stateOf("led1")); }

    @Test void apagarLed() { run("ENCENDER led1"); run("APAGAR led1"); assertEquals("APAGADO", stateOf("led1")); }

    @Test void activarYDesactivarAlarma() {
        run("DESACTIVAR alarma1"); assertEquals("DESACTIVADA", stateOf("alarma1"));
        run("ACTIVAR alarma1"); assertEquals("ACTIVADA", stateOf("alarma1"));
    }

    @Test void consultarDevuelveEstadoActual() {
        Map<String, Object> r = run("CONSULTAR led2");
        assertTrue(output(r).get(0).contains("ENCENDIDO"));
    }

    @Test void listarDispositivos() {
        Map<String, Object> r = run("LISTAR DISPOSITIVOS");
        assertEquals(7, output(r).size());
    }

    @Test void dispositivoInexistenteEsErrorSemantico() {
        Map<String, Object> r = run("ENCENDER dispositivo99");
        assertEquals(false, r.get("ok"));
        assertEquals("semántico", r.get("fase"));
    }

    @Test void operacionIncompatibleEsErrorSemantico() {
        Map<String, Object> r = run("ENCENDER alarma1");
        assertEquals("semántico", r.get("fase"));
        assertTrue(r.get("error").toString().contains("no admite ENCENDER"));
        assertEquals("ACTIVADA", stateOf("alarma1"));
    }

    @Test void faltaIdentificadorEsErrorSintactico() { assertEquals("sintáctico", run("ENCENDER").get("fase")); }

    @Test void caracterInvalidoEsErrorLexico() { assertEquals("léxico", run("ENCENDER led1@").get("fase")); }

    @Test void notificarRegistraNotificacion() {
        Map<String, Object> r = run("NOTIFICAR \"Prueba\"");
        assertTrue(output(r).get(0).contains("Notificación registrada"));
        assertTrue(engine.history().stream().anyMatch(e -> e.get("tipo").equals("NOTIFICACION")));
    }

    @Test void enviarCorreoLlegaAlServidorSmtp() {
        assertEquals(true, run("ENVIAR CORREO A \"usuario@ejemplo.com\" MENSAJE \"Hola, esta es una prueba\"").get("ok"));
        assertEquals(List.of("usuario@ejemplo.com|Hola, esta es una prueba"), email.sent);
    }

    @Test void correoInvalidoEsErrorSemanticoYNoSeEnvia() {
        assertEquals("semántico", run("ENVIAR CORREO A \"no-es-correo\" MENSAJE \"x\"").get("fase"));
        assertTrue(email.sent.isEmpty());
    }

    @Test void falloSmtpSeReportaComoErrorDeEjecucion() {
        email.fail = true;
        Map<String, Object> r = run("ENVIAR CORREO A \"a@b.com\" MENSAJE \"x\"");
        assertEquals("de ejecución", r.get("fase"));
    }

    @Test void condicionalSeEjecutaCuandoSeCumple() {
        run("ENCENDER led1");
        run("SI led1 == ENCENDIDO ENTONCES APAGAR led1");
        assertEquals("APAGADO", stateOf("led1"));
    }

    @Test void condicionalNoSeEjecutaCuandoNoSeCumple() {
        run("SI led1 == ENCENDIDO ENTONCES ENCENDER led2\nAPAGAR led2");
        assertEquals("APAGADO", stateOf("led2"));
        run("SI led1 == ENCENDIDO ENTONCES ENCENDER ventilador1");
        assertEquals("APAGADO", stateOf("ventilador1"));
    }

    @Test void condicionNumericaSmartHome() {
        run("SI temperatura > 30 ENTONCES ENCENDER ventilador1");
        assertEquals("APAGADO", stateOf("ventilador1"));           // 28 °C
        run("AJUSTAR temperatura A 35");
        run("SI temperatura > 30 ENTONCES ENCENDER ventilador1");
        assertEquals("ENCENDIDO", stateOf("ventilador1"));
    }

    @Test void tiposIncompatiblesEnCondicion() {
        assertEquals("semántico", run("SI temperatura == ENCENDIDO ENTONCES APAGAR led1").get("fase"));
        assertEquals("semántico", run("SI led1 > 5 ENTONCES APAGAR led1").get("fase"));
    }

    @Test void puertasSeAbrenYCierran() {
        run("ABRIR puerta_principal"); assertEquals("ABIERTA", stateOf("puerta_principal"));
        run("CERRAR puerta_principal"); assertEquals("CERRADA", stateOf("puerta_principal"));
    }

    @Test void unErrorNoEjecutaNingunaInstruccionDelPrograma() {
        run("ENCENDER led1\nENCENDER dispositivo99");
        assertEquals("APAGADO", stateOf("led1"));
    }

    @Test void historialRegistraExitosYErrores() {
        run("ENCENDER led1"); run("ENCENDER");
        assertEquals(2, engine.history().size());
        assertEquals(false, engine.history().get(0).get("ok"));
    }
}
