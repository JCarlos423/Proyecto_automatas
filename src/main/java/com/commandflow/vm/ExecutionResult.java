package com.commandflow.vm;

import java.util.List;

/** Resultado de ejecutar un programa: mensajes producidos y, si falló, el error. */
public record ExecutionResult(List<String> messages, String error) {
    public boolean ok() { return error == null; }
}
