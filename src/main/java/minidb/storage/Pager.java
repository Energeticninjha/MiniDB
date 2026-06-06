package minidb.storage;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Disk Manager / Pager.
 * Responsible for reading and writing fixed-size pages to/from disk.
 * CS Concept: File I/O & Persistent Storage - Translates page IDs to file offsets.
 */
public class Pager {
    private final File file;
    private final RandomAccessFile randomAccessFile;
    private int numPages;

    public Pager(String fileName) throws IOException {
        this.file = new File(fileName);
        this.randomAccessFile = new RandomAccessFile(this.file, "rw");
        
        // Calculate number of pages based on file size
        long fileLength = this.file.length();
        this.numPages = (int) (fileLength / Page.PAGE_SIZE);
    }

    /**
     * Reads a page from disk.
     */
    public Page readPage(int pageId) throws IOException {
        if (pageId >= numPages) {
            throw new IllegalArgumentException("Page ID " + pageId + " is out of bounds");
        }

        long offset = (long) pageId * Page.PAGE_SIZE;
        randomAccessFile.seek(offset);

        byte[] data = new byte[Page.PAGE_SIZE];
        randomAccessFile.readFully(data);

        return new Page(pageId, data);
    }

    /**
     * Writes a page to disk.
     */
    public void writePage(Page page) throws IOException {
        long offset = (long) page.getPageId() * Page.PAGE_SIZE;
        randomAccessFile.seek(offset);
        randomAccessFile.write(page.getData());
        
        // Update numPages if we wrote past the end
        if (page.getPageId() >= numPages) {
            numPages = page.getPageId() + 1;
        }
    }

    /**
     * Allocates a new blank page at the end of the file.
     */
    public Page allocateNewPage() throws IOException {
        int newPageId = numPages;
        Page newPage = new Page(newPageId);
        writePage(newPage); // Persist immediately or wait for buffer pool to flush
        return newPage;
    }

    public int getNumPages() {
        return numPages;
    }

    public void close() throws IOException {
        randomAccessFile.close();
    }
}
