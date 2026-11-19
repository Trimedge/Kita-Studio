package com.kitastudio.io;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Reads 3D colour look-up tables in the .cube format (Adobe and DaVinci Resolve); see the wiki. */
public final class CubeFile {

    public static final String EXTENSION = ".cube";
    // 65 is the largest size editors usually write; bigger tables cost memory for no visible gain.
    public static final int MAX_SIZE = 65;

    /** {@code values} holds size³ RGB triples, red changing fastest, then green, then blue. */
    public record Table(String title, int size, float[] domainMin, float[] domainMax, float[] values) {
    }

    private CubeFile() {
    }

    public static Table read(File file) throws IOException {
        try (BufferedReader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return read(in, file.getName());
        }
    }

    static Table read(Reader source, String fileName) throws IOException {
        BufferedReader in = source instanceof BufferedReader buffered ? buffered : new BufferedReader(source);
        String title = fileName.toLowerCase().endsWith(EXTENSION)
                ? fileName.substring(0, fileName.length() - EXTENSION.length()) : fileName;
        int size = 0;
        float[] domainMin = {0, 0, 0};
        float[] domainMax = {1, 1, 1};
        float[] values = null;
        int filled = 0;
        String line;
        int lineNumber = 0;
        while ((line = in.readLine()) != null) {
            lineNumber++;
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] words = trimmed.split("\\s+");
            String keyword = words[0];
            if (Character.isLetter(keyword.charAt(0))) {
                if (values != null && filled > 0) {
                    throw problem(fileName, lineNumber, "settings after the table");
                }
                switch (keyword) {
                    case "TITLE" -> title = titleOf(trimmed, title);
                    case "LUT_3D_SIZE" -> {
                        size = (int) number(words, 1, fileName, lineNumber);
                        if (size < 2 || size > MAX_SIZE) {
                            throw new IOException(fileName + ": tables from 2 to " + MAX_SIZE
                                    + " steps a side are supported, this one has " + size);
                        }
                        values = new float[size * size * size * 3];
                    }
                    case "LUT_1D_SIZE" -> throw new IOException(fileName
                            + " is a 1D LUT; only 3D LUTs (LUT_3D_SIZE) are supported");
                    case "DOMAIN_MIN" -> domainMin = triple(words, fileName, lineNumber);
                    case "DOMAIN_MAX" -> domainMax = triple(words, fileName, lineNumber);
                    case "LUT_3D_INPUT_RANGE" -> {
                        float low = number(words, 1, fileName, lineNumber);
                        float high = number(words, 2, fileName, lineNumber);
                        domainMin = new float[] {low, low, low};
                        domainMax = new float[] {high, high, high};
                    }
                    // Other keywords (LUT_1D_INPUT_RANGE, vendor extras) do not change a 3D table.
                    default -> {
                    }
                }
                continue;
            }
            if (values == null) {
                throw problem(fileName, lineNumber, "colour values before LUT_3D_SIZE");
            }
            if (filled == values.length) {
                throw problem(fileName, lineNumber, "more than " + size + "\u00B3 colour values");
            }
            float[] rgb = triple(words, 0, fileName, lineNumber);
            System.arraycopy(rgb, 0, values, filled, 3);
            filled += 3;
        }
        if (values == null) {
            throw new IOException(fileName + " has no LUT_3D_SIZE line, so it is not a 3D LUT");
        }
        if (filled != values.length) {
            throw new IOException(fileName + " ends early: " + filled / 3 + " of " + values.length / 3
                    + " colour values");
        }
        for (int i = 0; i < 3; i++) {
            if (!(domainMax[i] > domainMin[i])) {
                throw new IOException(fileName + ": DOMAIN_MAX must be above DOMAIN_MIN");
            }
        }
        return new Table(title, size, domainMin, domainMax, values);
    }

    private static String titleOf(String line, String fallback) {
        int open = line.indexOf('"');
        int close = line.lastIndexOf('"');
        String title = open >= 0 && close > open ? line.substring(open + 1, close) : line.substring(5).strip();
        return title.isBlank() ? fallback : title;
    }

    private static float[] triple(String[] words, String fileName, int lineNumber) throws IOException {
        return triple(words, 1, fileName, lineNumber);
    }

    private static float[] triple(String[] words, int from, String fileName, int lineNumber) throws IOException {
        if (words.length != from + 3) {
            throw problem(fileName, lineNumber, "expected three numbers, found " + Arrays.toString(words));
        }
        return new float[] {number(words, from, fileName, lineNumber), number(words, from + 1, fileName, lineNumber),
                number(words, from + 2, fileName, lineNumber)};
    }

    private static float number(String[] words, int index, String fileName, int lineNumber) throws IOException {
        if (index >= words.length) {
            throw problem(fileName, lineNumber, "a number is missing");
        }
        try {
            float value = Float.parseFloat(words[index]);
            if (!Float.isFinite(value)) {
                throw problem(fileName, lineNumber, "not a usable number: " + words[index]);
            }
            return value;
        } catch (NumberFormatException e) {
            throw problem(fileName, lineNumber, "not a number: " + words[index]);
        }
    }

    private static IOException problem(String fileName, int lineNumber, String what) {
        return new IOException(fileName + ", line " + lineNumber + ": " + what);
    }
}
