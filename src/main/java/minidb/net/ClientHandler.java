package minidb.net;

import minidb.executor.StatementExecutor;
import minidb.parser.Parser;
import minidb.parser.Token;
import minidb.parser.Tokenizer;
import minidb.parser.ast.AST.Statement;

import java.io.*;
import java.net.Socket;
import java.util.List;

/**
 * Handles an individual client connection concurrently.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final StatementExecutor baseExecutor;

    public ClientHandler(Socket socket, StatementExecutor baseExecutor) {
        this.socket = socket;
        this.baseExecutor = baseExecutor;
    }

    @Override
    public void run() {
        // Create a dedicated StatementExecutor for this client connection 
        // so it tracks its own 'currentTxnId' independently of other clients.
        StatementExecutor clientExecutor = new StatementExecutor(baseExecutor.getDatabase());
        
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                inputLine = inputLine.trim();
                if (inputLine.isEmpty()) continue;
                
                if (inputLine.equalsIgnoreCase("quit") || inputLine.equalsIgnoreCase("exit")) {
                    break;
                }

                try {
                    Tokenizer tokenizer = new Tokenizer(inputLine);
                    List<Token> tokens = tokenizer.tokenize();

                    Parser parser = new Parser(tokens);
                    Statement stmt = parser.parse();

                    // Execute and stream output back to the client socket
                    clientExecutor.execute(stmt, out);
                } catch (Exception e) {
                    out.println("Error: " + e.getMessage());
                }
                
                // Signal end of output for this command so client can prompt again
                out.println(Protocol.EOF_MARKER);
            }
        } catch (IOException e) {
            System.err.println("Client disconnected unexpectedly: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
            // If connection drops, we MUST rollback any active transaction!
            clientExecutor.rollbackActiveTransactionQuietly();
        }
    }
}
