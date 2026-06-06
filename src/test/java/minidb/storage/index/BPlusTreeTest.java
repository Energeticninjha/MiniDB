package minidb.storage.index;

import minidb.storage.RecordId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BPlusTreeTest {

    @Test
    void testInsertAndSearchInt() {
        BPlusTree<Integer> tree = new BPlusTree<>(3); // Small order to force splits quickly
        
        for (int i = 1; i <= 10; i++) {
            tree.insert(i, new RecordId(i, 0));
        }

        assertEquals(new RecordId(5, 0), tree.search(5));
        assertEquals(new RecordId(10, 0), tree.search(10));
        assertNull(tree.search(11));
        
        // Tree should have grown in height
        assertTrue(tree.getHeight() > 1);
    }

    @Test
    void testInsertAndSearchString() {
        BPlusTree<String> tree = new BPlusTree<>(4);
        
        tree.insert("apple", new RecordId(1, 1));
        tree.insert("banana", new RecordId(2, 2));
        tree.insert("cherry", new RecordId(3, 3));
        tree.insert("date", new RecordId(4, 4));
        tree.insert("elderberry", new RecordId(5, 5));

        assertEquals(new RecordId(3, 3), tree.search("cherry"));
        assertNull(tree.search("fig"));
    }

    @Test
    void testRangeSearch() {
        BPlusTree<Integer> tree = new BPlusTree<>(4);
        for (int i = 10; i <= 100; i += 10) {
            tree.insert(i, new RecordId(i, 0));
        }

        List<RecordId> results = tree.rangeSearch(30, 70);
        assertEquals(5, results.size());
        assertEquals(30, results.get(0).getPageId());
        assertEquals(70, results.get(4).getPageId());
    }
    
    @Test
    void testDuplicateKeyUpdate() {
        BPlusTree<Integer> tree = new BPlusTree<>(3);
        tree.insert(1, new RecordId(1, 1));
        tree.insert(1, new RecordId(2, 2)); // Update the key
        
        assertEquals(new RecordId(2, 2), tree.search(1));
    }
}
