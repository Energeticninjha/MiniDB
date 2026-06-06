package minidb.executor;

import minidb.Database;
import minidb.metadata.Column;
import minidb.metadata.DataType;
import minidb.metadata.Schema;
import minidb.metadata.TableMetadata;
import minidb.parser.ast.AST.*;
import minidb.storage.Row;
import minidb.storage.Table;
import minidb.transaction.LogRecord;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * CS Educational Concept: Query Execution Engine.
 * Now supporting Advanced features: UPDATE, JOIN, LIMIT/OFFSET, and complex WHERE clauses.
 */
public class StatementExecutor {
    private final Database db;
    private long currentTxnId = -1;

    public StatementExecutor(Database db) {
        this.db = db;
    }

    public Database getDatabase() {
        return db;
    }

    public void execute(Statement stmt) throws Exception {
        execute(stmt, new PrintWriter(System.out, true));
    }

    public void execute(Statement stmt, PrintWriter out) throws Exception {
        if (stmt instanceof BeginStatement) {
            if (currentTxnId != -1) throw new RuntimeException("Transaction already in progress.");
            currentTxnId = db.getTxnManager().begin();
            out.println("Transaction " + currentTxnId + " started.");
        } else if (stmt instanceof CommitStatement) {
            if (currentTxnId == -1) throw new RuntimeException("No active transaction.");
            db.getTxnManager().commit(currentTxnId);
            out.println("Transaction " + currentTxnId + " committed.");
            currentTxnId = -1;
        } else if (stmt instanceof RollbackStatement) {
            if (currentTxnId == -1) throw new RuntimeException("No active transaction.");
            db.getTxnManager().rollback(currentTxnId);
            out.println("Transaction " + currentTxnId + " rolled back.");
            currentTxnId = -1;
        } else {
            boolean autoCommit = (currentTxnId == -1);
            long txn = autoCommit ? db.getTxnManager().begin() : currentTxnId;
            try {
                if (stmt instanceof InsertStatement) executeInsert((InsertStatement) stmt, txn, out);
                else if (stmt instanceof SelectStatement) executeSelect((SelectStatement) stmt, txn, out);
                else if (stmt instanceof UpdateStatement) executeUpdate((UpdateStatement) stmt, txn, out);
                else if (stmt instanceof DeleteStatement) executeDelete((DeleteStatement) stmt, txn, out);
                else if (stmt instanceof CreateTableStatement) executeCreate((CreateTableStatement) stmt, out);
                else throw new RuntimeException("Unknown statement type");
                
                if (autoCommit) db.getTxnManager().commit(txn);
            } catch (Exception e) {
                if (autoCommit) db.getTxnManager().rollback(txn);
                throw e; 
            }
        }
    }

    public void rollbackActiveTransactionQuietly() {
        if (currentTxnId != -1) {
            try { db.getTxnManager().rollback(currentTxnId); } catch (Exception ignored) {}
            currentTxnId = -1;
        }
    }

    private void executeCreate(CreateTableStatement stmt, PrintWriter out) {
        if (db.getCatalog().tableExists(stmt.tableName)) {
            throw new RuntimeException("Table already exists: " + stmt.tableName);
        }

        List<Column> columns = new ArrayList<>();
        boolean pkFound = false;
        for (ColumnDef def : stmt.columns) {
            DataType type = DataType.valueOf(def.type.toUpperCase());
            columns.add(new Column(def.name, type, def.length, def.isPrimaryKey, false));
            if (def.isPrimaryKey) pkFound = true;
        }

        if (!pkFound) {
            throw new RuntimeException("A primary key is required.");
        }

        Schema schema = new Schema(columns);
        TableMetadata meta = new TableMetadata(stmt.tableName, schema, -1);
        db.registerTable(meta);
        out.println("Table '" + stmt.tableName + "' created successfully.");
    }

