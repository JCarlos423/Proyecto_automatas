package com.commandflow;

/** Error del lenguaje, clasificado por la fase del pipeline en la que se detectó. */
public class CommandFlowException extends RuntimeException {
    private static final long serialVersionUID = 1L;


    public enum Phase {
        LEXICO("léxico"), SINTACTICO("sintáctico"), SEMANTICO("semántico"), EJECUCION("de ejecución");

        public final String label;
        Phase(String label) { this.label = label; }
    }

    private final Phase phase;
    private final int line;

    public CommandFlowException(Phase phase, int line, String message) {
        super(message);
        this.phase = phase;
        this.line = line;
    }

    public Phase phase() { return phase; }
    public int line() { return line; }

    /** Ej.: "Error léxico (línea 2): Carácter '@' no reconocido." */
    public String formatted() {
        return "Error " + phase.label + " (línea " + line + "): " + getMessage();
    }
}
