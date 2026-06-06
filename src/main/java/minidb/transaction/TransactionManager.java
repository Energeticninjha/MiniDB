package minidb.transaction;

import minidb.Database;
import minidb.metadata.Column;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;
import java.util.ArrayList;

/**
 * CS Educational Concept: Transaction Management.
 * Enforces ACID properties using WAL (Durability/Atomicity) and 2PL (Isolation/Concurrency).
 */
public class TransactionManager {
    private final AtomicLong nextTxnId = new AtomicLong(1);
    private final Map<Long, Transaction> activeTxns = new ConcurrentHashMap<>();
    
    private final LogManager logManager;
    private final LockManager lockManager;
    private Database db;

    public TransactionManager(LogManager logManager) {
        this.logManager = logManager;
        this.lockManager = new LockManager();
    }

    public void setDatabase(Database db) {
        this.db = db;
    }

    public long begin() {
        long id = nextTxnId.getAndIncrement();
        Transaction txn = new Transaction(id);
        activeTxns.put(id, txn);
        logManager.appendLog(new LogRecord(id, LogRecord.Type.BEGIN, null, null));
        return id;
    }

    public void addLogRecord(long txnId, LogRecord.Type type, String tableName, minidb.storage.Row row) {
        Transaction txn = activeTxns.get(txnId);
        if (txn != null) {
            LogRecord record = new LogRecord(txnId, type, tableName, row);
            txn.addOperation(record);
            logManager.appendLog(record); // Appended to WAL before modifying pages
        }
    }

    public void commit(long txnId) {
        if (!activeTxns.containsKey(txnId)) return;
        
        // Write COMMIT to WAL. Durability guarantees this is saved before we respond.
        logManager.appendLog(new LogRecord(txnId, LogRecord.Type.COMMIT, null, null));
        
        lockManager.releaseAll(txnId);
        activeTxns.remove(txnId);
    }

    public void rollback(long txnId) throws Exception {
        Transaction txn = activeTxns.get(txnId);
        if (txn == null) return;

        // Atomicity: Undo all modifications in reverse order
        List<LogRecord> ops = txn.getOperations();
        for (int i = ops.size() - 1; i >= 0; i--) {
            LogRecord op = ops.get(i);
            if (op.type == LogRecord.Type.INSERT) {
                // Undo insert -> Delete
                Column pkCol = db.getCatalog().getTable(op.tableName).getSchema().getPrimaryKey();
                Comparable<?> pkVal = (Comparable<?>) op.row.getValue(pkCol.getName());
                db.getTable(op.tableName).delete(pkVal);
            } else if (op.type == LogRecord.Type.DELETE) {
                // Undo delete -> Insert
                db.getTable(op.tableName).insert(op.row);
            }
        }

        logManager.appendLog(new LogRecord(txnId, LogRecord.Type.ROLLBACK, null, null));
        lockManager.releaseAll(txnId);
        activeTxns.remove(txnId);
    }
    
    public void acquireSharedLock(long txnId, String tableName) throws InterruptedException {
        lockManager.acquireShared(txnId, tableName);
    }

    public void acquireExclusiveLock(long txnId, String tableName) throws InterruptedException {
        lockManager.acquireExclusive(txnId, tableName);
    }
    
    public List<Long> getActiveTransactions() {
        return new ArrayList<>(activeTxns.keySet());
    }
    
    /**
     * Crash Recovery. Replays the WAL.
     */
    public void recover() throws Exception {
        List<LogRecord> logs = logManager.readAllLogs();
        if (logs.isEmpty()) return;
        
        System.out.println("Recovering database from WAL...");
        Map<Long, Transaction> uncommitted = new ConcurrentHashMap<>();
        
        for (LogRecord record : logs) {
            nextTxnId.set(Math.max(nextTxnId.get(), record.txnId + 1));
            
            if (record.type == LogRecord.Type.BEGIN) {
                uncommitted.put(record.txnId, new Transaction(record.txnId));
            } else if (record.type == LogRecord.Type.COMMIT || record.type == LogRecord.Type.ROLLBACK) {
                uncommitted.remove(record.txnId);
            } else {
                Transaction txn = uncommitted.get(record.txnId);
                if (txn != null) txn.addOperation(record);
            }
        }
        
        // Any remaining transactions in 'uncommitted' did not finish before crash.
        // We must undo them.
        for (Transaction txn : uncommitted.values()) {
            System.out.println("Rolling back uncommitted transaction " + txn.getId() + " from crash.");
            activeTxns.put(txn.getId(), txn);
            rollback(txn.getId());
        }
        System.out.println("Recovery complete.");
    }
}
