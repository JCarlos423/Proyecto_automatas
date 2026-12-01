package com.commandflow.ir;

/** Conjunto de instrucciones intermedias (código de tres direcciones simplificado). */
public enum OpCode {
    GET_STATE,      // GET_STATE dispositivo [REPORT]  -> acumulador = estado (REPORT lo muestra al usuario)
    SET_STATE,      // SET_STATE dispositivo valor     -> modifica el estado
    COMPARE,        // COMPARE operador valor          -> bandera = (acumulador operador valor)
    JUMP_IF_FALSE,  // JUMP_IF_FALSE etiqueta          -> salta si la bandera es falsa
    LABEL,          // LABEL etiqueta                  -> destino de salto (pseudo-instrucción)
    NOTIFY,         // NOTIFY mensaje                  -> registra una notificación
    SEND_EMAIL,     // SEND_EMAIL destinatario mensaje -> delega en el servicio de correo
    LIST_DEVICES,   // LIST_DEVICES                    -> muestra los dispositivos
    HALT            // HALT                            -> fin de la ejecución
}
