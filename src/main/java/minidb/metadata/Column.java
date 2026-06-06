package minidb.metadata;

import java.io.Serializable;

/**
 * Represents a single column definition in a table.
 * CS Concept: Schema Definition - Metadata that describes the structure of data.
 */
public class Column implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String name;
    private final DataType type;
    private final int length;         // Used for VARCHAR (e.g., VARCHAR(255))
    private final boolean isPrimaryKey;
    private final boolean isNullable;

    public Column(String name, DataType type, int length, boolean isPrimaryKey, boolean isNullable) {
        this.name = name;
        this.type = type;
        this.length = length;
        this.isPrimaryKey = isPrimaryKey;
        this.isNullable = isNullable;
    }

    // Overloaded constructor for non-varchar types where length is fixed
    public Column(String name, DataType type, boolean isPrimaryKey, boolean isNullable) {
        this(name, type, 0, isPrimaryKey, isNullable);
    }

    public String getName() { return name; }
    public DataType getType() { return type; }
    public int getLength() { return length; }
    public boolean isPrimaryKey() { return isPrimaryKey; }
    public boolean isNullable() { return isNullable; }

    @Override
    public String toString() {
        return name + " " + type + (type == DataType.VARCHAR ? "(" + length + ")" : "") +
                (isPrimaryKey ? " PRIMARY KEY" : "") + (isNullable ? "" : " NOT NULL");
    }
}
