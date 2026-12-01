package com.commandflow.semantic;

/** Entrada de la tabla de símbolos: un dispositivo simulado. */
public final class Device {
    private final String id;
    private final DeviceType type;
    private final String initialState;
    private String state;

    public Device(String id, DeviceType type, String initialState) {
        this.id = id;
        this.type = type;
        this.initialState = initialState;
        this.state = initialState;
    }

    public String id() { return id; }
    public DeviceType type() { return type; }
    public String state() { return state; }
    public void setState(String state) { this.state = state; }
    public void reset() { this.state = initialState; }
}
