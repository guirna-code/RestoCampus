package com.restocampus.services;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import static java.io.ObjectInputFilter.Status.*;

// Exercice local de sérialisation sans lecture de fichiers externes.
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
            // Relire uniquement le fichier temporaire créé ici.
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
