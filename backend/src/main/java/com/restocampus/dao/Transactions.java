package com.restocampus.dao;

import com.restocampus.exception.DatabaseException;
import jakarta.persistence.PersistenceException;
import org.hibernate.*;
import java.util.function.Function;

public final class Transactions {
    private final SessionFactory factory;
    public Transactions(SessionFactory factory) { this.factory = factory; }

    public <R> R run(Function<Session, R> work) {
        try (Session session = factory.openSession()) {
            Transaction tx = session.beginTransaction();
            try {
                R result = work.apply(session);
                tx.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                try {
                    if (tx.isActive()) tx.rollback();
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (PersistenceException failure) {
            throw new DatabaseException(failure);
        }
    }
}
