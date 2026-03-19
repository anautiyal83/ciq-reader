package com.nokia.ciq.reader.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nokia.ciq.reader.model.CiqIndex;
import com.nokia.ciq.reader.model.CiqSheet;
import com.nokia.ciq.reader.util.FileNamingUtil;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link CiqDataStore} backed by the JSON files written by {@link com.nokia.ciq.reader.ExcelCiqReader}.
 */
public class JsonFileCiqDataStore implements CiqDataStore {

    private final String outputDir;
    private final String nodeType;
    private final String activity;
    private final ObjectMapper mapper;

    public JsonFileCiqDataStore(String outputDir, String nodeType, String activity) {
        this.outputDir = outputDir;
        this.nodeType  = nodeType;
        this.activity  = activity;
        this.mapper    = new ObjectMapper();
    }

    @Override
    public CiqIndex getIndex() throws IOException {
        File file = indexFile();
        if (!file.exists()) {
            throw new IOException("Index file not found: " + file.getAbsolutePath());
        }
        return mapper.readValue(file, CiqIndex.class);
    }

    @Override
    public CiqSheet getSheet(String sheetName) throws IOException {
        File file = sheetFile(sheetName);
        if (!file.exists()) return null;
        return mapper.readValue(file, CiqSheet.class);
    }

    @Override
    public List<String> getAvailableSheets() {
        List<String> names = new ArrayList<>();
        File dir = new File(outputDir);
        if (!dir.exists()) return names;

        File[] files = dir.listFiles();
        if (files == null) return names;

        String prefix    = FileNamingUtil.sheetFilePrefix(nodeType, activity);
        String indexName = FileNamingUtil.indexFileName(nodeType, activity);

        for (File f : files) {
            String fname = f.getName();
            if (fname.equals(indexName)) continue;           // skip index file
            if (fname.startsWith(prefix) && fname.endsWith(".json")) {
                // strip leading prefix and trailing ".json" to get sheet name
                String sheetName = fname.substring(prefix.length(), fname.length() - ".json".length());
                names.add(sheetName);
            }
        }
        return names;
    }

    private File indexFile() {
        return new File(outputDir, FileNamingUtil.indexFileName(nodeType, activity));
    }

    private File sheetFile(String sheetName) {
        return new File(outputDir, FileNamingUtil.sheetFileName(nodeType, activity, sheetName));
    }
}
