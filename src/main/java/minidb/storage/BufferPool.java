package minidb.storage;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Buffer Pool (Page Cache).
 * CS Concept: Caching and LRU Eviction Policy (Operating Systems).
 * Maintains a pool of in-memory pages to minimize disk I/O.
 */
public class BufferPool {
    private final Pager pager;
    private final int capacity;
    
    // We use a LinkedHashMap with accessOrder = true to easily implement LRU caching
    private final LinkedHashMap<Integer, Page> pageCache;

    public BufferPool(Pager pager, int capacity) {
        this.pager = pager;
        this.capacity = capacity;
        
        // true for access-order (LRU), false for insertion-order
        this.pageCache = new LinkedHashMap<>(capacity, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, Page> eldest) {
                // If the cache exceeds capacity, attempt to evict
                if (size() > BufferPool.this.capacity) {
                    Page evictedPage = eldest.getValue();
                    // We cannot evict pinned pages
                    if (evictedPage.getPinCount() > 0) {
                        throw new IllegalStateException("Cannot evict page " + evictedPage.getPageId() + " because it is pinned.");
                    }
                    
                    // Flush to disk if dirty
                    if (evictedPage.isDirty()) {
                        try {
                            BufferPool.this.pager.writePage(evictedPage);
                        } catch (IOException e) {
                            throw new RuntimeException("Failed to write dirty page to disk during eviction", e);
                        }
                    }
                    return true; // Remove the eldest entry
                }
                return false;
            }
        };
    }

    /**
     * Fetches a page, prioritizing the cache, then reading from disk if necessary.
     */
    public Page getPage(int pageId) throws IOException {
        if (pageCache.containsKey(pageId)) {
            Page page = pageCache.get(pageId);
            page.pin(); // Mark as in-use
            return page;
        }

        // Cache miss - read from disk
        Page page = pager.readPage(pageId);
        page.pin();
        pageCache.put(pageId, page);
        return page;
    }

    /**
     * Creates a new page and adds it to the cache.
     */
    public Page newPage() throws IOException {
        Page page = pager.allocateNewPage();
        page.pin();
        pageCache.put(page.getPageId(), page);
        return page;
    }

    /**
     * Unpins a page so it can be evicted if necessary.
     * @param isDirty true if the page was modified during its use
     */
    public void unpinPage(int pageId, boolean isDirty) {
        Page page = pageCache.get(pageId);
        if (page != null) {
            page.unpin();
            if (isDirty) {
                page.setDirty(true);
            }
        }
    }

    /**
     * Flushes all dirty pages to disk.
     */
    public void flushAllPages() throws IOException {
        for (Page page : pageCache.values()) {
            if (page.isDirty()) {
                pager.writePage(page);
                page.setDirty(false);
            }
        }
    }
}
