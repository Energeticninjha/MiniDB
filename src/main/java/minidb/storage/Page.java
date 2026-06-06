package minidb.storage;

import java.util.Arrays;

/**
 * Represents a single fixed-size memory page (e.g., 4KB).
 * CS Concept: Paging - Operating Systems divide memory into fixed-size chunks to manage it efficiently
 * and to transfer data between disk and RAM.
 */
public class Page {
    public static final int PAGE_SIZE = 4096;

    private final int pageId;
    private final byte[] data;
    private boolean isDirty; // True if the page has been modified and needs to be flushed to disk
    private int pinCount;    // Number of active users of this page (prevents eviction while in use)

    public Page(int pageId) {
        this.pageId = pageId;
        this.data = new byte[PAGE_SIZE];
        this.isDirty = false;
        this.pinCount = 0;
    }

    public Page(int pageId, byte[] data) {
        if (data.length != PAGE_SIZE) {
            throw new IllegalArgumentException("Data must be exactly " + PAGE_SIZE + " bytes");
        }
        this.pageId = pageId;
        this.data = Arrays.copyOf(data, PAGE_SIZE);
        this.isDirty = false;
        this.pinCount = 0;
    }

    public int getPageId() { return pageId; }
    public byte[] getData() { return data; }
    public boolean isDirty() { return isDirty; }
    public void setDirty(boolean dirty) { isDirty = dirty; }
    public int getPinCount() { return pinCount; }
    public void pin() { pinCount++; }
    public void unpin() { if (pinCount > 0) pinCount--; }
}
