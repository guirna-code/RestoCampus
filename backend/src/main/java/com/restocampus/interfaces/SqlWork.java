package com.restocampus.interfaces;

import java.sql.Connection;
import java.sql.SQLException;

// Une opération peut lire ou modifier plusieurs tables dans la même transaction.
@FunctionalInterface
public interface SqlWork<T> {
    T execute(Connection connection) throws SQLException;
}
