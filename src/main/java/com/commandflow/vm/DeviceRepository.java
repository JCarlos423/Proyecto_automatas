package com.commandflow.vm;

import com.commandflow.semantic.Device;
import com.commandflow.semantic.SymbolTable;

import java.util.List;
import java.util.Map;

/** Persistencia del estado de los dispositivos y del historial de operaciones. */
public interface DeviceRepository {
    /** Inserta los dispositivos que falten y aplica a la tabla los estados guardados. */
    void sync(SymbolTable table);
    void saveDevice(Device device);
    void logEvent(String kind, String detail, boolean ok);
    List<Map<String, Object>> history(int limit);
    void clearHistory();
    String description();
}
