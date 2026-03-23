# CIQ Reader — User Manual

## Table of Contents

1. [Overview](#1-overview)
2. [Prerequisites](#2-prerequisites)
3. [Installation](#3-installation)
4. [Input: CIQ Excel File Structure](#4-input-ciq-excel-file-structure)
5. [Output: JSON Files](#5-output-json-files)
6. [CLI Usage](#6-cli-usage)
7. [Library Usage (Java API)](#7-library-usage-java-api)
8. [Understanding the Result Object](#8-understanding-the-result-object)
9. [Reading the JSON Output (CiqDataStore API)](#9-reading-the-json-output-ciqdatastore-api)
10. [Troubleshooting](#10-troubleshooting)

---

## 1. Overview

**CIQ Reader** is a Java utility that reads Nokia SBC Configuration Information Questionnaire (CIQ) Excel files (`.xlsx`) and converts them into structured JSON files for downstream processing by tools such as `mop-generator-utility`.

### Pipeline

```
CIQ Excel (.xlsx)
       │
       ▼
  ciq-reader
       │
       ├── {NODE_TYPE}_{ACTIVITY}_index.json        ← node/table mapping + NIAM IDs
       ├── {NODE_TYPE}_{ACTIVITY}_{Table1}.json      ← data rows for Table1
       ├── {NODE_TYPE}_{ACTIVITY}_{Table2}.json      ← data rows for Table2
       └── ...
       │
       ▼
  mop-generator-utility  (reads JSON, generates MOP file)
```

### Two ways to use

| Mode | Use case |
|------|----------|
| **CLI** (fat JAR) | Run from command line / scripts |
| **Java API** (library JAR) | Embed in another Java project |

---

## 2. Prerequisites

| Requirement | Version |
|-------------|---------|
| Java | 8 or higher |
| Maven | 3.6+ (for building / library use) |
| CIQ Excel file | `.xlsx` format (Nokia SBC CIQ) |

---

## 3. Installation

### Option A — Build from source

```bash
cd ciq-reader
mvn clean install
```

This produces two JARs in `target/` and installs the library JAR to your local Maven repository:

| File | Purpose |
|------|---------|
| `ciq-reader-1.0.0.jar` | Thin library JAR — use as Maven dependency |
| `ciq-reader-1.0.0-cli.jar` | Fat runnable JAR — use from command line |

### Option B — Add as Maven dependency (library use)

After building, add to your project's `pom.xml`:

```xml
<dependency>
    <groupId>com.nokia</groupId>
    <artifactId>ciq-reader</artifactId>
    <version>1.0.0</version>
</dependency>
```

---

## 4. Input: CIQ Excel File Structure

The CIQ Reader expects an `.xlsx` workbook with the following sheets:

### 4.1 `Node_ID` sheet

Maps each node name to its NIAM login ID.

| Column | Description | Example |
|--------|-------------|---------|
| `Node` | Node name as used in data sheets | `SBC-1` |
| `NIAM` | NIAM login ID for that node | `SBC-NIAM-1` |

> The reader scans the first 10 rows to locate the header row automatically.

### 4.2 `Index` sheet

Maps each (Node, CRGroup) combination to the table selected for that change request row.

| Column | Description | Example |
|--------|-------------|---------|
| `Node` | Node name | `SBC-1` |
| `CRGroup` | Change request group | `CR1` |
| `Tables` | The **one** table selected for this row (dropdown) | `CRFTargetList` |

**Row-per-table design:** Each row in the Index sheet selects exactly **one** table from the dropdown for a given (Node, CRGroup). Multiple rows with the same (Node, CRGroup) accumulate into a single entry whose `tables` list contains all selected tables.

```
Node   | CRGroup | Tables
-------|---------|---------------------------
SBC-1  | CR1     | CRFTargetList          ← row selects one table
SBC-1  | CR1     | PeeringSDPProfileTable ← another row, same group
SBC-1  | CR2     | ServiceProfileTable    ← different CRGroup → separate entry
SBC-2  | CR1     | IbcfTrunkGroupTable
```

> **Important — catalog column:** The Index sheet may contain a second column also labelled `Tables` (separated from the main columns by blank columns). This is a **dropdown catalog** column for visual reference only and is **not** read as a selection. Only the first `Tables` column is used.

### 4.3 Data sheets (one per table)

Each table listed in the `Index` sheet must have a corresponding Excel sheet.

**Required control columns** (located by scanning for the header row):

| Column | Description | Values |
|--------|-------------|--------|
| `Node` | Target node name | e.g. `SBC-1` |
| `Action` | Operation type | `CREATE`, `MODIFY`, `DELETE` |
| `ActionKey` | Targeted field/sub-table for MODIFY | e.g. `Record.CRFTargetListEntry` |
| `SubAction` | Sub-table operation for MODIFY | `ADD`, `MOD`, `DEL` |
| `ID` | Groups multiple rows into one record | e.g. `1` |
| `NAME` | Human-readable record label | e.g. `CRF Target List 1` |

**Data columns** follow one of two naming conventions:

| Pattern | Meaning | XML output |
|---------|---------|------------|
| `Record.FIELD_NAME` | Depth-1 field directly inside `<Record>` | `<FIELD_NAME>value</FIELD_NAME>` |
| `Record.SubTable.FIELD_NAME` | Depth-2 field inside a sub-table | `<SubTable><FIELD_NAME>value</FIELD_NAME></SubTable>` |

**Example columns for `CRFTargetList`:**

```
Node  Action  ActionKey  SubAction  ID  NAME
Record.TARGET_LIST_ID
Record.DESCRIPTION
Record.LOCATION
Record.TARGET_TYPE
Record.TARGET_LIST_SELECTION_OPTION
Record.CRFTargetListEntry.TARGET_ID
Record.CRFTargetListEntry.VN_ID
Record.CRFTargetListEntry.TG_ID
Record.CRFTargetListEntry.ORDER
Record.CRFTargetListEntry.PRIORITY
Record.CRFTargetListEntry.WEIGHT
Record.CRFTargetListEntry.COST_TBL_INDEX
```

> **Note:** Excel sheet names are limited to 31 characters. If a table name is longer, the reader automatically finds the sheet by prefix matching.

---

## 5. Output: JSON Files

### 5.1 Index file — `{NODE_TYPE}_{ACTIVITY}_index.json`

**Example:** `SBC_FIXED_LINE_CONFIGURATION_index.json`

```json
{
  "nodeType": "SBC",
  "activity": "FIXED_LINE_CONFIGURATION",
  "entries": [
    { "node": "SBC-1", "crGroup": "CR1", "tables": ["CRFTargetList", "PeeringSDPProfileTable", "PFEDPortTable"] },
    { "node": "SBC-1", "crGroup": "CR2", "tables": ["BorderGatewayPublishedRealmTable", "ServiceProfileTable"] },
    { "node": "SBC-2", "crGroup": "CR1", "tables": ["IbcfTrunkGroupTable", "CRFDATable"] },
    { "node": "SBC-3", "crGroup": "CR1", "tables": ["CRFRoutePlan", "CRFTreatment"] }
  ],
  "niamMapping": {
    "SBC-1": "SBC-NIAM-1",
    "SBC-2": "SBC-NIAM-2",
    "SBC-3": "SBC-NIAM-3"
  }
}
```

| Field | Description |
|-------|-------------|
| `nodeType` | Node type passed at runtime (e.g. `SBC`) |
| `activity` | Activity name passed at runtime |
| `entries` | One entry per unique (Node, CRGroup) pair; rows with the same pair are merged |
| `entries[].tables` | Ordered list of tables selected for that node/group (one per Index row) |
| `niamMapping` | Node name → NIAM login ID from Node_ID sheet |

### 5.2 Table file — `{NODE_TYPE}_{ACTIVITY}_{TableName}.json`

**Example:** `SBC_FIXED_LINE_CONFIGURATION_CRFTargetList.json`

```json
{
  "sheetName": "CRFTargetList",
  "columns": ["Node", "Action", "ActionKey", "SubAction", "ID", "NAME",
               "Record.TARGET_LIST_ID", "Record.DESCRIPTION", ...],
  "rows": [
    {
      "rowNumber": 2,
      "data": {
        "Node": "SBC-1",
        "Action": "CREATE",
        "ActionKey": null,
        "SubAction": null,
        "ID": "1",
        "NAME": "CRF Target List 1",
        "Record.TARGET_LIST_ID": "100",
        "Record.DESCRIPTION": "ingressTarget",
        "Record.CRFTargetListEntry.TG_ID": "1",
        ...
      }
    }
  ]
}
```

| Field | Description |
|-------|-------------|
| `sheetName` | Logical table name (matches Index sheet) |
| `columns` | Ordered list of all header columns from the Excel sheet |
| `rows[].rowNumber` | 1-based Excel row number (useful for tracing errors back to source) |
| `rows[].data` | Column name → cell value map; `null` means the cell was blank |

---

## 6. CLI Usage

Use the fat JAR (`ciq-reader-1.0.0-cli.jar`) to run from the command line.

### Syntax

```bash
java -jar ciq-reader-1.0.0-cli.jar \
  --ciq     <path-to-ciq.xlsx> \
  --output  <output-directory> \
  --node-type <NODE_TYPE> \
  --activity  <ACTIVITY_NAME>
```

### Parameters

| Parameter | Required | Description | Example |
|-----------|----------|-------------|---------|
| `--ciq` | Yes | Path to the CIQ Excel file | `C:/data/SBC_CIQ.xlsx` |
| `--output` | Yes | Directory to write JSON files (created if absent) | `C:/data/json-out` |
| `--node-type` | Yes | Node type identifier | `SBC` |
| `--activity` | Yes | Activity name | `FIXED_LINE_CONFIGURATION` |
| `--help` / `-h` | No | Print usage and exit | |

### Example

```bash
java -jar ciq-reader-1.0.0-cli.jar \
  --ciq     "C:/Nokia/CIQ/96_Fixed_line_configuration_SBC_CIQ.xlsx" \
  --output  "C:/Nokia/json-out" \
  --node-type SBC \
  --activity  FIXED_LINE_CONFIGURATION
```

### Output on success

```
SUCCESS: Sheets read: 16, Total rows: 45, JSON files created: 17
(SBC_FIXED_LINE_CONFIGURATION_index.json,
 SBC_FIXED_LINE_CONFIGURATION_CRFTargetList.json, ...)
Nodes: 3
```

### Output on failure

```
FAILED: <error description>
```

### Exit codes

| Code | Meaning |
|------|---------|
| `0` | Success |
| `1` | Failure (missing args, file not found, parse error, etc.) |

---

## 7. Library Usage (Java API)

Add the dependency (see [Section 3](#3-installation)) and use `ExcelCiqReader` directly.

### 7.1 Basic usage

```java
import com.nokia.ciq.reader.ExcelCiqReader;
import com.nokia.ciq.reader.CiqReadResult;

ExcelCiqReader reader = new ExcelCiqReader();

CiqReadResult result = reader.read(
    "C:/Nokia/CIQ/SBC_CIQ.xlsx",   // ciqFilePath
    "C:/Nokia/json-out",            // outputDir
    "SBC",                          // nodeType
    "FIXED_LINE_CONFIGURATION"      // activity
);

if (result.isSuccess()) {
    System.out.println(result.getMessage());
    // proceed to read JSON output via CiqDataStore
} else {
    System.err.println("CIQ read failed: " + result.getError());
}
```

### 7.2 Reading the generated JSON output

```java
import com.nokia.ciq.reader.store.CiqDataStore;
import com.nokia.ciq.reader.store.JsonFileCiqDataStore;
import com.nokia.ciq.reader.model.CiqIndex;
import com.nokia.ciq.reader.model.CiqSheet;
import com.nokia.ciq.reader.model.CiqRow;

CiqDataStore store = new JsonFileCiqDataStore(
    "C:/Nokia/json-out",
    "SBC",
    "FIXED_LINE_CONFIGURATION"
);

// Load index
CiqIndex index = store.getIndex();
System.out.println("Tables: " + index.getAllTables());
System.out.println("NIAM:   " + index.getNiamMapping());

// Load a specific table sheet
CiqSheet sheet = store.getSheet("CRFTargetList");
for (CiqRow row : sheet.getRows()) {
    String node   = row.get("Node");
    String action = row.get("Action");
    String id     = row.get("ID");
    String tlId   = row.get("Record.TARGET_LIST_ID");
    System.out.printf("Node=%-8s Action=%-8s ID=%s TARGET_LIST_ID=%s%n",
                      node, action, id, tlId);
}
```

### 7.3 Listing all available table sheets

```java
List<String> sheets = store.getAvailableSheets();
// Returns all table names that have a corresponding JSON file in the output dir
```

---

## 8. Understanding the Result Object

`CiqReadResult` captures the full outcome of a read operation — no exceptions are thrown.

| Field | Type | Description |
|-------|------|-------------|
| `getStatus()` | `Status` enum | `SUCCESS` or `FAILED` |
| `isSuccess()` | `boolean` | Convenience method: `status == SUCCESS` |
| `getMessage()` | `String` | Present on SUCCESS — summary of what was processed |
| `getError()` | `String` | Present on FAILED — error description |

### Success message format

```
Sheets read: 16, Total rows: 45, JSON files created: 17
(SBC_FIXED_LINE_CONFIGURATION_index.json,
 SBC_FIXED_LINE_CONFIGURATION_CRFTargetList.json, ...),
Nodes: 3
```

| Part | Meaning |
|------|---------|
| `Sheets read` | Number of Excel data sheets successfully processed |
| `Total rows` | Sum of data rows across all sheets |
| `JSON files created` | Number of JSON files written (sheets + 1 index) |
| File list | Names of every JSON file written |
| `Nodes` | Number of entries in the NIAM mapping |
| `Sheets not found (skipped)` | Shown only if any table listed in the Index had no matching sheet |

### Failure scenarios

| Scenario | Example error |
|----------|---------------|
| Output directory cannot be created | `Cannot create output directory: /read-only/path` |
| CIQ file not found | `<path> (No such file or directory)` |
| File is not a valid `.xlsx` | `Your InputStream was neither an OLE2 stream, nor an OOXML stream` |
| Corrupted workbook | POI-level exception message |

---

## 9. Reading the JSON Output (CiqDataStore API)

`CiqDataStore` (implemented by `JsonFileCiqDataStore`) provides lazy, on-demand access to the JSON output. Only the file you request is loaded at a time — no full dataset stays in memory.

### API summary

```java
CiqDataStore store = new JsonFileCiqDataStore(outputDir, nodeType, activity);

CiqIndex          index  = store.getIndex();              // loads index JSON
CiqSheet          sheet  = store.getSheet("TableName");   // loads one table JSON (null if not found)
List<String>      names  = store.getAvailableSheets();    // lists all table JSON files present
```

### `CiqIndex` fields

```java
index.getNodeType()       // "SBC"
index.getActivity()       // "FIXED_LINE_CONFIGURATION"
index.getEntries()        // List<NodeEntry>: node + crGroup + tables[]
index.getNiamMapping()    // Map<String, String>: nodeName → niamId
index.getAllTables()       // List<String>: all unique table names (order preserved)
```

### `CiqSheet` fields

```java
sheet.getSheetName()      // "CRFTargetList"
sheet.getColumns()        // List<String>: ordered column names
sheet.getRows()           // List<CiqRow>: data rows
```

### `CiqRow` fields

```java
row.getRowNumber()        // int: 1-based Excel row number
row.getData()             // Map<String, String>: column → value (null = blank cell)
row.get("Node")           // convenience shorthand for getData().get("Node")
```

---

## 10. Troubleshooting

| Symptom | Cause | Fix |
|---------|-------|-----|
| `FAILED: ... No such file or directory` | CIQ file path is wrong | Check the `--ciq` path |
| `Sheets not found (skipped): [TableX]` | Excel sheet name doesn't match the table name in Index | Verify the sheet tab name in Excel; check for 31-char truncation |
| Index has 0 tables | `Index` sheet header not found within first 10 rows | Ensure the Index sheet has `Node`, `CRGroup`, `Tables` columns in the first 10 rows |
| NIAM mapping is empty | `Node_ID` sheet missing or header not found | Ensure `Node_ID` sheet exists with `Node` and `NIAM` column headers |
| Rows missing from output | Blank rows between data rows | Expected — blank rows are skipped automatically |
| Index has fewer entries than expected | Rows with blank (Node, CRGroup) are skipped | Fill in the Node and CRGroup columns for every row in the Index sheet |
| A table appears under the wrong node/CRGroup | Second `Tables` column (catalog column) was read | Expected to be fixed automatically — only the first `Tables` column is used |
| Numeric values appear as decimals (e.g. `1.0`) | Cell formatted as numeric with decimal | Not expected — the reader converts whole numbers to integers automatically; check for formula cells |
| `OutOfMemoryError` | Very large CIQ file | Increase JVM heap: `java -Xmx512m -jar ciq-reader-1.0.0-cli.jar ...` |
| `Apache POI version conflict detected` | Consuming app has an older Apache POI on its classpath | See section below |

---

### Apache POI Version Conflict

**Error message:**
```
Apache POI version conflict detected. ciq-reader requires poi-ooxml 5.x but an older version
is present on the classpath.
```
or the raw JVM error:
```
General error: org.apache.poi.ss.usermodel.Cell.getCellType()Lorg/apache/poi/ss/usermodel/CellType;
```

**Cause:** `ciq-reader` is compiled against Apache POI 5.x, which changed `getCellType()` from
returning `int` (POI 3.x) to returning a `CellType` enum (POI 4.x+). If your application has an
older POI jar on the classpath, a `NoSuchMethodError` occurs at runtime.

**Fix for Maven projects:**

Exclude the old POI from whichever dependency brings it in, and declare POI 5.2.5 explicitly:

```xml
<dependency>
    <groupId>com.nokia</groupId>
    <artifactId>ciq-reader</artifactId>
    <version>1.0.0</version>
    <exclusions>
        <exclusion>
            <groupId>org.apache.poi</groupId>
            <artifactId>poi</artifactId>
        </exclusion>
        <exclusion>
            <groupId>org.apache.poi</groupId>
            <artifactId>poi-ooxml</artifactId>
        </exclusion>
    </exclusions>
</dependency>

<!-- Explicit POI 5.x required by ciq-reader -->
<dependency>
    <groupId>org.apache.poi</groupId>
    <artifactId>poi-ooxml</artifactId>
    <version>5.2.5</version>
</dependency>
```

To find which dependency is pulling in the old POI, run:
```bash
mvn dependency:tree | grep poi
```

**Fix for non-Maven projects (jar on classpath):**

1. Remove all existing `poi*.jar` files from your application's `lib` folder.
2. Add the following jars (all version 5.2.5):
   - `poi-5.2.5.jar`
   - `poi-ooxml-5.2.5.jar`
   - `poi-ooxml-full-5.2.5.jar`
   - `xmlbeans-5.2.0.jar`
   - `commons-compress-1.26.1.jar`
   - `commons-io-2.15.1.jar`
   - `commons-collections4-4.4.jar`

**Alternative — use the CLI jar as a subprocess:**

If upgrading POI in your application is not possible, invoke ciq-reader as a subprocess using
the self-contained CLI jar, which bundles all its own dependencies:

```java
ProcessBuilder pb = new ProcessBuilder(
    "java", "-jar", "ciq-reader-1.0.0-cli.jar",
    "--file",      ciqFilePath,
    "--output",    outputDir,
    "--node-type", nodeType,
    "--activity",  activity
);
pb.redirectErrorStream(true);
Process process = pb.start();
int exitCode = process.waitFor();
// exitCode 0 = SUCCESS, 1 = FAILED
```
