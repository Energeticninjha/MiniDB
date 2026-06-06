package minidb.transaction;

import java.util.ArrayList;
import java.util.List;

public class Transaction {
    private final long txnId;
    private final List<LogRecord> operations = new ArrayList<>();

    public Transaction(long txnId) {
        this.txnId = txnId;
    }

    public long getId() { 
        return txnId; 
    }
    
    public void addOperation(LogRecord record) {
        operations.add(record);
    }
    
    public List<LogRecord> getOperations() {
        return operations;
    }
}
