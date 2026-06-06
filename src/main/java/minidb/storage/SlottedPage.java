package minidb.storage;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Slotted Page format.
 * CS Concept: Database page layout.
 * Pages need to store records (rows). A slotted page architecture handles variable-length records.
 * The page has a header, an array of slots (pointers to records), and the records themselves growing from the end of the page.
 * 
 * Layout:
 * [Header]
 *   - numRecords (4 bytes)
 *   - freeSpacePointer (4 bytes)
 * [Slot Array]
 *   - Slot 1 (offset: 4 bytes, length: 4 bytes)
 *   - Slot 2 (offset: 4 bytes, length: 4 bytes)
 *   ...
 * [Free Space] -> <- [Records (growing backwards)]
 */
public class SlottedPage {
    private final Page page;
    private final ByteBuffer buffer;

    public static final int HEADER_SIZE = 8; // 4 bytes for numRecords, 4 bytes for freeSpacePointer
    public static final int SLOT_SIZE = 8;   // 4 bytes for offset, 4 bytes for length

    public SlottedPage(Page page) {
        this.page = page;
        this.buffer = ByteBuffer.wrap(page.getData());
        
        // Initialize if it's a completely new page (assuming empty pages are all zeros)
        // A simple heuristic: if freeSpacePointer is 0, initialize it.
        if (getFreeSpacePointer() == 0) {
            setNumRecords(0);
            setFreeSpacePointer(Page.PAGE_SIZE);
            page.setDirty(true);
        }
    }

    public int getNumRecords() {
        return buffer.getInt(0);
    }

    private void setNumRecords(int num) {
        buffer.putInt(0, num);
    }

    public int getFreeSpacePointer() {
        return buffer.getInt(4);
    }

    private void setFreeSpacePointer(int ptr) {
        buffer.putInt(4, ptr);
    }

    /**
     * Inserts a record into the page if there is enough space.
     * @param record The byte array of the record.
     * @return The slot ID (index) if successful, -1 if not enough space.
     */
    public int insertRecord(byte[] record) {
        int numRecords = getNumRecords();
        int freeSpacePtr = getFreeSpacePointer();
        int neededSpace = record.length + SLOT_SIZE;
        int availableSpace = freeSpacePtr - (HEADER_SIZE + numRecords * SLOT_SIZE);

        if (neededSpace > availableSpace) {
            return -1; // Not enough space
        }

        // Allocate space at the end
        freeSpacePtr -= record.length;
        setFreeSpacePointer(freeSpacePtr);

        // Write the record
        buffer.position(freeSpacePtr);
        buffer.put(record);

        // Create the slot
        int slotOffset = HEADER_SIZE + numRecords * SLOT_SIZE;
        buffer.putInt(slotOffset, freeSpacePtr);
        buffer.putInt(slotOffset + 4, record.length);

        int slotId = numRecords;
        setNumRecords(numRecords + 1);
        
        page.setDirty(true);
        return slotId;
    }

    /**
     * Reads a record from a specific slot.
     */
    public byte[] getRecord(int slotId) {
        int numRecords = getNumRecords();
        if (slotId < 0 || slotId >= numRecords) {
            throw new IllegalArgumentException("Invalid slot ID: " + slotId);
        }

        int slotOffset = HEADER_SIZE + slotId * SLOT_SIZE;
        int recordOffset = buffer.getInt(slotOffset);
        int recordLength = buffer.getInt(slotOffset + 4);

        // If a record is deleted, length might be marked as -1 or 0
        if (recordLength <= 0) {
            return null; // Deleted
        }

        byte[] record = new byte[recordLength];
        buffer.position(recordOffset);
        buffer.get(record);
        return record;
    }
    
    /**
     * Logical deletion: mark length as -1.
     */
    public void deleteRecord(int slotId) {
        int numRecords = getNumRecords();
        if (slotId >= 0 && slotId < numRecords) {
            int slotOffset = HEADER_SIZE + slotId * SLOT_SIZE;
            buffer.putInt(slotOffset + 4, -1); // Mark length as -1 for deleted
            page.setDirty(true);
        }
    }

    public Page getPage() {
        return page;
    }
}
