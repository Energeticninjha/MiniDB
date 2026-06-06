package minidb.storage;

import minidb.metadata.Column;
import minidb.metadata.DataType;
import minidb.metadata.Schema;
import minidb.metadata.TableMetadata;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TableTest {
    private File dbFile;
    private Pager pager;
    private BufferPool bufferPool;

    @BeforeEach
    void setUp() throws Exception {
        dbFile = new File("test_table.db");
        if (dbFile.exists()) dbFile.delete();
        pager = new Pager(dbFile.getPath());
        bufferPool = new BufferPool(pager, 10);
    }

    @AfterEach
    void tearDown() throws Exception {
        pager.close();
        if (dbFile.exists()) dbFile.delete();
    }

    @Test
    void testTableInsertAndGet() throws Exception {
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, 4, true, false),
                new Column("name", DataType.VARCHAR, 50, false, false)
        ));
        TableMetadata meta = new TableMetadata("users", schema, -1);
        Table table = new Table(meta, bufferPool);

        Row r1 = new Row();
        r1.setValue("id", 1);
        r1.setValue("name", "Alice");

        Row r2 = new Row();
        r2.setValue("id", 2);
        r2.setValue("name", "Bob");

        table.insert(r1);
        table.insert(r2);

        bufferPool.flushAllPages(); // ensure to disk

        Row fetched1 = table.get(1);
        assertNotNull(fetched1);
        assertEquals("Alice", fetched1.getValue("name"));

        Row fetched2 = table.get(2);
        assertNotNull(fetched2);
        assertEquals("Bob", fetched2.getValue("name"));
        
        assertNull(table.get(3));
    }
    
    @Test
    void testTableScanAndDelete() throws Exception {
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, 4, true, false)
        ));
        TableMetadata meta = new TableMetadata("items", schema, -1);
        Table table = new Table(meta, bufferPool);

        for (int i = 1; i <= 5; i++) {
            Row r = new Row();
            r.setValue("id", i);
            table.insert(r);
        }

        List<Row> rows = table.scan();
        assertEquals(5, rows.size());

        table.delete(3);
        
        assertNull(table.get(3));
        
        rows = table.scan();
        assertEquals(4, rows.size());
    }

    @Test
    void testPersistence() throws Exception {
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, 4, true, false),
                new Column("name", DataType.VARCHAR, 50, false, false)
        ));
        TableMetadata meta = new TableMetadata("users", schema, -1);
        Table table = new Table(meta, bufferPool);

        Row r1 = new Row();
        r1.setValue("id", 100);
        r1.setValue("name", "Charlie");
        table.insert(r1);

        bufferPool.flushAllPages();
        pager.close();

        // Reopen
        Pager newPager = new Pager(dbFile.getPath());
        BufferPool newBufferPool = new BufferPool(newPager, 10);
        Table reopenedTable = new Table(meta, newBufferPool);

        Row fetched = reopenedTable.get(100);
        assertNotNull(fetched);
        assertEquals("Charlie", fetched.getValue("name"));
        
        newPager.close();
    }
}
