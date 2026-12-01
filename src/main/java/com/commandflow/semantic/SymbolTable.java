package com.commandflow.semantic;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tabla de símbolos: registra los dispositivos disponibles, su tipo y su estado actual. */
public final class SymbolTable {
    private final Map<String, Device> devices = new LinkedHashMap<>();

    public void register(Device d) { devices.put(d.id(), d); }
    public Device lookup(String id) { return devices.get(id); }
    public Collection<Device> all() { return devices.values(); }
    public void resetAll() { devices.values().forEach(Device::reset); }

    /** Dispositivos del escenario SmartHome. */
    public static SymbolTable smartHome() {
        SymbolTable t = new SymbolTable();
        t.register(new Device("led1", DeviceType.LED, "APAGADO"));
        t.register(new Device("led2", DeviceType.LED, "ENCENDIDO"));
        t.register(new Device("luz_sala", DeviceType.LED, "APAGADO"));
        t.register(new Device("ventilador1", DeviceType.VENTILADOR, "APAGADO"));
        t.register(new Device("alarma1", DeviceType.ALARMA, "ACTIVADA"));
        t.register(new Device("puerta_principal", DeviceType.PUERTA, "CERRADA"));
        t.register(new Device("temperatura", DeviceType.SENSOR, "28"));
        return t;
    }
}
