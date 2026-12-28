package com.restocampus.file;

import java.io.*;
import java.nio.file.*;
import java.util.logging.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardCopyOption.*;

/** File names are chosen by the application. HTTP clients never supply a path. */
final class DataFiles {
    private final Path root;

    DataFiles(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    private Path folder(String name) throws IOException {
        Files.createDirectories(root);
        // Only the configured root is trusted. Reject links and Windows junctions below it.
        if (Files.isSymbolicLink(root)) throw new IOException("Linked root refused");
        Path directory = root.resolve(name).normalize();
        if (!root.equals(directory.getParent()) || Files.isSymbolicLink(directory))
            throw new IOException("Linked directory refused");
        Files.createDirectories(directory);
        var attrs = Files.readAttributes(directory, java.nio.file.attribute.BasicFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS);
        if (!attrs.isDirectory() || attrs.isOther()) throw new IOException("Invalid data directory");
        return directory;
    }

    private Path path(String folder, String leaf) throws IOException {
        Path directory = folder(folder);
        Path file = directory.resolve(leaf);
        if (!directory.equals(file.getParent()) || Files.isSymbolicLink(file))
            throw new IOException("Invalid data file");
        return file;
    }

    BufferedReader sample(String filename, int limit) throws IOException {
        Path file = path("imports", filename);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > limit)
            throw new IOException("Missing or oversized sample");
        return new BufferedReader(new FileReader(file.toFile(), UTF_8));
    }

    <T> byte[] publish(String folder, String filename, T data, FileExporter<? super T> exporter) {
        try {
            Path destination = path(folder, filename);
            Path pending = Files.createTempFile(destination.getParent(), ".pending-", ".tmp");
            try {
                File file = pending.toFile();
                try (var writer = new BufferedWriter(new FileWriter(file, UTF_8))) {
                    exporter.write(data, writer);
                }
                // Read our own complete output before another request can publish the same report.
                byte[] bytes;
                try (InputStream in = new FileInputStream(file)) {
                    bytes = in.readAllBytes();
                }
                try {
                    Files.move(pending, destination, ATOMIC_MOVE, REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(pending, destination, REPLACE_EXISTING);
                }
                return bytes;
            } finally {
                Files.deleteIfExists(pending);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Impossible de publier le rapport", ex);
        }
    }

    Logger logger() {
        try {
            Path directory = folder("logs");
            try (var logs = Files.newDirectoryStream(directory, "restocampus-*")) {
                for (Path file : logs)
                    if (Files.isSymbolicLink(file)) throw new IOException("Linked log refused");
            }
            String pattern = directory.toString().replace("%", "%%") + "/restocampus-%g.log";
            var handler = new FileHandler(pattern, 1_000_000, 5, true);
            handler.setEncoding(UTF_8.name());
            handler.setFormatter(new SimpleFormatter());
            Logger logger = Logger.getAnonymousLogger();
            logger.setUseParentHandlers(false);
            logger.addHandler(handler);
            return logger;
        } catch (IOException ex) {
            throw new UncheckedIOException("Impossible d'ouvrir le journal", ex);
        }
    }
}
