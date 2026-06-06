package minidb.net;

/**
 * CS Educational Concept: Application Layer Protocol.
 * Defines the contract between the DB Client and the DB Server.
 */
public class Protocol {
    public static final int DEFAULT_PORT = 5432; // Standard PostgreSQL port for fun!
    
    // We need a marker to let the client know that the server has finished sending the response.
    // Otherwise, the client's `in.readLine()` will block forever waiting for more data.
    public static final String EOF_MARKER = "___MINIDB_EOF___";
}
