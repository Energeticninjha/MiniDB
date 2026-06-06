package minidb.metadata;

import java.io.Serializable;
import java.util.List;
import java.util.ArrayList;

/**
 * Represents the schema (structure) of a table.
 * CS Concept: Relational Model Schema - defines the attributes (columns) and domain (types) of a relation (table).
 */
public class Schema implements Serializable {
    private static final long serialVersionUID = 1L;

    private final List<Column> columns;

    public Schema(List<Column> columns) {
        this.columns = new ArrayList<>(columns);
    }

    public List<Column> getColumns() {
        return columns;
    }

    public Column getColumn(int index) {
        return columns.get(index);
    }

    public int getColumnIndex(String name) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).getName().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1; // Not found
    }

    public Column getPrimaryKey() {
        for (Column col : columns) {
            if (col.isPrimaryKey()) {
                return col;
            }
        }
        return null;
    }

    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < columns.size(); i++) {
            sb.append(columns.get(i).toString());
            if (i < columns.size() - 1) {
                sb.append(", ");
            }
        }
        sb.append(")");
        return sb.toString();
    }
}
