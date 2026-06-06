package minidb.storage;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents a generic row in a table.
 * Uses a Map to store column name to value mappings.
 */
public class Row implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private final Map<String, Object> values;
    
    public Row() {
        this.values = new HashMap<>();
    }
    
    public void setValue(String columnName, Object value) {
        values.put(columnName, value);
    }
    
    public Object getValue(String columnName) {
        return values.get(columnName);
    }
    
    /**
     * Serializes the row into a byte array so it can be stored in a SlottedPage.
     */
    public byte[] toBytes() {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(baos);
            oos.writeObject(values);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to serialize row", e);
        }
    }
    
    /**
     * Deserializes a byte array back into a Row.
     */
    @SuppressWarnings("unchecked")
    public static Row fromBytes(byte[] data) {
        try {
            ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(data));
            Map<String, Object> vals = (Map<String, Object>) ois.readObject();
            Row row = new Row();
            row.values.putAll(vals);
            return row;
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize row", e);
        }
    }
    
    @Override
    public String toString() { 
        return "Row" + values.toString(); 
    }
}
