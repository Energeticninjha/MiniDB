package minidb;

import minidb.metadata.Catalog;
import minidb.metadata.TableMetadata;
import minidb.storage.BufferPool;
import minidb.storage.Pager;
import minidb.storage.Table;
import minidb.transaction.LogManager;
import minidb.transaction.TransactionManager;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * High-level Database class tying together the physical storage, metadata catalog, and transaction manager.
 */
public class Database {
    private final Pager pager;
    private final BufferPool bufferPool;
    private final Catalog catalog;
    private final Map<String, Table> openTables;
    private final TransactionManager txnManager;

    public Database(String dbFilePath, String catalogPath, String logPath) throws Exception {
        this.pager = new Pager(dbFilePath);
        this.bufferPool = new BufferPool(pager, 100);
        this.catalog = new Catalog(catalogPath);
        this.openTables = new HashMap<>();
        
        LogManager logManager = new LogManager(logPath);
        this.txnManager = new TransactionManager(logManager);
        this.txnManager.setDatabase(this);
        
        // 1. Recover uncommitted transactions from WAL
        this.txnManager.recover();
        
        // 2. Flush any recovered changes immediately back to disk
        this.bufferPool.flushAllPages();
    }

    public Catalog getCatalog() { return catalog; }
    public BufferPool getBufferPool() { return bufferPool; }
    public TransactionManager getTxnManager() { return txnManager; }

    public Table getTable(String name) {
        if (openTables.containsKey(name.toLowerCase())) {
            return openTables.get(name.toLowerCase());
        }
        TableMetadata meta = catalog.getTable(name);
        if (meta == null) return null;
        
        Table table = new Table(meta, bufferPool);
        openTables.put(name.toLowerCase(), table);
        return table;
    }

    public void registerTable(TableMetadata meta) {
        catalog.addTable(meta);
        openTables.put(meta.getTableName().toLowerCase(), new Table(meta, bufferPool));
    }

    public void close() throws Exception {
        bufferPool.flushAllPages();
        for (Table table : openTables.values()) {
            catalog.updateTable(table.getMetadata());
        }
        pager.close();
    }
}
