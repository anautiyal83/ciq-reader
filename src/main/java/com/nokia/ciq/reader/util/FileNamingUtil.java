package com.nokia.ciq.reader.util;

/**
 * Generates consistent file names for CIQ JSON output files.
 *
 * Convention: {NODE_TYPE}_{ACTIVITY}_{suffix}.json
 */
public class FileNamingUtil {

    private FileNamingUtil() {}

    /**
     * Returns the file name for the index JSON.
     * Example: "SBC_FIXED_LINE_CONFIGURATION_index.json"
     */
    public static String indexFileName(String nodeType, String activity) {
        return prefix(nodeType, activity) + "index.json";
    }

    /**
     * Returns the file name for a sheet's JSON.
     * Example: "SBC_FIXED_LINE_CONFIGURATION_CRFTargetList.json"
     */
    public static String sheetFileName(String nodeType, String activity, String sheetName) {
        return prefix(nodeType, activity) + sheetName + ".json";
    }

    /** Returns the common file name prefix, e.g. "SBC_FIXED_LINE_CONFIGURATION_". */
    public static String sheetFilePrefix(String nodeType, String activity) {
        return prefix(nodeType, activity);
    }

    private static String prefix(String nodeType, String activity) {
        return nodeType.toUpperCase() + "_" + activity.toUpperCase() + "_";
    }
}
