package minidb.parser.ast;

import java.util.List;

/**
 * CS Educational Concept: Abstract Syntax Tree (AST).
 */
public class AST {
    public static abstract class Statement {}

    public static class ColumnDef {
        public final String name;
        public final String type;
        public final int length;
        public final boolean isPrimaryKey;

        public ColumnDef(String name, String type, int length, boolean isPrimaryKey) {
            this.name = name;
            this.type = type;
            this.length = length;
            this.isPrimaryKey = isPrimaryKey;
        }
    }

    public static class ArithmeticExpr {
        public final String leftCol;
        public final String op;
        public final Object rightVal;

        public ArithmeticExpr(String leftCol, String op, Object rightVal) {
            this.leftCol = leftCol;
            this.op = op;
            this.rightVal = rightVal;
        }
    }

    public static class WhereClause {
        public final String column;
        public final String op; // =, !=, >, <, >=, <=
        public final Object value;
        public WhereClause(String column, String op, Object value) {
            this.column = column;
            this.op = op;
            this.value = value;
        }
    }

    public static class CreateTableStatement extends Statement {
        public final String tableName;
        public final List<ColumnDef> columns;
        public CreateTableStatement(String tableName, List<ColumnDef> columns) {
            this.tableName = tableName;
            this.columns = columns;
        }
    }

    public static class InsertStatement extends Statement {
        public final String tableName;
        public final List<Object> values;
        public InsertStatement(String tableName, List<Object> values) {
            this.tableName = tableName;
            this.values = values;
        }
    }

    public static class SelectStatement extends Statement {
        public final List<String> columns; // empty for '*'
        public final String tableName;
        
        public final String joinTable;
        public final String joinColLeft;
        public final String joinColRight;

        public final WhereClause where;

        public final String orderByColumn;
        public final boolean orderDesc;

        public final Integer limit;
        public final Integer offset;

        public SelectStatement(List<String> columns, String tableName, String joinTable, String joinColLeft, String joinColRight, WhereClause where, String orderByColumn, boolean orderDesc, Integer limit, Integer offset) {
            this.columns = columns;
            this.tableName = tableName;
            this.joinTable = joinTable;
            this.joinColLeft = joinColLeft;
            this.joinColRight = joinColRight;
            this.where = where;
            this.orderByColumn = orderByColumn;
            this.orderDesc = orderDesc;
            this.limit = limit;
            this.offset = offset;
        }
    }

    public static class UpdateStatement extends Statement {
        public final String tableName;
        public final List<String> setColumns;
        public final List<Object> setValues;
        public final WhereClause where;

        public UpdateStatement(String tableName, List<String> setColumns, List<Object> setValues, WhereClause where) {
            this.tableName = tableName;
            this.setColumns = setColumns;
            this.setValues = setValues;
            this.where = where;
        }
    }

    public static class DeleteStatement extends Statement {
        public final String tableName;
        public final WhereClause where;
        public DeleteStatement(String tableName, WhereClause where) {
            this.tableName = tableName;
            this.where = where;
        }
    }

    public static class BeginStatement extends Statement {}
    public static class CommitStatement extends Statement {}
    public static class RollbackStatement extends Statement {}
}
