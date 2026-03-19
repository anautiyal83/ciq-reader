package com.nokia.ciq.reader;

import com.nokia.ciq.reader.model.CiqIndex;
import com.nokia.ciq.reader.model.CiqRow;
import com.nokia.ciq.reader.model.CiqSheet;
import com.nokia.ciq.reader.store.CiqDataStore;
import com.nokia.ciq.reader.store.JsonFileCiqDataStore;
import org.junit.Before;
import org.junit.Test;

import java.io.File;

import static org.junit.Assert.*;

public class ExcelCiqReaderTest {

    // Update this path to the actual CIQ file location
    private static final String CIQ_FILE = "C:/Users/DELL/Desktop/SBC-Usecase-96FixedLineconfig/96_Fixed line configuration in SBC_CIQ.xlsx";
    private static final String OUTPUT_DIR = "target/ciq-output-test";
    private static final String NODE_TYPE = "SBC";
    private static final String ACTIVITY = "FIXED_LINE_CONFIGURATION";

    @Before
    public void setUp() {
        // Skip test if CIQ file is not available (CI environment)
        org.junit.Assume.assumeTrue("CIQ file not found", new File(CIQ_FILE).exists());
        CiqReadResult result = new ExcelCiqReader().read(CIQ_FILE, OUTPUT_DIR, NODE_TYPE, ACTIVITY);
        assertTrue("CIQ read failed: " + result.getError(), result.isSuccess());
        System.out.println("setUp: " + result.getMessage());
    }

    @Test
    public void testIndexWritten() throws Exception {
        CiqDataStore store = new JsonFileCiqDataStore(OUTPUT_DIR, NODE_TYPE, ACTIVITY);
        CiqIndex index = store.getIndex();

        assertNotNull(index);
        assertEquals(NODE_TYPE, index.getNodeType());
        assertEquals(ACTIVITY, index.getActivity());
        assertFalse("Index should have node entries", index.getEntries().isEmpty());
        assertFalse("Index should have tables", index.getAllTables().isEmpty());
        assertFalse("NIAM mapping should be populated", index.getNiamMapping().isEmpty());

        System.out.println("Node entries: " + index.getEntries().size());
        System.out.println("Tables: " + index.getAllTables());
        System.out.println("NIAM: " + index.getNiamMapping());
    }

    @Test
    public void testCrfTargetListSheet() throws Exception {
        CiqDataStore store = new JsonFileCiqDataStore(OUTPUT_DIR, NODE_TYPE, ACTIVITY);
        CiqSheet sheet = store.getSheet("CRFTargetList");

        assertNotNull("CRFTargetList sheet should exist", sheet);
        assertFalse("CRFTargetList should have rows", sheet.getRows().isEmpty());
        assertTrue("Columns should include 'Node'", sheet.getColumns().contains("Node"));
        assertTrue("Columns should include 'Action'", sheet.getColumns().contains("Action"));

        System.out.println("CRFTargetList columns: " + sheet.getColumns());
        for (CiqRow row : sheet.getRows()) {
            System.out.println("  Row " + row.getRowNumber() + ": Node=" + row.get("Node")
                    + " Action=" + row.get("Action")
                    + " ID=" + row.get("ID"));
        }
    }

    @Test
    public void testAvailableSheets() throws Exception {
        CiqDataStore store = new JsonFileCiqDataStore(OUTPUT_DIR, NODE_TYPE, ACTIVITY);
        java.util.List<String> sheets = store.getAvailableSheets();
        assertFalse("Should have available sheets", sheets.isEmpty());
        System.out.println("Available sheets: " + sheets);
    }
}
