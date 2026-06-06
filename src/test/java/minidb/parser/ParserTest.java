package minidb.parser;

import minidb.parser.ast.AST;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParserTest {

    private AST.Statement parseSQL(String sql) {
        Tokenizer tokenizer = new Tokenizer(sql);
        List<Token> tokens = tokenizer.tokenize();
        Parser parser = new Parser(tokens);
        return parser.parse();
    }

    @Test
    void testParseCreateTable() {
        String sql = "CREATE TABLE users (id INT PRIMARY KEY, name VARCHAR(100), active BOOLEAN);";
        AST.Statement stmt = parseSQL(sql);
        assertTrue(stmt instanceof AST.CreateTableStatement);
        
        AST.CreateTableStatement create = (AST.CreateTableStatement) stmt;
        assertEquals("users", create.tableName);
        assertEquals(3, create.columns.size());
        
        assertEquals("id", create.columns.get(0).name);
        assertEquals("INT", create.columns.get(0).type);
        assertTrue(create.columns.get(0).isPrimaryKey);
        
        assertEquals("name", create.columns.get(1).name);
        assertEquals("VARCHAR", create.columns.get(1).type);
        assertEquals(100, create.columns.get(1).length);
        assertFalse(create.columns.get(1).isPrimaryKey);
        
        assertEquals("active", create.columns.get(2).name);
        assertEquals("BOOLEAN", create.columns.get(2).type);
    }

    @Test
    void testParseInsert() {
        String sql = "INSERT INTO users VALUES (1, 'Alice', true);";
        AST.Statement stmt = parseSQL(sql);
        assertTrue(stmt instanceof AST.InsertStatement);
        
        AST.InsertStatement insert = (AST.InsertStatement) stmt;
        assertEquals("users", insert.tableName);
        assertEquals(3, insert.values.size());
        assertEquals(1, insert.values.get(0));
        assertEquals("Alice", insert.values.get(1));
        assertEquals(true, insert.values.get(2));
    }

    @Test
    void testParseSelectWithoutWhere() {
        String sql = "SELECT * FROM users;";
        AST.Statement stmt = parseSQL(sql);
        assertTrue(stmt instanceof AST.SelectStatement);
        
        AST.SelectStatement select = (AST.SelectStatement) stmt;
        assertEquals("users", select.tableName);
        assertNull(select.where);
    }

    @Test
    void testParseSelectWithWhere() {
        String sql = "SELECT * FROM users WHERE id = 42;";
        AST.Statement stmt = parseSQL(sql);
        assertTrue(stmt instanceof AST.SelectStatement);
        
        AST.SelectStatement select = (AST.SelectStatement) stmt;
        assertEquals("users", select.tableName);
        assertEquals("id", select.where.column);
        assertEquals(42, select.where.value);
    }

    @Test
    void testParseDelete() {
        String sql = "DELETE FROM users WHERE name = 'Bob';";
        AST.Statement stmt = parseSQL(sql);
        assertTrue(stmt instanceof AST.DeleteStatement);
        
        AST.DeleteStatement delete = (AST.DeleteStatement) stmt;
        assertEquals("users", delete.tableName);
        assertEquals("name", delete.where.column);
        assertEquals("Bob", delete.where.value);
    }
}
