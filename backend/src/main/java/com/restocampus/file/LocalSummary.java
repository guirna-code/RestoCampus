package com.restocampus.file;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import static java.io.ObjectInputFilter.Status.*;

/** Local serialization exercise. No public entry point accepts a file, a path or encoded bytes. */
public record LocalSummary(String jour, long commandes) implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public LocalSummary {
        LocalDate.parse(jour);
        if (commandes < 0) throw new IllegalArgumentException("Nombre de commandes négatif");
    }

    public LocalSummary roundTrip() throws IOException {
        Path temp = Files.createTempFile("restocampus-summary-", ".bin");
        try {
            try (OutputStream out = new FileOutputStream(temp.toFile());
                 var objects = new ObjectOutputStream(out)) {
                objects.writeObject(this);
            }
            // Read only the private temporary file created here, never an upload or user path.
            try (InputStream in = new FileInputStream(temp.toFile());
                 var objects = new ObjectInputStream(in)) {
                objects.setObjectInputFilter(info -> {
                    if (info.depth() > 2 || info.references() > 4 || info.arrayLength() >= 0) return REJECTED;
                    Class<?> type = info.serialClass();
                    if (type == null) return UNDECIDED;
                    return type == LocalSummary.class || type == String.class ? ALLOWED : REJECTED;
                });
                if (objects.readObject() instanceof LocalSummary copy && equals(copy)) return copy;
                throw new InvalidObjectException("Résumé invalide");
            } catch (ClassNotFoundException ex) {
                throw new IOException("Type de résumé inconnu", ex);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
