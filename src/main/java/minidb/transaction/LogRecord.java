package minidb.transaction;

import minidb.storage.Row;
import java.io.Serializable;

/**
 * CS Educational Concept: Write-Ahead Log (WAL) Record.
 * We record logical operations so they can be replayed (Redo) or reversed (Undo) 
 * in the event of a crash or rollback.
 */
public class LogRecord implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum Type { BEGIN, COMMIT, ROLLBACK, INSERT, DELETE }
    
    public final long txnId;
    public final Type type;
    public final String tableName;
    public final Row row;

    public LogRecord(long txnId, Type type, String tableName, Row row) {
        this.txnId = txnId;
        this.type = type;
        this.tableName = tableName;
        this.row = row;
    }

    @Override
    public String toString() {
        return "LogRecord{txnId=" + txnId + ", type=" + type + ", table='" + tableName + "'}";
    }
}
