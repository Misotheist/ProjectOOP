package com.hikmahspace.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * One shared JDBC connection to the XAMPP MySQL database, reused by every DAO.
 * Opening a connection costs far more than a typical query here, so it is opened once
 * and re-opened only if it was closed or has gone stale.
 */
public final class DBConnection {

    // 127.0.0.1 instead of localhost: on Windows "localhost" may try IPv6 first and wait before falling back.
    // XAMPP defaults: user root, empty password. Change here if yours differ.
    private static final String URL = "jdbc:mysql://127.0.0.1:3306/laman_hikmah"
            + "?sslMode=DISABLED&cachePrepStmts=true&prepStmtCacheSize=64&useLocalSessionState=true";
    private static final String USER = "root";
    private static final String PASSWORD = "";
    private static final long REVALIDATE_AFTER_MS = 30_000;

    private static Connection connection;
    private static long lastUsed;

    private DBConnection() {
    }

    public static synchronized Connection getConnection() throws SQLException {
        long now = System.currentTimeMillis();
        boolean stale = connection != null && now - lastUsed > REVALIDATE_AFTER_MS && !connection.isValid(2);
        if (connection == null || connection.isClosed() || stale) {
            connection = DriverManager.getConnection(URL, USER, PASSWORD);
        }
        lastUsed = now;
        return connection;
    }

    /** Prepares a statement on the shared connection. Close the statement (try-with-resources), not the connection. */
    public static PreparedStatement prepare(String sql) throws SQLException {
        return getConnection().prepareStatement(sql);
    }
}
