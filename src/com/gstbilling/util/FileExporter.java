package com.gstbilling.util;

import com.gstbilling.exception.StorageException;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** File handling helpers (java.nio): write CSV / text files and read text files. */
public final class FileExporter {

    private FileExporter() { }

    public static void writeCsv(Path file, List<String[]> rows) throws StorageException {
        try {
            createParentFolder(file);
            try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                for (String[] row : rows) {
                    StringBuilder line = new StringBuilder();
                    for (int i = 0; i < row.length; i++) {
                        if (i > 0) {
                            line.append(',');
                        }
                        line.append(escape(row[i]));
                    }
                    w.write(line.toString());
                    w.newLine();
                }
            }
        } catch (IOException e) {
            throw new StorageException("Could not write file " + file, e);
        }
    }

    public static void writeText(Path file, String text) throws StorageException {
        try {
            createParentFolder(file);
            Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new StorageException("Could not write file " + file, e);
        }
    }

    public static List<String> readLines(Path file) throws StorageException {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Could not read file " + file, e);
        }
    }

    private static void createParentFolder(Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    /** CSV rule: wrap in quotes if the value has a comma, quote or newline; double any quote. */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
