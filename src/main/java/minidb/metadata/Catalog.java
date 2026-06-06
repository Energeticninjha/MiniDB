package minidb.metadata;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

/**
 * System Catalog.
 * CS Concept: System Catalog / Information Schema.
 * A database needs a way to store metadata about tables, schemas, and indices so they persist across restarts.
 * Here, we use a separate file ("catalog.meta") to serialize table metadata.
 */
public class Catalog {
    private final Map<String, TableMetadata> tables;
    private final String catalogFilePath;

    public Catalog(String catalogFilePath) {
        this.tables = new HashMap<>();
        this.catalogFilePath = catalogFilePath;
        loadCatalog();
    }

    /**
     * Adds a new table to the catalog and saves to disk.
     */
    public void addTable(TableMetadata metadata) {
        if (tables.containsKey(metadata.getTableName().toLowerCase())) {
            throw new IllegalArgumentException("Table already exists: " + metadata.getTableName());
        }
        tables.put(metadata.getTableName().toLowerCase(), metadata);
        saveCatalog();
    }

    /**
     * Retrieves table metadata by name.
     */
    public TableMetadata getTable(String tableName) {
        return tables.get(tableName.toLowerCase());
    }

    /**
     * Retrieves all tables.
     */
    public java.util.Collection<TableMetadata> getAllTables() {
        return tables.values();
    }

    /**
     * Returns true if a table exists.
     */
    public boolean tableExists(String tableName) {
        return tables.containsKey(tableName.toLowerCase());
    }

    /**
     * Updates an existing table's metadata (e.g., if the root page ID changes).
     */
    public void updateTable(TableMetadata metadata) {
        tables.put(metadata.getTableName().toLowerCase(), metadata);
        saveCatalog();
    }

    /**
     * Serializes the catalog to disk.
     */
    private void saveCatalog() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(catalogFilePath))) {
            oos.writeObject(tables);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save catalog to disk.", e);
        }
    }

    /**
     * Deserializes the catalog from disk if it exists.
     */
    @SuppressWarnings("unchecked")
    private void loadCatalog() {
        File file = new File(catalogFilePath);
        if (file.exists()) {
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(catalogFilePath))) {
                Map<String, TableMetadata> loadedTables = (Map<String, TableMetadata>) ois.readObject();
                tables.putAll(loadedTables);
            } catch (IOException | ClassNotFoundException e) {
                throw new RuntimeException("Failed to load catalog from disk.", e);
            }
        }
    }
}
