package minidb.metadata;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class CatalogTest {

    private static final String CATALOG_FILE = "test_catalog.meta";
    private Catalog catalog;

    @BeforeEach
    void setUp() {
        File file = new File(CATALOG_FILE);
        if (file.exists()) {
            file.delete();
        }
        catalog = new Catalog(CATALOG_FILE);
    }

    @AfterEach
    void tearDown() {
        File file = new File(CATALOG_FILE);
        if (file.exists()) {
            file.delete();
        }
    }

    @Test
    void testAddAndRetrieveTable() {
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, true, false),
                new Column("name", DataType.VARCHAR, 50, false, false)
        ));

        TableMetadata metadata = new TableMetadata("users", schema, 5);
        catalog.addTable(metadata);

        assertTrue(catalog.tableExists("users"));
        assertTrue(catalog.tableExists("USERS")); // Case-insensitive

        TableMetadata retrieved = catalog.getTable("users");
        assertNotNull(retrieved);
        assertEquals("users", retrieved.getTableName());
        assertEquals(5, retrieved.getRootPageId());
        assertEquals(2, retrieved.getSchema().getColumnCount());
        assertEquals(DataType.VARCHAR, retrieved.getSchema().getColumn(1).getType());
    }

    @Test
    void testCatalogPersistence() {
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, true, false)
        ));
        TableMetadata metadata = new TableMetadata("products", schema, 10);
        catalog.addTable(metadata);

        // Create a new Catalog instance pointing to the same file to simulate a restart
        Catalog reloadedCatalog = new Catalog(CATALOG_FILE);
        
        assertTrue(reloadedCatalog.tableExists("products"));
        TableMetadata retrieved = reloadedCatalog.getTable("products");
        assertEquals(10, retrieved.getRootPageId());
        assertEquals("id", retrieved.getSchema().getColumn(0).getName());
    }
}
