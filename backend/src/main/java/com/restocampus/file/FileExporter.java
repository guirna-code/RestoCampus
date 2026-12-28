package com.restocampus.file;

import java.io.BufferedWriter;
import java.io.IOException;

@FunctionalInterface
public interface FileExporter<T> {
    void write(T data, BufferedWriter output) throws IOException;
}
