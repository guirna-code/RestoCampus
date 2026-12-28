package com.restocampus.repositories;

import com.restocampus.models.*;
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
            Categorie category = db.tx.run(connection -> {
                ReferenceRepository references = new ReferenceRepository(connection);
                references.save(transientCategory);
                assertNotNull(transientCategory.getId());
                assertEquals(4, references.findAll(Categorie.class).size());
                return transientCategory;
            });
            category.renommer("Desserts");
            db.tx.run(connection -> new ReferenceRepository(connection).update(category));
            assertThrows(IllegalStateException.class, () -> db.tx.run(connection -> {
                new ReferenceRepository(connection).delete(Categorie.class, category.getId());
                throw new IllegalStateException("Rollback");
            }));
            db.tx.run(connection -> {
                ReferenceRepository references = new ReferenceRepository(connection);
                assertEquals("Desserts", references.require(Categorie.class, category.getId()).getNom());
                references.delete(Categorie.class, category.getId());
                return null;
            });
            assertThrows(java.util.NoSuchElementException.class, () -> db.tx.run(connection ->
                    new ReferenceRepository(connection).require(Categorie.class, category.getId())));
            var reports = new ReportingRepository(db.tx);
            var day = LocalDate.now();
            var empty = reports.daily(day, ZoneOffset.UTC);
            assertEquals(0, empty.nombre());
            reports.archive(empty);
            reports.archive(empty);
            assertEquals(0, reports.recentRevenue().get(day.toString()).signum());
        }
    }
}
