package minidb.storage.index;

import minidb.storage.BufferPool;
import minidb.storage.Pager;
import minidb.storage.RecordId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PersistentBPlusTreeTest {
    private File dbFile;
    private Pager pager;
    private BufferPool bufferPool;

    @BeforeEach
    void setUp() throws Exception {
        dbFile = new File("test_persistent_bptree.db");
        if (dbFile.exists()) dbFile.delete();
        pager = new Pager(dbFile.getPath());
        bufferPool = new BufferPool(pager, 20);
    }

    @AfterEach
    void tearDown() throws Exception {
        pager.close();
        if (dbFile.exists()) dbFile.delete();
    }

    @Test
    void testInsertAndSearch() throws Exception {
        PersistentBPlusTree<Integer> tree = new PersistentBPlusTree<>(bufferPool, -1, 4);
        
        for (int i = 1; i <= 20; i++) {
            tree.insert(i, new RecordId(i, i * 10));
        }
        
        for (int i = 1; i <= 20; i++) {
            RecordId rid = tree.search(i);
            assertNotNull(rid);
            assertEquals(i, rid.getPageId());
            assertEquals(i * 10, rid.getSlotId());
        }
        
        assertNull(tree.search(100));
    }
    
    @Test
    void testRangeSearch() throws Exception {
        PersistentBPlusTree<Integer> tree = new PersistentBPlusTree<>(bufferPool, -1, 4);
        
        for (int i = 1; i <= 10; i++) {
            tree.insert(i, new RecordId(i, i));
        }
        
        List<RecordId> results = tree.rangeSearch(3, 7);
        assertEquals(5, results.size());
        assertEquals(3, results.get(0).getPageId());
        assertEquals(7, results.get(4).getPageId());
    }
    
    @Test
    void testPersistence() throws Exception {
        PersistentBPlusTree<Integer> tree = new PersistentBPlusTree<>(bufferPool, -1, 4);
        tree.insert(99, new RecordId(99, 999));
        tree.insert(100, new RecordId(100, 1000));
        
        int rootId = tree.getRootPageId();
        
        bufferPool.flushAllPages();
        pager.close();
        
        // Reopen DB
        Pager newPager = new Pager(dbFile.getPath());
        BufferPool newBufferPool = new BufferPool(newPager, 20);
        PersistentBPlusTree<Integer> reopenedTree = new PersistentBPlusTree<>(newBufferPool, rootId, 4);
        
        RecordId r99 = reopenedTree.search(99);
        assertNotNull(r99);
        assertEquals(999, r99.getSlotId());
        
        RecordId r100 = reopenedTree.search(100);
        assertNotNull(r100);
        assertEquals(1000, r100.getSlotId());
        
        newPager.close();
    }
}
