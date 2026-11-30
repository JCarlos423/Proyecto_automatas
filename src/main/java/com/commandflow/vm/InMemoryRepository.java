package com.commandflow.vm;

import com.commandflow.semantic.Device;
import com.commandflow.semantic.SymbolTable;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Repositorio en memoria: se usa en pruebas o si no hay base de datos disponible. */
public final class InMemoryRepository implements DeviceRepository {
    private final List<Map<String, Object>> events = new ArrayList<>();

    @Override public void sync(SymbolTable table) { }
    @Override public void saveDevice(Device device) { }

    @Override
    public synchronized void logEvent(String kind, String detail, boolean ok) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("fecha", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        e.put("tipo", kind);
        e.put("detalle", detail);
        e.put("ok", ok);
        events.add(0, e);
    }

    @Override
    public synchronized List<Map<String, Object>> history(int limit) {
        return new ArrayList<>(events.subList(0, Math.min(limit, events.size())));
    }

    @Override public synchronized void clearHistory() { events.clear(); }
    @Override public String description() { return "memoria (sin PostgreSQL)"; }
}
