package minidb.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class PagerTest {
    private static final String TEST_FILE = "test_pager.db";
    private Pager pager;

    @BeforeEach
    void setUp() throws IOException {
        File file = new File(TEST_FILE);
        if (file.exists()) {
            file.delete();
        }
        pager = new Pager(TEST_FILE);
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
    void testAllocateAndReadPage() throws IOException {
        Page newPage = pager.allocateNewPage();
        assertEquals(0, newPage.getPageId());

        // Modify the page data
        byte[] data = newPage.getData();
        data[0] = 42;
        data[4095] = 99;
        
        pager.writePage(newPage);

        Page readPage = pager.readPage(0);
        assertEquals(42, readPage.getData()[0]);
        assertEquals(99, readPage.getData()[4095]);
    }
    
    @Test
    void testMultiplePages() throws IOException {
        Page page0 = pager.allocateNewPage();
        Page page1 = pager.allocateNewPage();
        
        page0.getData()[0] = 10;
        page1.getData()[0] = 20;
        
        pager.writePage(page0);
        pager.writePage(page1);
        
        assertEquals(2, pager.getNumPages());
        assertEquals(10, pager.readPage(0).getData()[0]);
        assertEquals(20, pager.readPage(1).getData()[0]);
    }
}
