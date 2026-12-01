package com.commandflow.vm;

import com.commandflow.semantic.Device;
import com.commandflow.semantic.SymbolTable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistencia en PostgreSQL mediante JDBC puro. Tablas: devices y event_log. */
public final class JdbcRepository implements DeviceRepository {

    private final String url, user, password;

    public JdbcRepository(String url, String user, String password) throws SQLException {
        this.url = url;
        this.user = user;
        this.password = password;
        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException ignored) { }
        try (Connection c = connect(); Statement st = c.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS devices (
                    id         VARCHAR(60) PRIMARY KEY,
                    type       VARCHAR(20) NOT NULL,
                    state      VARCHAR(40) NOT NULL,
                    updated_at TIMESTAMP   NOT NULL DEFAULT now())""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS event_log (
                    id         SERIAL PRIMARY KEY,
                    kind       VARCHAR(30) NOT NULL,
                    detail     TEXT        NOT NULL,
                    ok         BOOLEAN     NOT NULL,
                    created_at TIMESTAMP   NOT NULL DEFAULT now())""");
        }
    }

    private Connection connect() throws SQLException { return DriverManager.getConnection(url, user, password); }

    @Override
    public void sync(SymbolTable table) {
        try (Connection c = connect()) {
            try (PreparedStatement ins = c.prepareStatement(
                    "INSERT INTO devices(id, type, state) VALUES (?,?,?) ON CONFLICT (id) DO NOTHING")) {
                for (Device d : table.all()) {
                    ins.setString(1, d.id()); ins.setString(2, d.type().name()); ins.setString(3, d.state());
                    ins.executeUpdate();
                }
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, state FROM devices")) {
                while (rs.next()) {
                    Device d = table.lookup(rs.getString(1));
                    if (d != null) d.setState(rs.getString(2));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo sincronizar con PostgreSQL: " + e.getMessage(), e);
        }
    }

    @Override
    public void saveDevice(Device d) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(
                "UPDATE devices SET state = ?, updated_at = now() WHERE id = ?")) {
            ps.setString(1, d.state()); ps.setString(2, d.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar el dispositivo: " + e.getMessage(), e);
        }
    }

    @Override
    public void logEvent(String kind, String detail, boolean ok) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO event_log(kind, detail, ok) VALUES (?,?,?)")) {
            ps.setString(1, kind); ps.setString(2, detail); ps.setBoolean(3, ok);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("No se pudo registrar el evento: " + e.getMessage());
        }
    }

    @Override
    public List<Map<String, Object>> history(int limit) {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(
                "SELECT to_char(created_at, 'YYYY-MM-DD HH24:MI:SS'), kind, detail, ok FROM event_log ORDER BY id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> e = new LinkedHashMap<>();
                    e.put("fecha", rs.getString(1)); e.put("tipo", rs.getString(2));
                    e.put("detalle", rs.getString(3)); e.put("ok", rs.getBoolean(4));
                    out.add(e);
                }
            }
        } catch (SQLException e) {
            System.err.println("No se pudo leer el historial: " + e.getMessage());
        }
        return out;
    }

    @Override
    public void clearHistory() {
        try (Connection c = connect(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM event_log");
        } catch (SQLException e) {
            System.err.println("No se pudo borrar el historial: " + e.getMessage());
        }
    }

    @Override public String description() { return "PostgreSQL (" + url + ")"; }
}
