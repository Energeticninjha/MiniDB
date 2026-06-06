package minidb.net;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

/**
 * CS Educational Concept: TCP Client.
 * Connects to the database server over the network and provides an interactive interface.
 */
public class Client {
    public static void main(String[] args) {
        String host = "127.0.0.1";
        int port = Protocol.DEFAULT_PORT;

        System.out.println("Connecting to MiniDB at " + host + ":" + port + "...");
        
        try (
            Socket socket = new Socket(host, port);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            Scanner scanner = new Scanner(System.in)
        ) {
            System.out.println("Connected! Type your SQL commands.");
            
            while (true) {
                System.out.print("client> ");
                if (!scanner.hasNextLine()) break;
                
                String input = scanner.nextLine().trim();
                if (input.isEmpty()) continue;
                
                if (input.equalsIgnoreCase("quit") || input.equalsIgnoreCase("exit")) {
                    // Send it to server to close connection cleanly
                    out.println("quit");
                    break;
                }

                // Send SQL to server
                out.println(input);

                // Read server response until EOF marker
                String responseLine;
                while ((responseLine = in.readLine()) != null) {
                    if (responseLine.equals(Protocol.EOF_MARKER)) {
                        break;
                    }
                    System.out.println(responseLine);
                }
            }
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
            System.err.println("Is the Server running on port " + port + "?");
        }
    }
}
