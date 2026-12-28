package com.restocampus.dao;

import com.restocampus.model.*;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL", matches=".+")
class PersistenceTest {
    @Test void lifecycleRollbackAndReports() throws Exception {
        try (var db = new TestDatabase()) {
            var transientCategory = new Categorie("Dessert");
            assertNull(transientCategory.getId());
            var detached = db.tx.run(s -> {
                var dao = new GenericDAOImpl<Categorie,Long>(s, Categorie.class);
                dao.save(transientCategory);
                assertTrue(s.contains(transientCategory));
                assertEquals(4, dao.findAll().size());
                return transientCategory;
            });
            detached.renommer("Desserts");
            db.tx.run(s -> {
                assertFalse(s.contains(detached));
                var updated = new GenericDAOImpl<Categorie,Long>(s, Categorie.class).update(detached);
                assertTrue(s.contains(updated));
                return null;
            });
            assertThrows(IllegalStateException.class, () -> db.tx.run(s -> {
                new GenericDAOImpl<Categorie,Long>(s, Categorie.class).delete(detached.getId());
                s.flush();
                throw new IllegalStateException("Rollback");
            }));
            db.tx.run(s -> {
                var dao = new GenericDAOImpl<Categorie,Long>(s, Categorie.class);
                assertEquals("Desserts", dao.require(detached.getId()).getNom());
                dao.delete(detached.getId());
                return null;
            });
            db.tx.run(s -> {
                assertTrue(new GenericDAOImpl<Categorie,Long>(s, Categorie.class).findById(detached.getId()).isEmpty());
                return null;
            });
            var reports = new ReportingDAO(db.db);
            var day = LocalDate.now();
            var empty = reports.daily(day, ZoneOffset.UTC);
            assertEquals(0, empty.nombre());
            reports.archive(empty);
            reports.archive(empty);
            assertEquals(0, reports.recentRevenue().get(day.toString()).signum());
        }
    }
}
