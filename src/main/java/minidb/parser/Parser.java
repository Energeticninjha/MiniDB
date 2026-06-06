package minidb.parser;

import minidb.parser.ast.AST;
import minidb.parser.ast.AST.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Recursive Descent SQL Parser handling advanced queries.
 */
public class Parser {
    private final List<Token> tokens;
    private int current = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    public AST.Statement parse() {
        Token t = peek();
        if (t.type == TokenType.KEYWORD) {
            switch (t.value) {
                case "CREATE": return parseCreate();
                case "INSERT": return parseInsert();
                case "SELECT": return parseSelect();
                case "UPDATE": return parseUpdate();
                case "DELETE": return parseDelete();
                case "BEGIN":
                    advance();
                    if (match(TokenType.KEYWORD, "TRANSACTION")) {}
                    match(TokenType.SYMBOL, ";");
                    return new BeginStatement();
                case "COMMIT":
                    advance();
                    match(TokenType.SYMBOL, ";");
                    return new CommitStatement();
                case "ROLLBACK":
                    advance();
                    match(TokenType.SYMBOL, ";");
                    return new RollbackStatement();
            }
        }
        throw new RuntimeException("Syntax Error: Unsupported statement starting with " + t.value);
    }

    private CreateTableStatement parseCreate() {
        consume(TokenType.KEYWORD, "CREATE");
        consume(TokenType.KEYWORD, "TABLE");
        String tableName = consume(TokenType.IDENTIFIER, null).value;
        consume(TokenType.SYMBOL, "(");

        List<ColumnDef> columns = new ArrayList<>();
        while (!check(TokenType.SYMBOL, ")")) {
            String colName = consume(TokenType.IDENTIFIER, null).value;
            String type = consume(TokenType.KEYWORD, null).value; 
            
            int length = 0;
            if (type.equals("VARCHAR")) {
                consume(TokenType.SYMBOL, "(");
                length = Integer.parseInt(consume(TokenType.NUMBER, null).value);
                consume(TokenType.SYMBOL, ")");
            }

            boolean isPk = false;
            if (match(TokenType.KEYWORD, "PRIMARY")) {
                consume(TokenType.KEYWORD, "KEY");
                isPk = true;
            }

            columns.add(new ColumnDef(colName, type, length, isPk));
            if (!match(TokenType.SYMBOL, ",")) break;
        }
        consume(TokenType.SYMBOL, ")");
        match(TokenType.SYMBOL, ";"); 
        return new CreateTableStatement(tableName, columns);
    }

    private InsertStatement parseInsert() {
        consume(TokenType.KEYWORD, "INSERT");
        consume(TokenType.KEYWORD, "INTO");
        String tableName = consume(TokenType.IDENTIFIER, null).value;
        consume(TokenType.KEYWORD, "VALUES");
        consume(TokenType.SYMBOL, "(");

        List<Object> values = new ArrayList<>();
        while (!check(TokenType.SYMBOL, ")")) {
            values.add(parseValue());
            if (!match(TokenType.SYMBOL, ",")) break;
        }
        consume(TokenType.SYMBOL, ")");
        match(TokenType.SYMBOL, ";");
        return new InsertStatement(tableName, values);
    }

    private UpdateStatement parseUpdate() {
        consume(TokenType.KEYWORD, "UPDATE");
        String tableName = consume(TokenType.IDENTIFIER, null).value;
        consume(TokenType.KEYWORD, "SET");

        List<String> setColumns = new ArrayList<>();
        List<Object> setValues = new ArrayList<>();

        while (true) {
            setColumns.add(consume(TokenType.IDENTIFIER, null).value);
            consume(TokenType.SYMBOL, "=");
            
            Token t = peek();
            if (t.type == TokenType.IDENTIFIER) {
                String leftCol = advance().value;
                Token next = peek();
                if (next.type == TokenType.SYMBOL && "+-*/".contains(next.value)) {
                    String op = advance().value;
                    Object rightVal = parseValue();
                    setValues.add(new ArithmeticExpr(leftCol, op, rightVal));
                } else {
                    setValues.add(leftCol);
                }
            } else {
                setValues.add(parseValue());
            }

            if (!match(TokenType.SYMBOL, ",")) break;
        }

        WhereClause where = null;
        if (match(TokenType.KEYWORD, "WHERE")) {
            where = parseWhereClause();
        }

        match(TokenType.SYMBOL, ";");
        return new UpdateStatement(tableName, setColumns, setValues, where);
    }

