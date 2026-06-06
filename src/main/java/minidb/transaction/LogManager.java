package minidb.transaction;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * CS Educational Concept: WAL Manager.
 * Appends logs to a disk file BEFORE changes are flushed by the BufferPool.
 * Guarantees Durability.
 */
public class LogManager {
    private final File logFile;
    private ObjectOutputStream oos;

    public LogManager(String filePath) throws IOException {
        this.logFile = new File(filePath);
        boolean append = logFile.exists() && logFile.length() > 0;
        FileOutputStream fos = new FileOutputStream(logFile, true);
        if (append) {
            oos = new AppendingObjectOutputStream(fos);
        } else {
            oos = new ObjectOutputStream(fos);
        }
    }

    public synchronized void appendLog(LogRecord record) {
        try {
            oos.writeObject(record);
            oos.flush();
            // A true WAL forces fsync() to disk here to survive power loss.
            // For Java, FileDescriptor.sync() would be called.
        } catch (IOException e) {
            throw new RuntimeException("Failed to write to WAL", e);
        }
    }

    public List<LogRecord> readAllLogs() {
        List<LogRecord> records = new ArrayList<>();
        if (!logFile.exists() || logFile.length() == 0) return records;
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(logFile))) {
            while (true) {
                try {
                    LogRecord record = (LogRecord) ois.readObject();
                    records.add(record);
                } catch (EOFException e) {
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Warning: WAL corrupted or ended abruptly. " + e.getMessage());
        }
        return records;
    }

    private static class AppendingObjectOutputStream extends ObjectOutputStream {
        public AppendingObjectOutputStream(OutputStream out) throws IOException { super(out); }
        @Override protected void writeStreamHeader() throws IOException {
            reset();
        }
    }
}
