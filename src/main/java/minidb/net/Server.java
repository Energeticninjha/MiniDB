package minidb.net;

import minidb.Database;
import minidb.executor.StatementExecutor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * CS Educational Concept: TCP Server.
 * Listens on a specific port for incoming connections. Uses the "Thread-per-client" model.
 */
public class Server {
    private final int port;
    private final Database db;
    private final StatementExecutor executor;
    private boolean running = false;

    public Server(int port, Database db) {
        this.port = port;
        this.db = db;
        this.executor = new StatementExecutor(db);
    }

    public void start() {
        running = true;
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("MiniDB Server started on port " + port + "...");
            System.out.println("CS Concept: ServerSocket binds to an OS port, waiting for TCP SYN packets.");

            while (running) {
                // block until a client connects (3-way handshake completes)
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket.getRemoteSocketAddress());
                
                // CS Concept: Thread-per-client Model.
                // Spawn a new thread so one slow client doesn't block others.
                // Note: In production (e.g., PostgreSQL), this is Process-per-client. 
                // Modern DBs (like Redis) use single-threaded NIO, while others use connection pools.
                ClientHandler handler = new ClientHandler(clientSocket, executor);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public void stop() {
        running = false;
    }
    
    public static void main(String[] args) throws Exception {
        Database db = new Database("minidb_server.data", "minidb_server.catalog", "minidb_server.wal");
        Server server = new Server(Protocol.DEFAULT_PORT, db);
        server.start();
    }
}
