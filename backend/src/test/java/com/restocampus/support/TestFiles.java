package com.restocampus.support;

import org.junit.jupiter.api.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;

public abstract class TestFiles {
    protected Path data;

    @BeforeEach final void temporaryDirectory() throws IOException {
        data = Files.createTempDirectory("restocampus-");
    }

    @AfterEach final void cleanup() throws IOException {
        try (var paths = Files.walk(data)) {
            for (Path entry : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(entry);
        }
    }
}
