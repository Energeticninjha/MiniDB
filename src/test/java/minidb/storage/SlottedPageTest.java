package minidb.storage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlottedPageTest {

    @Test
    void testInsertAndReadRecord() {
        Page rawPage = new Page(1);
        SlottedPage slottedPage = new SlottedPage(rawPage);

        assertEquals(0, slottedPage.getNumRecords());
        assertEquals(Page.PAGE_SIZE, slottedPage.getFreeSpacePointer());

        byte[] record1 = "Hello, DB!".getBytes();
        int slot1 = slottedPage.insertRecord(record1);

        assertEquals(0, slot1);
        assertEquals(1, slottedPage.getNumRecords());

        byte[] record2 = "Second Record".getBytes();
        int slot2 = slottedPage.insertRecord(record2);

        assertEquals(1, slot2);
        assertEquals(2, slottedPage.getNumRecords());

        // Read back
        assertArrayEquals(record1, slottedPage.getRecord(slot1));
        assertArrayEquals(record2, slottedPage.getRecord(slot2));
    }
    
    @Test
    void testDeleteRecord() {
        Page rawPage = new Page(1);
        SlottedPage slottedPage = new SlottedPage(rawPage);
        
        byte[] record1 = "Rec1".getBytes();
        int slot1 = slottedPage.insertRecord(record1);
        
        slottedPage.deleteRecord(slot1);
        assertNull(slottedPage.getRecord(slot1));
    }
}
