package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class CubeFileTest {

    // A 2-step identity table, red changing fastest.
    private static final String IDENTITY = """
            0 0 0
            1 0 0
            0 1 0
            1 1 0
            0 0 1
            1 0 1
            0 1 1
            1 1 1
            """;

    private static CubeFile.Table read(String text) throws IOException {
        return CubeFile.read(new StringReader(text), "Teal Orange.cube");
    }

    @Test
    void readsHeaderCommentsAndValuesInFileOrder() throws IOException {
        CubeFile.Table table = read("# made by hand\nTITLE \"Film look\"\nLUT_3D_SIZE 2\n\n" + IDENTITY);

        assertEquals("Film look", table.title());
        assertEquals(2, table.size());
        assertEquals(24, table.values().length);
        assertArrayEquals(new float[] {1, 0, 0}, new float[] {table.values()[3], table.values()[4], table.values()[5]});
        assertArrayEquals(new float[] {0, 0, 0}, table.domainMin());
        assertArrayEquals(new float[] {1, 1, 1}, table.domainMax());
    }

    @Test
    void namesUntitledTablesAfterTheFile() throws IOException {
        assertEquals("Teal Orange", read("LUT_3D_SIZE 2\n" + IDENTITY).title());
    }

    @Test
    void readsBothWaysOfGivingTheInputRange() throws IOException {
        CubeFile.Table domain = read("DOMAIN_MIN 0 0 0\nDOMAIN_MAX 2 2 2\nLUT_3D_SIZE 2\n" + IDENTITY);
        CubeFile.Table range = read("LUT_3D_INPUT_RANGE -0.5 1.5\nLUT_3D_SIZE 2\n" + IDENTITY);

        assertArrayEquals(new float[] {2, 2, 2}, domain.domainMax());
        assertArrayEquals(new float[] {-0.5f, -0.5f, -0.5f}, range.domainMin());
        assertArrayEquals(new float[] {1.5f, 1.5f, 1.5f}, range.domainMax());
    }

    @Test
    void refusesTablesThatAreShortLongOrOneDimensional() {
        String shortTable = "LUT_3D_SIZE 2\n0 0 0\n1 0 0\n";
        IOException tooShort = assertThrows(IOException.class, () -> read(shortTable));
        assertTrue(tooShort.getMessage().contains("2 of 8"));
        assertThrows(IOException.class, () -> read("LUT_3D_SIZE 2\n" + IDENTITY + "1 1 1\n"));
        assertThrows(IOException.class, () -> read("LUT_1D_SIZE 2\n0 0 0\n1 1 1\n"));
        assertThrows(IOException.class, () -> read(IDENTITY));
    }

    @Test
    void refusesHugeOrBrokenTables() {
        assertThrows(IOException.class, () -> read("LUT_3D_SIZE 256\n"));
        assertThrows(IOException.class, () -> read("LUT_3D_SIZE 2\n0 0\n"));
        assertThrows(IOException.class, () -> read("LUT_3D_SIZE 2\n0 0 zero\n"));
        assertThrows(IOException.class, () -> read("DOMAIN_MIN 1 1 1\nDOMAIN_MAX 0 0 0\nLUT_3D_SIZE 2\n" + IDENTITY));
    }
}
