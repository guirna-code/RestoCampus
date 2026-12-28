package com.restocampus.utils;

import com.restocampus.exceptions.FileImportException;
import com.restocampus.exceptions.ValidationException;
import com.restocampus.interfaces.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

// Une ligne par enregistrement, avec gestion des guillemets doubles.
public final class Csv {
    private static final int MAX_ROWS = 1000;
    private static final int MAX_LINE = 1024;

    private Csv() {}

    public static <T> FileImporter<T> importer(List<String> header, Function<List<String>, T> convert) {
        return in -> {
            String first = in.readLine();
            if (first == null || !parse(first.startsWith("\uFEFF") ? first.substring(1) : first, 1).equals(header))
                throw new FileImportException("En-tête attendu : " + String.join(",", header));
            var rows = new ArrayList<T>();
            String line;
            while ((line = in.readLine()) != null) {
                if (rows.size() == MAX_ROWS) throw new FileImportException("Maximum de 1000 lignes par import");
                int number = rows.size() + 2;
                var fields = parse(line, number);
                if (fields.size() != header.size())
                    throw new FileImportException("Nombre de colonnes incorrect à la ligne " + number);
                try {
                    rows.add(convert.apply(fields));
                } catch (ValidationException | IllegalArgumentException ex) {
                    throw new FileImportException("Valeur incorrecte à la ligne " + number, ex);
                }
            }
            if (rows.isEmpty()) throw new FileImportException("Le fichier ne contient aucune donnée");
            return List.copyOf(rows);
        };
    }

    public static List<String> parse(String line, int number) throws FileImportException {
        if (line.length() > MAX_LINE || line.indexOf('\uFFFD') >= 0)
            throw new FileImportException("Ligne trop longue ou encodage incorrect à la ligne " + number);
        var fields = new ArrayList<String>();
        int position = 0;
        do {
            var field = new StringBuilder();
            boolean quoted = position < line.length() && line.charAt(position) == '"';
            if (quoted) position++;
            while (position < line.length()) {
                char c = line.charAt(position);
                if (!quoted && c == ',') break;
                position++;
                if (c != '"') {
                    field.append(c);
                } else if (!quoted) {
                    throw new FileImportException("Guillemet inattendu à la ligne " + number);
                } else if (position < line.length() && line.charAt(position) == '"') {
                    field.append('"');
                    position++;
                } else {
                    quoted = false;
                    break;
                }
            }
            if (quoted || (position < line.length() && line.charAt(position) != ','))
                throw new FileImportException("Champ mal délimité à la ligne " + number);
            fields.add(field.toString());
            position++;
        } while (position <= line.length());
        return fields;
    }

    public static void row(BufferedWriter out, Object... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i != 0) out.write(',');
            Object value = values[i];
            String cell = value instanceof BigDecimal n ? n.toPlainString() : value.toString();
            // Empêcher le tableur de traiter du texte comme une formule.
            String trimmed = cell.stripLeading();
            if (value instanceof String && !trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                cell = "'" + cell;
            if (cell.indexOf(',') >= 0 || cell.indexOf('"') >= 0 || cell.indexOf('\n') >= 0 || cell.indexOf('\r') >= 0)
                out.write("\"" + cell.replace("\"", "\"\"") + "\"");
            else out.write(cell);
        }
        out.write("\r\n");
    }

    public static <T> FileExporter<List<T>> exporter(String[] header, Function<? super T, Object[]> columns) {
        return (items, out) -> {
            row(out, (Object[]) header);
            for (T item : items) row(out, columns.apply(item));
        };
    }
}