    private void executeInsert(InsertStatement stmt, long txnId, PrintWriter out) throws Exception {
        db.getTxnManager().acquireExclusiveLock(txnId, stmt.tableName);
        
        Table table = db.getTable(stmt.tableName);
        if (table == null) throw new RuntimeException("Table not found: " + stmt.tableName);

        Schema schema = table.getMetadata().getSchema();
        if (stmt.values.size() != schema.getColumnCount()) {
            throw new RuntimeException("Column count mismatch. Expected " + schema.getColumnCount() + ", got " + stmt.values.size());
        }

        Row row = new Row();
        for (int i = 0; i < schema.getColumnCount(); i++) {
            Column col = schema.getColumn(i);
            Object rawVal = stmt.values.get(i);
            row.setValue(col.getName(), rawVal);
        }

        table.insert(row);
        db.getTxnManager().addLogRecord(txnId, LogRecord.Type.INSERT, stmt.tableName, row);
        out.println("1 row inserted.");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void executeUpdate(UpdateStatement stmt, long txnId, PrintWriter out) throws Exception {
        db.getTxnManager().acquireExclusiveLock(txnId, stmt.tableName);
        Table table = db.getTable(stmt.tableName);
        if (table == null) throw new RuntimeException("Table not found: " + stmt.tableName);
        Schema schema = table.getMetadata().getSchema();

        // CS Concept: Read-Modify-Write cycle for updates
        List<Row> allRows = table.scan();
        int count = 0;

        for (Row row : allRows) {
            if (stmt.where != null && !evaluateWhere(row, stmt.where)) continue;

            // 1. Delete old row (which safely handles B+Tree restructuring if PK changes)
            Comparable pkVal = (Comparable) row.getValue(schema.getPrimaryKey().getName());
            table.delete(pkVal);
            db.getTxnManager().addLogRecord(txnId, LogRecord.Type.DELETE, stmt.tableName, row);

            // 2. Create new modified row
            Row newRow = new Row();
            for (Column col : schema.getColumns()) {
                newRow.setValue(col.getName(), row.getValue(col.getName()));
            }
            for (int i = 0; i < stmt.setColumns.size(); i++) {
                Object setVal = stmt.setValues.get(i);
                if (setVal instanceof ArithmeticExpr) {
                    ArithmeticExpr expr = (ArithmeticExpr) setVal;
                    Object leftVal = row.getValue(expr.leftCol);
                    if (leftVal == null) leftVal = 0;
                    
                    int leftInt = (leftVal instanceof Integer) ? (Integer) leftVal : Integer.parseInt(leftVal.toString());
                    int rightInt = (expr.rightVal instanceof Integer) ? (Integer) expr.rightVal : Integer.parseInt(expr.rightVal.toString());
                    
                    int result = 0;
                    switch (expr.op) {
                        case "+": result = leftInt + rightInt; break;
                        case "-": result = leftInt - rightInt; break;
                        case "*": result = leftInt * rightInt; break;
                        case "/": result = leftInt / rightInt; break;
                    }
                    newRow.setValue(stmt.setColumns.get(i), result);
                } else if (setVal instanceof String && row.getValue((String) setVal) != null) {
                    newRow.setValue(stmt.setColumns.get(i), row.getValue((String) setVal));
                } else {
                    newRow.setValue(stmt.setColumns.get(i), setVal);
                }
            }

            // 3. Insert new row
            table.insert(newRow);
            db.getTxnManager().addLogRecord(txnId, LogRecord.Type.INSERT, stmt.tableName, newRow);
            count++;
        }
        out.println(count + " row(s) updated.");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void executeSelect(SelectStatement stmt, long txnId, PrintWriter out) throws Exception {
        db.getTxnManager().acquireSharedLock(txnId, stmt.tableName);
        Table table1 = db.getTable(stmt.tableName);
        if (table1 == null) throw new RuntimeException("Table not found: " + stmt.tableName);

        List<Row> resultRows = new ArrayList<>();
        Schema finalSchema = table1.getMetadata().getSchema();

        // JOIN Logic
        if (stmt.joinTable != null) {
            db.getTxnManager().acquireSharedLock(txnId, stmt.joinTable);
            Table table2 = db.getTable(stmt.joinTable);
            if (table2 == null) throw new RuntimeException("Join table not found: " + stmt.joinTable);
            
            // CS Concept: Nested Loop Join O(n*m). Highly unoptimized but educational!
            List<Row> rows1 = table1.scan();
            List<Row> rows2 = table2.scan();
            
            String leftCol = extractColumnName(stmt.joinColLeft);
            String rightCol = extractColumnName(stmt.joinColRight);
            
            // Construct virtual schema for the joined output
            List<Column> joinedCols = new ArrayList<>();
            for (Column c : table1.getMetadata().getSchema().getColumns()) {
                joinedCols.add(new Column(stmt.tableName + "." + c.getName(), c.getType(), c.getLength(), false, false));
            }
            for (Column c : table2.getMetadata().getSchema().getColumns()) {
                joinedCols.add(new Column(stmt.joinTable + "." + c.getName(), c.getType(), c.getLength(), false, false));
            }
            finalSchema = new Schema(joinedCols);

            for (Row r1 : rows1) {
                for (Row r2 : rows2) {
                    if (r1.getValue(leftCol).equals(r2.getValue(rightCol))) {
                        Row joinedRow = new Row();
                        for (Column c : table1.getMetadata().getSchema().getColumns()) {
                            joinedRow.setValue(stmt.tableName + "." + c.getName(), r1.getValue(c.getName()));
                        }
                        for (Column c : table2.getMetadata().getSchema().getColumns()) {
                            joinedRow.setValue(stmt.joinTable + "." + c.getName(), r2.getValue(c.getName()));
                        }
                        if (stmt.where == null || evaluateWhere(joinedRow, stmt.where)) {
                            resultRows.add(joinedRow);
                        }
                    }
                }
            }
        } else {
            // Standard Filtered Scan
            for (Row r : table1.scan()) {
                if (stmt.where == null || evaluateWhere(r, stmt.where)) {
                    resultRows.add(r);
                }
            }
        }
        
        // CS Concept: ORDER BY
        if (stmt.orderByColumn != null) {
            String orderCol = extractColumnName(stmt.orderByColumn);
            resultRows.sort((r1, r2) -> {
                Comparable c1 = (Comparable) r1.getValue(orderCol);
                Comparable c2 = (Comparable) r2.getValue(orderCol);
                if (c1 == null && c2 == null) return 0;
                if (c1 == null) return -1;
                if (c2 == null) return 1;
                int cmp = c1.compareTo(c2);
                return stmt.orderDesc ? -cmp : cmp;
            });
        }

        // CS Concept: Aggregate Functions
        boolean hasAggregates = false;
        for (String col : stmt.columns) {
            String upper = col.toUpperCase();
            if (upper.startsWith("COUNT(") || upper.startsWith("SUM(") || upper.startsWith("AVG(") || upper.startsWith("MIN(") || upper.startsWith("MAX(")) {
                hasAggregates = true;
                break;
            }
        }

        if (hasAggregates) {
            Row aggRow = new Row();
            for (String col : stmt.columns) {
                String upper = col.toUpperCase();
                if (upper.startsWith("COUNT(")) {
                    aggRow.setValue(col, resultRows.size());
                } else if (upper.startsWith("SUM(") || upper.startsWith("AVG(") || upper.startsWith("MIN(") || upper.startsWith("MAX(")) {
                    String innerCol = col.substring(4, col.length() - 1);
                    innerCol = extractColumnName(innerCol);
                    
                    int sum = 0;
                    Integer min = null;
                    Integer max = null;
                    int count = 0;
                    
                    for (Row r : resultRows) {
                        Object val = r.getValue(innerCol);
                        if (val instanceof Integer) {
                            int v = (Integer) val;
                            sum += v;
                            if (min == null || v < min) min = v;
                            if (max == null || v > max) max = v;
                            count++;
                        }
                    }
                    
                    if (upper.startsWith("SUM(")) aggRow.setValue(col, sum);
                    else if (upper.startsWith("AVG(")) aggRow.setValue(col, count == 0 ? 0 : sum / count);
                    else if (upper.startsWith("MIN(")) aggRow.setValue(col, min == null ? 0 : min);
                    else if (upper.startsWith("MAX(")) aggRow.setValue(col, max == null ? 0 : max);
                } else {
                    aggRow.setValue(col, resultRows.isEmpty() ? null : resultRows.get(0).getValue(extractColumnName(col)));
                }
            }
            resultRows = new ArrayList<>();
            resultRows.add(aggRow);
        }

        // LIMIT and OFFSET application (CS Concept: Materialization)
        int start = stmt.offset != null ? stmt.offset : 0;
        int end = resultRows.size();
        if (stmt.limit != null) {
            end = Math.min(start + stmt.limit, resultRows.size());
        }
        
        if (start > resultRows.size()) start = resultRows.size();
        resultRows = resultRows.subList(start, end);

        printResults(finalSchema, resultRows, out, stmt.columns);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void executeDelete(DeleteStatement stmt, long txnId, PrintWriter out) throws Exception {
        db.getTxnManager().acquireExclusiveLock(txnId, stmt.tableName);
        Table table = db.getTable(stmt.tableName);
        if (table == null) throw new RuntimeException("Table not found: " + stmt.tableName);
        
        List<Row> rows = table.scan();
        int count = 0;
        for (Row r : rows) {
            if (stmt.where == null || evaluateWhere(r, stmt.where)) {
                Comparable pkVal = (Comparable) r.getValue(table.getMetadata().getSchema().getPrimaryKey().getName());
                table.delete(pkVal);
                db.getTxnManager().addLogRecord(txnId, LogRecord.Type.DELETE, stmt.tableName, r);
                count++;
            }
        }
        out.println(count + " row(s) deleted.");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private boolean evaluateWhere(Row row, WhereClause where) {
        String colName = extractColumnName(where.column);
        Object val = row.getValue(colName);
        if (val == null) val = row.getValue(where.column);
        if (val == null) return false;
        
        Comparable c1 = (Comparable) val;
        Comparable c2 = (Comparable) where.value;
        
        int cmp = c1.compareTo(c2);
        switch (where.op) {
            case "=": return cmp == 0;
            case "!=": return cmp != 0;
            case ">": return cmp > 0;
            case "<": return cmp < 0;
            case ">=": return cmp >= 0;
            case "<=": return cmp <= 0;
            default: return false;
        }
    }

    private String extractColumnName(String col) {
        int idx = col.lastIndexOf('.');
        return idx == -1 ? col : col.substring(idx + 1);
    }

    private void printResults(Schema schema, List<Row> rows, PrintWriter out, List<String> projectCols) {
        if (rows.isEmpty()) {
            out.println("Empty set (0 rows)");
            return;
        }
        
        List<String> displayCols = projectCols;
        if (displayCols == null || displayCols.isEmpty()) {
            displayCols = new ArrayList<>();
            for (Column col : schema.getColumns()) {
                displayCols.add(col.getName());
            }
        }

        StringBuilder header = new StringBuilder("| ");
        for (String col : displayCols) {
            header.append(String.format("%-15s | ", col));
        }
        out.println("-".repeat(header.length()));
        out.println(header);
        out.println("-".repeat(header.length()));

        for (Row row : rows) {
            StringBuilder line = new StringBuilder("| ");
            for (String col : displayCols) {
                String val = String.valueOf(row.getValue(extractColumnName(col)));
                // Also check if the row has it fully qualified if extract didn't match
                if (row.getValue(col) != null) {
                    val = String.valueOf(row.getValue(col));
                }
                line.append(String.format("%-15s | ", val));
            }
            out.println(line);
        }
        out.println("-".repeat(header.length()));
        out.println("(" + rows.size() + " rows)");
    }
}
