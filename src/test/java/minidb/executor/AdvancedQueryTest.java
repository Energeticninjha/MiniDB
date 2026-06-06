package minidb.executor;

import minidb.Database;
import minidb.metadata.Column;
import minidb.metadata.DataType;
import minidb.metadata.Schema;
import minidb.metadata.TableMetadata;
import minidb.parser.Parser;
import minidb.parser.Tokenizer;
import minidb.parser.ast.AST;
import minidb.storage.Row;
import minidb.storage.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdvancedQueryTest {
    private static final String DB_FILE = "test_adv.db";
    private static final String CATALOG_FILE = "test_adv.catalog";
    private static final String LOG_FILE = "test_adv.wal";

    private Database db;

    @BeforeEach
    void setUp() throws Exception {
        new File(DB_FILE).delete();
        new File(CATALOG_FILE).delete();
        new File(LOG_FILE).delete();
        
        db = new Database(DB_FILE, CATALOG_FILE, LOG_FILE);
        
        Schema s1 = new Schema(Arrays.asList(
                new Column("id", DataType.INT, 4, true, false),
                new Column("name", DataType.VARCHAR, 50, false, false)
        ));
        db.registerTable(new TableMetadata("users", s1, -1));

        Schema s2 = new Schema(Arrays.asList(
                new Column("order_id", DataType.INT, 4, true, false),
                new Column("user_id", DataType.INT, 4, false, false),
                new Column("amount", DataType.INT, 4, false, false)
        ));
        db.registerTable(new TableMetadata("orders", s2, -1));

        Table users = db.getTable("users");
        users.insert(createRow(s1, 1, "Alice"));
        users.insert(createRow(s1, 2, "Bob"));

        Table orders = db.getTable("orders");
        orders.insert(createRow(s2, 101, 1, 500));
        orders.insert(createRow(s2, 102, 1, 200));
        orders.insert(createRow(s2, 103, 2, 900));
    }

    private Row createRow(Schema s, Object... vals) {
        Row r = new Row();
        for (int i = 0; i < vals.length; i++) {
            r.setValue(s.getColumn(i).getName(), vals[i]);
        }
        return r;
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
        new File(DB_FILE).delete();
        new File(CATALOG_FILE).delete();
        new File(LOG_FILE).delete();
    }

    private String execSQL(String sql) throws Exception {
        StatementExecutor exec = new StatementExecutor(db);
        StringWriter sw = new StringWriter();
        AST.Statement stmt = new Parser(new Tokenizer(sql).tokenize()).parse();
        exec.execute(stmt, new PrintWriter(sw, true));
        return sw.toString().trim();
    }

    @Test
    void testUpdate() throws Exception {
        execSQL("UPDATE users SET name = 'AliceSmith' WHERE id = 1;");
        
        Table users = db.getTable("users");
        assertEquals("AliceSmith", users.get(1).getValue("name"));
        assertEquals("Bob", users.get(2).getValue("name"));
    }

    @Test
    void testJoin() throws Exception {
        String result = execSQL("SELECT * FROM users JOIN orders ON users.id = orders.user_id WHERE orders.amount > 300;");
        assertTrue(result.contains("Alice"));
        assertTrue(result.contains("500"));
        assertTrue(result.contains("Bob"));
        assertTrue(result.contains("900"));
        assertFalse(result.contains("200")); // Alice's 200 order should be filtered out
    }

    @Test
    void testLimitOffset() throws Exception {
        String result = execSQL("SELECT * FROM orders LIMIT 1 OFFSET 1;");
        assertTrue(result.contains("102"));
        assertFalse(result.contains("101"));
        assertFalse(result.contains("103"));
    }
}
