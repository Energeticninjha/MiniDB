package minidb.storage;

import minidb.metadata.TableMetadata;
import minidb.storage.index.PersistentBPlusTree;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * High-level Table abstraction.
 * 
 * Ties together Metadata (Schema), Heap File (SlottedPages), and Index (B+Tree).
 * CS Educational Concept: Data Organization.
 * The B+Tree is just the index (like an index in a book).
 * The heap file (SlottedPages) is where the actual records are stored (like the book's pages).
 */
public class Table {
    private final TableMetadata metadata;
    private final BufferPool bufferPool;
    @SuppressWarnings("rawtypes")
    private final PersistentBPlusTree index;
    
    // For heap file allocation, track the last page we used for inserting to avoid scanning for free space.
    private int lastDataPageId;

    public Table(TableMetadata metadata, BufferPool bufferPool) {
        this.metadata = metadata;
        this.bufferPool = bufferPool;
        
        // Initialize the disk-backed index. Order is set to 20 for demonstration (fits in page).
        this.index = new PersistentBPlusTree<>(bufferPool, metadata.getRootPageId(), 20);
        this.lastDataPageId = metadata.getFirstDataPageId();
    }
    
    /**
     * Inserts a record.
     * 1. Appends the row to the heap file (SlottedPage).
     * 2. Inserts the resulting RecordId into the B+Tree using the primary key.
     */
    public void insert(Row row) throws IOException {
        // 1. Insert into Heap File (SlottedPage)
        byte[] recordData = row.toBytes();
        RecordId rid = appendToHeap(recordData);
        
        // 2. Insert into Index
        String pkName = metadata.getSchema().getPrimaryKey().getName();
        @SuppressWarnings("rawtypes")
        Comparable pkValue = (Comparable) row.getValue(pkName);
        
        index.insert(pkValue, rid);
        
        // Update root page id if the B+Tree generated a new root
        metadata.setRootPageId(index.getRootPageId());
    }
    
    private RecordId appendToHeap(byte[] recordData) throws IOException {
        SlottedPage sp;
        Page page;
        if (lastDataPageId == -1) {
            page = bufferPool.newPage();
            lastDataPageId = page.getPageId();
            metadata.setFirstDataPageId(lastDataPageId);
            sp = new SlottedPage(page);
        } else {
            page = bufferPool.getPage(lastDataPageId);
            sp = new SlottedPage(page);
        }
        
        int slotId = sp.insertRecord(recordData);
        if (slotId == -1) {
            // Not enough space on this page, allocate a new one
            bufferPool.unpinPage(page.getPageId(), false); // Unpin old
            
            page = bufferPool.newPage();
            lastDataPageId = page.getPageId();
            sp = new SlottedPage(page);
            slotId = sp.insertRecord(recordData);
        }
        
        bufferPool.unpinPage(page.getPageId(), true); // Unpin and mark dirty
        return new RecordId(lastDataPageId, slotId);
    }
    
    /**
     * Look up a record by its Primary Key using the B+Tree.
     */
    public Row get(Comparable<?> pkValue) throws IOException {
        @SuppressWarnings("rawtypes")
        RecordId rid = index.search((Comparable) pkValue);
        if (rid == null) return null;
        
        Page page = bufferPool.getPage(rid.getPageId());
        SlottedPage sp = new SlottedPage(page);
        byte[] data = sp.getRecord(rid.getSlotId());
        bufferPool.unpinPage(page.getPageId(), false);
        
        if (data == null) return null;
        return Row.fromBytes(data);
    }
    
    /**
     * Logically delete a record.
     */
    public void delete(Comparable<?> pkValue) throws IOException {
        @SuppressWarnings("rawtypes")
        RecordId rid = index.search((Comparable) pkValue);
        if (rid == null) return;
        
        Page page = bufferPool.getPage(rid.getPageId());
        SlottedPage sp = new SlottedPage(page);
        sp.deleteRecord(rid.getSlotId());
        bufferPool.unpinPage(page.getPageId(), true);
    }
    
    /**
     * Scans all records by traversing the B+Tree leaf nodes.
     */
    public List<Row> scan() throws IOException {
        List<RecordId> rids = index.scanAll();
        List<Row> rows = new ArrayList<>();
        
        for (RecordId rid : rids) {
            Page page = bufferPool.getPage(rid.getPageId());
            SlottedPage sp = new SlottedPage(page);
            byte[] data = sp.getRecord(rid.getSlotId());
            bufferPool.unpinPage(page.getPageId(), false);
            
            if (data != null) {
                rows.add(Row.fromBytes(data));
            }
        }
        return rows;
    }
    
    public TableMetadata getMetadata() {
        return metadata;
    }
}
