package minidb.storage.index;

import minidb.storage.BufferPool;
import minidb.storage.Page;
import minidb.storage.RecordId;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Disk-Backed B+Tree Implementation.
 * 
 * CS Educational Concept: Why B+Trees are Disk-Friendly
 * 1. High Fanout (Order): A single node (page) can hold many keys. This keeps the tree very shallow 
 *    (e.g., 3-4 levels for millions of records), meaning very few disk I/Os to find any record.
 * 2. Pinning Strategy: We load a node into memory (BufferPool) only when needed, and 'pin' it 
 *    so it doesn't get evicted while we are modifying it. After modification, we unpin it and 
 *    mark it as 'dirty' so the BufferPool knows it must be flushed to disk.
 * 3. Serialization: Nodes are serialized into byte arrays that fit exactly into a 4KB Page.
 */
public class PersistentBPlusTree<K extends Comparable<K>> {
    private final BufferPool bufferPool;
    private int rootPageId;
    private final int order;

    public static class BTreeNode<K extends Comparable<K>> implements Serializable {
        private static final long serialVersionUID = 1L;
        boolean isLeaf;
        List<K> keys;
        List<Integer> children; // Page IDs
        List<RecordId> values;  // Record IDs
        int nextPageId;

        public BTreeNode(boolean isLeaf) {
            this.isLeaf = isLeaf;
            this.keys = new ArrayList<>();
            if (isLeaf) {
                this.values = new ArrayList<>();
                this.nextPageId = -1;
            } else {
                this.children = new ArrayList<>();
            }
        }
    }

    public PersistentBPlusTree(BufferPool bufferPool, int rootPageId, int order) {
        this.bufferPool = bufferPool;
        this.rootPageId = rootPageId;
        this.order = order;
    }

    public int getRootPageId() {
        return rootPageId;
    }

    // --- Serialization Helpers ---

