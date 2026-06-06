package minidb.metadata;

import java.io.Serializable;

/**
 * Holds all metadata for a specific table.
 * CS Concept: Data Dictionary / Catalog Entry.
 * The catalog stores metadata (TableMetadata) to map logical table names 
 * to their physical structures (like the root page ID for B+Tree).
 */
public class TableMetadata implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String tableName;
    private final Schema schema;
    
    // Physical storage pointers
    private int rootPageId; // The page ID of the root node of the B+Tree index
    private int firstDataPageId; // The page ID of the first data page (heap file) if applicable

    public TableMetadata(String tableName, Schema schema, int rootPageId) {
        this.tableName = tableName;
        this.schema = schema;
        this.rootPageId = rootPageId;
        this.firstDataPageId = -1; // Initialize later
    }

    public String getTableName() { return tableName; }
    public Schema getSchema() { return schema; }
    public int getRootPageId() { return rootPageId; }
    
    public void setRootPageId(int rootPageId) { 
        this.rootPageId = rootPageId; 
    }

    public int getFirstDataPageId() { return firstDataPageId; }
    public void setFirstDataPageId(int firstDataPageId) {
        this.firstDataPageId = firstDataPageId;
    }
}
