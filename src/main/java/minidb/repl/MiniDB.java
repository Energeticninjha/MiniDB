package minidb.repl;

import minidb.Database;
import minidb.executor.StatementExecutor;
import minidb.metadata.TableMetadata;
import minidb.net.Protocol;
import minidb.net.Server;
import minidb.parser.Parser;
import minidb.parser.Token;
import minidb.parser.Tokenizer;
import minidb.parser.ast.AST.Statement;

import java.util.List;
import java.util.Scanner;

public class MiniDB {
    private static final String DB_FILE = "minidb.data";
    private static final String CATALOG_FILE = "minidb.catalog";
    private static final String LOG_FILE = "minidb.wal";

    private static Server tcpServer = null;

    public static void main(String[] args) {
        System.out.println("Welcome to MiniDB (ToySQL) with TCP Server support!");
        System.out.println("Type '.help' for instructions, '.exit' to quit.");

        try {
            Database db = new Database(DB_FILE, CATALOG_FILE, LOG_FILE);
            StatementExecutor executor = new StatementExecutor(db);
            Scanner scanner = new Scanner(System.in);

            while (true) {
                System.out.print("minidb> ");
                if (!scanner.hasNextLine()) break;
                
                String input = scanner.nextLine().trim();
                if (input.isEmpty()) continue;

                if (input.startsWith(".")) {
                    if (handleMetaCommand(input, db)) {
                        break; 
                    }
                    continue;
                }

                try {
                    Tokenizer tokenizer = new Tokenizer(input);
                    List<Token> tokens = tokenizer.tokenize();

                    Parser parser = new Parser(tokens);
                    Statement stmt = parser.parse();

                    executor.execute(stmt);
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Fatal Error initializing MiniDB: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static boolean handleMetaCommand(String input, Database db) throws Exception {
        switch (input.toLowerCase()) {
            case ".exit":
            case ".quit":
                if (tcpServer != null) {
                    System.out.println("Stopping TCP Server...");
                    tcpServer.stop();
                }
                System.out.println("Flushing dirty pages and closing database...");
                db.close();
                System.out.println("Goodbye!");
                return true;
            case ".help":
                System.out.println("Meta Commands:");
                System.out.println("  .tables        List all tables");
                System.out.println("  .status        Show active transactions");
                System.out.println("  .server start  Start TCP Server on port " + Protocol.DEFAULT_PORT);
                System.out.println("  .server stop   Stop TCP Server");
                System.out.println("  .exit          Exit MiniDB safely");
                System.out.println("\nSQL Supported:");
                System.out.println("  CREATE TABLE table_name (col1 INT PRIMARY KEY, col2 VARCHAR(100), ...);");
                System.out.println("  INSERT INTO table_name VALUES (val1, val2, ...);");
                System.out.println("  SELECT * FROM table1 JOIN table2 ON table1.id = table2.table1_id [WHERE col > val] [LIMIT 10 OFFSET 5];");
                System.out.println("  UPDATE table_name SET col1 = val1 WHERE col2 = val2;");
                System.out.println("  DELETE FROM table_name WHERE col = val;");
                System.out.println("  BEGIN TRANSACTION;");
                System.out.println("  COMMIT;");
                System.out.println("  ROLLBACK;");
                break;
            case ".tables":
                System.out.println("Tables:");
                for (TableMetadata meta : db.getCatalog().getAllTables()) {
                    System.out.println("  - " + meta.getTableName());
                }
                break;
            case ".status":
                List<Long> txns = db.getTxnManager().getActiveTransactions();
                System.out.println("Active Transactions: " + txns.size());
                for (Long id : txns) {
                    System.out.println("  - Txn " + id);
                }
                break;
            case ".server start":
                if (tcpServer != null) {
                    System.out.println("Server is already running!");
                } else {
                    tcpServer = new Server(Protocol.DEFAULT_PORT, db);
                    // Run server in background thread so REPL isn't blocked
                    new Thread(() -> tcpServer.start()).start();
                }
                break;
            case ".server stop":
                if (tcpServer == null) {
                    System.out.println("Server is not running.");
                } else {
                    tcpServer.stop();
                    tcpServer = null;
                    System.out.println("TCP Server stopped.");
                }
                break;
            default:
                System.out.println("Unknown command: " + input);
        }
        return false;
    }
}
