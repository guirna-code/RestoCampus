package com.restocampus.interfaces;

import com.restocampus.exceptions.FileImportException;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.List;

@FunctionalInterface
public interface FileImporter<T> {
    List<T> read(BufferedReader input) throws IOException, FileImportException;
}
