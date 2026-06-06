package minidb.transaction;

import minidb.Database;
import minidb.executor.StatementExecutor;
import minidb.metadata.Column;
import minidb.metadata.DataType;
import minidb.metadata.Schema;
import minidb.metadata.TableMetadata;
import minidb.parser.ast.AST;
import minidb.storage.Row;
import minidb.storage.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionTest {
    private static final String DB_FILE = "test_txn.db";
    private static final String CATALOG_FILE = "test_txn.catalog";
    private static final String LOG_FILE = "test_txn.wal";

    private Database db;

    @BeforeEach
    void setUp() throws Exception {
        new File(DB_FILE).delete();
        new File(CATALOG_FILE).delete();
        new File(LOG_FILE).delete();
        
        db = new Database(DB_FILE, CATALOG_FILE, LOG_FILE);
        
        Schema schema = new Schema(Arrays.asList(
                new Column("id", DataType.INT, 4, true, false),
                new Column("val", DataType.VARCHAR, 50, false, false)
        ));
        TableMetadata meta = new TableMetadata("test_table", schema, -1);
        db.registerTable(meta);
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
        new File(DB_FILE).delete();
        new File(CATALOG_FILE).delete();
        new File(LOG_FILE).delete();
    }

    @Test
    void testCommitAndRollback() throws Exception {
        StatementExecutor executor = new StatementExecutor(db);
        
        // 1. Transaction 1: COMMIT
        executor.execute(new AST.BeginStatement());
        executor.execute(new AST.InsertStatement("test_table", Arrays.asList(1, "Commited")));
        executor.execute(new AST.CommitStatement());
        
        // 2. Transaction 2: ROLLBACK
        executor.execute(new AST.BeginStatement());
        executor.execute(new AST.InsertStatement("test_table", Arrays.asList(2, "RolledBack")));
        executor.execute(new AST.RollbackStatement());
        
        // Verify state
        Table table = db.getTable("test_table");
        List<Row> rows = table.scan();
        assertEquals(1, rows.size());
        assertEquals("Commited", rows.get(0).getValue("val"));
    }
    
    @Test
    void testCrashRecovery() throws Exception {
        StatementExecutor executor = new StatementExecutor(db);
        
        // Transaction that commits
        executor.execute(new AST.BeginStatement());
        executor.execute(new AST.InsertStatement("test_table", Arrays.asList(10, "A")));
        executor.execute(new AST.CommitStatement());
        
        // Transaction that DOES NOT commit (simulates crash)
        executor.execute(new AST.BeginStatement());
        executor.execute(new AST.InsertStatement("test_table", Arrays.asList(20, "B")));
        
        // CRASH: We close DB without committing txn 2
        db.getBufferPool().flushAllPages();
        db.getCatalog().updateTable(db.getCatalog().getTable("test_table"));
        // Discard DB without normal close so txn2 is left hanging in WAL
        
        // RECOVERY
        Database db2 = new Database(DB_FILE, CATALOG_FILE, LOG_FILE);
        Table table = db2.getTable("test_table");
        
        // The uncommitted row 20 should have been rolled back during startup
        assertNull(table.get(20));
        assertNotNull(table.get(10));
        db2.close();
    }
}
