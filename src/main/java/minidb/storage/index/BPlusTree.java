package minidb.storage.index;

import minidb.storage.RecordId;

import java.util.ArrayList;
import java.util.List;

/**
 * In-Memory B+Tree Implementation.
 * CS Concept: B+Tree Data Structure.
 * B+Trees are heavily used in DBMS for indexing because they have high fanout (branching factor),
 * which drastically reduces the height of the tree. This means fewer disk I/Os to find a record.
 * 
 * In a B+Tree:
 * 1. All values (RecordIds) are stored in the leaf nodes.
 * 2. Internal nodes only store keys to guide the search.
 * 3. Leaf nodes are linked together to support efficient range scans.
 * 
 * Note: This is an in-memory version for Phase 3, Step 1.
 * Later, this will be integrated with the BufferPool to serialize nodes to disk pages.
 */
public class BPlusTree<K extends Comparable<K>> {
    
    // Order (m) determines the maximum number of children an internal node can have.
    // Max keys per node = m - 1
    // Min children for internal node = ceil(m/2)
    // Min keys for leaf node = floor((m-1)/2)
    private final int order;
    private Node root;

    public BPlusTree(int order) {
        if (order < 3) {
            throw new IllegalArgumentException("Order must be at least 3 for a valid B+Tree.");
        }
        this.order = order;
        this.root = new LeafNode(); // Tree starts with an empty leaf node
    }

    // --- Node Definitions ---

    private abstract class Node {
        List<K> keys;
        
        Node() {
            this.keys = new ArrayList<>();
        }
        
        abstract boolean isLeaf();
        abstract boolean isOverflow();
        abstract SplitResult split();
    }

    private class InternalNode extends Node {
        List<Node> children;

        InternalNode() {
            super();
            this.children = new ArrayList<>();
        }

        @Override
        boolean isLeaf() { return false; }

        @Override
        boolean isOverflow() {
            return children.size() > order;
        }

        @Override
        SplitResult split() {
            int mid = keys.size() / 2;
            K splitKey = keys.get(mid);
            
            InternalNode sibling = new InternalNode();
            
            // Move half of keys and children to sibling
            // Sibling gets keys from mid+1 to end
            sibling.keys.addAll(new ArrayList<>(keys.subList(mid + 1, keys.size())));
            sibling.children.addAll(new ArrayList<>(children.subList(mid + 1, children.size())));
            
            // Current node keeps up to mid. The splitKey is pushed UP, so it's removed from here.
            keys.subList(mid, keys.size()).clear();
            children.subList(mid + 1, children.size()).clear();
            
            return new SplitResult(splitKey, sibling);
        }
    }

    private class LeafNode extends Node {
        List<RecordId> values;
        LeafNode next; // Pointer to next leaf for range scans

        LeafNode() {
            super();
            this.values = new ArrayList<>();
        }

        @Override
        boolean isLeaf() { return true; }

        @Override
        boolean isOverflow() {
            return keys.size() > order - 1;
        }

        @Override
        SplitResult split() {
            int mid = keys.size() / 2;
            K splitKey = keys.get(mid); // In a leaf, the split key is COPIED up, not removed from leaf.
            
            LeafNode sibling = new LeafNode();
            
            sibling.keys.addAll(new ArrayList<>(keys.subList(mid, keys.size())));
            sibling.values.addAll(new ArrayList<>(values.subList(mid, values.size())));
            
            keys.subList(mid, keys.size()).clear();
            values.subList(mid, values.size()).clear();
            
            // Link the leaves
            sibling.next = this.next;
            this.next = sibling;
            
            return new SplitResult(splitKey, sibling);
        }
    }

    private class SplitResult {
        K key;
        Node rightNode;

        SplitResult(K key, Node rightNode) {
            this.key = key;
            this.rightNode = rightNode;
        }
    }

    // --- Search ---

    public RecordId search(K key) {
        if (root == null) return null;
        LeafNode leaf = findLeafNode(root, key);
        for (int i = 0; i < leaf.keys.size(); i++) {
            if (leaf.keys.get(i).compareTo(key) == 0) {
                return leaf.values.get(i);
            }
        }
        return null; // Not found
    }

    private LeafNode findLeafNode(Node node, K key) {
        if (node.isLeaf()) {
            return (LeafNode) node;
        }
        InternalNode internal = (InternalNode) node;
        
        // Find the first key strictly greater than the search key
        int i = 0;
        while (i < internal.keys.size() && key.compareTo(internal.keys.get(i)) >= 0) {
            i++;
        }
        return findLeafNode(internal.children.get(i), key);
    }

    // --- Range Search ---
    
    public List<RecordId> rangeSearch(K startKey, K endKey) {
        List<RecordId> result = new ArrayList<>();
        if (root == null) return result;
        
        LeafNode leaf = findLeafNode(root, startKey);
        while (leaf != null) {
            for (int i = 0; i < leaf.keys.size(); i++) {
                K k = leaf.keys.get(i);
                if (k.compareTo(endKey) > 0) {
                    return result; // Passed the end key
                }
                if (k.compareTo(startKey) >= 0) {
                    result.add(leaf.values.get(i));
                }
            }
            leaf = leaf.next;
        }
        return result;
    }

    // --- Insertion ---

    public void insert(K key, RecordId recordId) {
        if (root == null) {
            root = new LeafNode();
        }
        SplitResult result = insertRecursive(root, key, recordId);
        
        // If the root was split, we need to create a new root
        if (result != null) {
            InternalNode newRoot = new InternalNode();
            newRoot.keys.add(result.key);
            newRoot.children.add(root);
            newRoot.children.add(result.rightNode);
            root = newRoot;
        }
    }

    private SplitResult insertRecursive(Node node, K key, RecordId recordId) {
        if (node.isLeaf()) {
            LeafNode leaf = (LeafNode) node;
            // Insert into sorted position
            int i = 0;
            while (i < leaf.keys.size() && key.compareTo(leaf.keys.get(i)) > 0) {
                i++;
            }
            
            // Handle duplicate keys by updating or rejecting. For simplicity, we just update here.
            if (i < leaf.keys.size() && key.compareTo(leaf.keys.get(i)) == 0) {
                leaf.values.set(i, recordId);
                return null;
            }
            
            leaf.keys.add(i, key);
            leaf.values.add(i, recordId);
            
            if (leaf.isOverflow()) {
                return leaf.split();
            }
            return null;
        } else {
            InternalNode internal = (InternalNode) node;
            int i = 0;
            while (i < internal.keys.size() && key.compareTo(internal.keys.get(i)) >= 0) {
                i++;
            }
            
            SplitResult result = insertRecursive(internal.children.get(i), key, recordId);
            
            // If child was split, we need to insert the new key and pointer into this node
            if (result != null) {
                // i is the correct position to insert the new key
                internal.keys.add(i, result.key);
                internal.children.add(i + 1, result.rightNode);
                
                if (internal.isOverflow()) {
                    return internal.split();
                }
            }
            return null;
        }
    }

    // Utility for testing
    public int getHeight() {
        if (root == null) return 0;
        int height = 1;
        Node curr = root;
        while (!curr.isLeaf()) {
            height++;
            curr = ((InternalNode) curr).children.get(0);
        }
        return height;
    }
}
