package minidb.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class BufferPoolTest {
    private static final String TEST_FILE = "test_buffer_pool.db";
    private Pager pager;
    private BufferPool bufferPool;

    @BeforeEach
    void setUp() throws IOException {
        File file = new File(TEST_FILE);
        if (file.exists()) {
            file.delete();
        }
        pager = new Pager(TEST_FILE);
        bufferPool = new BufferPool(pager, 3); // Small capacity of 3 to test LRU
    }

    @AfterEach
    void tearDown() throws IOException {
        pager.close();
        File file = new File(TEST_FILE);
        if (file.exists()) {
            file.delete();
        }
    }

    @Test
    void testCacheHitAndMiss() throws IOException {
        Page p0 = bufferPool.newPage();
        p0.getData()[0] = 1;
        bufferPool.unpinPage(0, true);

        Page p1 = bufferPool.newPage();
        p1.getData()[0] = 2;
        bufferPool.unpinPage(1, true);

        // Fetching p0 should be a cache hit, but transparent to us
        Page fetchedP0 = bufferPool.getPage(0);
        assertEquals(1, fetchedP0.getData()[0]);
        bufferPool.unpinPage(0, false);
    }

    @Test
    void testLRUEviction() throws IOException {
        for (int i = 0; i < 4; i++) {
            Page p = bufferPool.newPage();
            p.getData()[0] = (byte) i;
            bufferPool.unpinPage(i, true);
        }
        
        // We added 4 pages, capacity is 3. Page 0 should have been evicted to disk.
        // Let's verify page 0 was actually written to disk by reading directly from Pager
        Page diskP0 = pager.readPage(0);
        assertEquals(0, diskP0.getData()[0]);

        // When we fetch page 0 again, it should be read from disk and evict page 1.
        Page fetchedP0 = bufferPool.getPage(0);
        assertEquals(0, fetchedP0.getData()[0]);
        bufferPool.unpinPage(0, false);
        
        // Flush remaining to disk and close
        bufferPool.flushAllPages();
    }
}