    private byte[] serialize(BTreeNode<K> node) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(baos);
            oos.writeObject(node);
            byte[] bytes = baos.toByteArray();
            if (bytes.length > Page.PAGE_SIZE) {
                throw new RuntimeException("Serialized node exceeds page size! Size: " + bytes.length);
            }
            byte[] pageData = new byte[Page.PAGE_SIZE];
            System.arraycopy(bytes, 0, pageData, 0, bytes.length);
            return pageData;
        } catch (IOException e) {
            throw new RuntimeException("Failed to serialize node", e);
        }
    }

    @SuppressWarnings("unchecked")
    private BTreeNode<K> deserialize(byte[] data) {
        try {
            ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(data));
            return (BTreeNode<K>) ois.readObject();
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize node", e);
        }
    }

    // --- BufferPool Access Helpers ---

    private BTreeNode<K> getNode(int pageId) {
        try {
            Page page = bufferPool.getPage(pageId);
            byte[] data = page.getData();
            bufferPool.unpinPage(pageId, false);
            return deserialize(data);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void saveNode(int pageId, BTreeNode<K> node) {
        try {
            Page page = bufferPool.getPage(pageId);
            byte[] data = serialize(node);
            System.arraycopy(data, 0, page.getData(), 0, Page.PAGE_SIZE);
            bufferPool.unpinPage(pageId, true); // Mark dirty
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private int allocateNode(BTreeNode<K> node) {
        try {
            Page page = bufferPool.newPage();
            int pageId = page.getPageId();
            byte[] data = serialize(node);
            System.arraycopy(data, 0, page.getData(), 0, Page.PAGE_SIZE);
            bufferPool.unpinPage(pageId, true);
            return pageId;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // --- Core Operations ---

    public void insert(K key, RecordId rid) {
        if (rootPageId == -1) {
            BTreeNode<K> root = new BTreeNode<>(true);
            root.keys.add(key);
            root.values.add(rid);
            rootPageId = allocateNode(root);
            return;
        }

        InsertResult result = insertRecursive(rootPageId, key, rid);
        if (result != null) {
            BTreeNode<K> newRoot = new BTreeNode<>(false);
            newRoot.keys.add(result.splitKey);
            newRoot.children.add(rootPageId);
            newRoot.children.add(result.newPageId);
            rootPageId = allocateNode(newRoot);
        }
    }

    private class InsertResult {
        K splitKey;
        int newPageId;
        InsertResult(K splitKey, int newPageId) { 
            this.splitKey = splitKey; 
            this.newPageId = newPageId; 
        }
    }

    private InsertResult insertRecursive(int pageId, K key, RecordId rid) {
        BTreeNode<K> node = getNode(pageId);

        if (node.isLeaf) {
            int pos = 0;
            while (pos < node.keys.size() && key.compareTo(node.keys.get(pos)) > 0) pos++;
            node.keys.add(pos, key);
            node.values.add(pos, rid);

            if (node.keys.size() >= order) {
                // Split leaf
                BTreeNode<K> sibling = new BTreeNode<>(true);
                int mid = node.keys.size() / 2;
                
                sibling.keys.addAll(new ArrayList<>(node.keys.subList(mid, node.keys.size())));
                sibling.values.addAll(new ArrayList<>(node.values.subList(mid, node.values.size())));
                
                node.keys.subList(mid, node.keys.size()).clear();
                node.values.subList(mid, node.values.size()).clear();
                
                sibling.nextPageId = node.nextPageId;
                int siblingPageId = allocateNode(sibling);
                node.nextPageId = siblingPageId;
                
                saveNode(pageId, node);
                return new InsertResult(sibling.keys.get(0), siblingPageId);
            } else {
                saveNode(pageId, node);
                return null;
            }
        } else {
            int pos = 0;
            while (pos < node.keys.size() && key.compareTo(node.keys.get(pos)) >= 0) pos++;
            
            int childPageId = node.children.get(pos);
            InsertResult res = insertRecursive(childPageId, key, rid);
            
            if (res != null) {
                node.keys.add(pos, res.splitKey);
                node.children.add(pos + 1, res.newPageId);
                
                if (node.keys.size() >= order) {
                    // Split internal
                    BTreeNode<K> sibling = new BTreeNode<>(false);
                    int mid = node.keys.size() / 2;
                    K upKey = node.keys.get(mid);
                    
                    sibling.keys.addAll(new ArrayList<>(node.keys.subList(mid + 1, node.keys.size())));
                    sibling.children.addAll(new ArrayList<>(node.children.subList(mid + 1, node.children.size())));
                    
                    node.keys.subList(mid, node.keys.size()).clear();
                    node.children.subList(mid + 1, node.children.size()).clear();
                    
                    int siblingPageId = allocateNode(sibling);
                    saveNode(pageId, node);
                    
                    return new InsertResult(upKey, siblingPageId);
                } else {
                    saveNode(pageId, node);
                    return null;
                }
            }
            return null;
        }
    }

    public RecordId search(K key) {
        if (rootPageId == -1) return null;
        int currPageId = rootPageId;
        
        while (true) {
            BTreeNode<K> node = getNode(currPageId);
            if (node.isLeaf) {
                for (int i = 0; i < node.keys.size(); i++) {
                    if (node.keys.get(i).compareTo(key) == 0) {
                        return node.values.get(i);
                    }
                }
                return null;
            } else {
                int pos = 0;
                while (pos < node.keys.size() && key.compareTo(node.keys.get(pos)) >= 0) pos++;
                currPageId = node.children.get(pos);
            }
        }
    }

    public List<RecordId> rangeSearch(K startKey, K endKey) {
        List<RecordId> result = new ArrayList<>();
        if (rootPageId == -1) return result;
        
        int currPageId = rootPageId;
        while (true) {
            BTreeNode<K> node = getNode(currPageId);
            if (node.isLeaf) {
                boolean stop = false;
                while (currPageId != -1 && !stop) {
                    BTreeNode<K> leaf = getNode(currPageId);
                    for (int i = 0; i < leaf.keys.size(); i++) {
                        K k = leaf.keys.get(i);
                        if (k.compareTo(endKey) > 0) {
                            stop = true;
                            break;
                        }
                        if (k.compareTo(startKey) >= 0) {
                            result.add(leaf.values.get(i));
                        }
                    }
                    if (!stop) {
                        currPageId = leaf.nextPageId;
                    }
                }
                break;
            } else {
                int pos = 0;
                while (pos < node.keys.size() && startKey.compareTo(node.keys.get(pos)) >= 0) pos++;
                currPageId = node.children.get(pos);
            }
        }
        return result;
    }
    
    public List<RecordId> scanAll() {
        List<RecordId> result = new ArrayList<>();
        if (rootPageId == -1) return result;
        
        int currPageId = rootPageId;
        while (true) {
            BTreeNode<K> node = getNode(currPageId);
            if (node.isLeaf) {
                break;
            } else {
                currPageId = node.children.get(0);
            }
        }
        
        while (currPageId != -1) {
            BTreeNode<K> leaf = getNode(currPageId);
            result.addAll(leaf.values);
            currPageId = leaf.nextPageId;
        }
        return result;
    }
}