    private SelectStatement parseSelect() {
        consume(TokenType.KEYWORD, "SELECT");
        List<String> columns = new ArrayList<>();
        
        if (match(TokenType.SYMBOL, "*")) {
            // all columns
        } else {
            while (true) {
                Token t = peek();
                if (t.type == TokenType.IDENTIFIER && isAggregate(t.value)) {
                    String func = advance().value.toUpperCase();
                    consume(TokenType.SYMBOL, "(");
                    if (match(TokenType.SYMBOL, "*")) {
                        columns.add(func + "(*)");
                    } else {
                        columns.add(func + "(" + consume(TokenType.IDENTIFIER, null).value + ")");
                    }
                    consume(TokenType.SYMBOL, ")");
                } else {
                    String col = consume(TokenType.IDENTIFIER, null).value;
                    if (match(TokenType.SYMBOL, ".")) {
                        col += "." + consume(TokenType.IDENTIFIER, null).value;
                    }
                    columns.add(col);
                }
                if (!match(TokenType.SYMBOL, ",")) break;
            }
        }

        consume(TokenType.KEYWORD, "FROM");
        String tableName = consume(TokenType.IDENTIFIER, null).value;

        String joinTable = null;
        String joinColLeft = null;
        String joinColRight = null;

        if (match(TokenType.KEYWORD, "JOIN")) {
            joinTable = consume(TokenType.IDENTIFIER, null).value;
            consume(TokenType.KEYWORD, "ON");
            
            // table1.col1 = table2.col2
            String l1 = consume(TokenType.IDENTIFIER, null).value;
            if (match(TokenType.SYMBOL, ".")) l1 += "." + consume(TokenType.IDENTIFIER, null).value;
            joinColLeft = l1;
            
            consume(TokenType.SYMBOL, "=");
            
            String r1 = consume(TokenType.IDENTIFIER, null).value;
            if (match(TokenType.SYMBOL, ".")) r1 += "." + consume(TokenType.IDENTIFIER, null).value;
            joinColRight = r1;
        }

        WhereClause where = null;
        if (match(TokenType.KEYWORD, "WHERE")) {
            where = parseWhereClause();
        }

        String orderBy = null;
        boolean orderDesc = false;
        if (match(TokenType.KEYWORD, "ORDER")) {
            consume(TokenType.KEYWORD, "BY");
            orderBy = consume(TokenType.IDENTIFIER, null).value;
            if (match(TokenType.SYMBOL, ".")) orderBy += "." + consume(TokenType.IDENTIFIER, null).value;
            
            if (match(TokenType.KEYWORD, "DESC")) {
                orderDesc = true;
            } else {
                match(TokenType.KEYWORD, "ASC"); // optional
            }
        }

        Integer limit = null;
        Integer offset = null;
        if (match(TokenType.KEYWORD, "LIMIT")) {
            limit = Integer.parseInt(consume(TokenType.NUMBER, null).value);
        }
        if (match(TokenType.KEYWORD, "OFFSET")) {
            offset = Integer.parseInt(consume(TokenType.NUMBER, null).value);
        }

        match(TokenType.SYMBOL, ";");
        return new SelectStatement(columns, tableName, joinTable, joinColLeft, joinColRight, where, orderBy, orderDesc, limit, offset);
    }

    private DeleteStatement parseDelete() {
        consume(TokenType.KEYWORD, "DELETE");
        consume(TokenType.KEYWORD, "FROM");
        String tableName = consume(TokenType.IDENTIFIER, null).value;
        
        WhereClause where = null;
        if (match(TokenType.KEYWORD, "WHERE")) {
            where = parseWhereClause();
        }
        
        match(TokenType.SYMBOL, ";");
        return new DeleteStatement(tableName, where);
    }

    private WhereClause parseWhereClause() {
        String column = consume(TokenType.IDENTIFIER, null).value;
        if (match(TokenType.SYMBOL, ".")) {
            column += "." + consume(TokenType.IDENTIFIER, null).value;
        }
        
        Token opToken = advance();
        String op = opToken.value;
        if (!op.equals("=") && !op.equals("!=") && !op.equals(">") && !op.equals("<") && !op.equals(">=") && !op.equals("<=")) {
            throw new RuntimeException("Invalid operator in WHERE: " + op);
        }
        
        Object value = parseValue();
        return new WhereClause(column, op, value);
    }

    private Object parseValue() {
        Token t = advance();
        if (t.type == TokenType.NUMBER) return Integer.parseInt(t.value);
        if (t.type == TokenType.STRING) return t.value;
        if (t.type == TokenType.BOOLEAN) return Boolean.parseBoolean(t.value);
        throw new RuntimeException("Invalid value: " + t.value);
    }

    private Token peek() { return tokens.get(current); }
    private Token advance() { if (!isAtEnd()) current++; return tokens.get(current - 1); }
    private boolean isAtEnd() { return peek().type == TokenType.EOF; }
    
    private boolean check(TokenType type, String value) {
        if (isAtEnd()) return false;
        Token t = peek();
        if (t.type != type) return false;
        if (value != null && !t.value.equalsIgnoreCase(value)) return false;
        return true;
    }

    private boolean match(TokenType type, String value) {
        if (check(type, value)) {
            advance();
            return true;
        }
        return false;
    }

    private boolean isAggregate(String val) {
        String upper = val.toUpperCase();
        return upper.equals("COUNT") || upper.equals("SUM") || upper.equals("AVG") || upper.equals("MIN") || upper.equals("MAX");
    }

    private Token consume(TokenType type, String value) {
        if (check(type, value)) return advance();
        throw new RuntimeException("Syntax Error: expected " + type + (value != null ? " '" + value + "'" : "") + " but found " + peek().value);
    }
}
