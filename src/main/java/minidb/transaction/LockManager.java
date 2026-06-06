package minidb.transaction;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * CS Educational Concept: Two-Phase Locking (2PL).
 * Ensures Serializable Isolation by acquiring locks before access and holding them until commit/rollback.
 * This toy DB implements Table-Level Locking (simpler than row-level).
 */
public class LockManager {
    private static class LockState {
        Set<Long> sharedLocks = new HashSet<>();
        Long exclusiveLock = null;
    }

    private final Map<String, LockState> tableLocks = new HashMap<>();

    public synchronized void acquireShared(long txnId, String tableName) throws InterruptedException {
        LockState state = tableLocks.computeIfAbsent(tableName, k -> new LockState());
        
        // Wait if ANY other transaction holds an Exclusive lock
        while (state.exclusiveLock != null && !state.exclusiveLock.equals(txnId)) {
            wait();
        }
        state.sharedLocks.add(txnId);
    }

    public synchronized void acquireExclusive(long txnId, String tableName) throws InterruptedException {
        LockState state = tableLocks.computeIfAbsent(tableName, k -> new LockState());
        
        // Wait if ANY other txn holds ANY lock (Shared or Exclusive)
        while ( (state.exclusiveLock != null && !state.exclusiveLock.equals(txnId)) || 
                (!state.sharedLocks.isEmpty() && !(state.sharedLocks.size() == 1 && state.sharedLocks.contains(txnId))) ) {
            wait();
        }
        
        // Upgrade from shared to exclusive
        state.exclusiveLock = txnId;
    }

    public synchronized void releaseAll(long txnId) {
        for (LockState state : tableLocks.values()) {
            state.sharedLocks.remove(txnId);
            if (state.exclusiveLock != null && state.exclusiveLock.equals(txnId)) {
                state.exclusiveLock = null;
            }
        }
        notifyAll(); // Wake up any blocked threads waiting for locks
    }
}
