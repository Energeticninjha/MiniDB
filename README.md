# MiniDB (ToySQL)

> A complete, fully functional Relational Database Management System built from scratch in pure Java 17+.

MiniDB was created as a capstone educational project to deeply explore the internals of database systems. By bypassing external libraries and implementing everything manually—from disk paging to B+Tree indexing, SQL parsing, and concurrency control—this project bridges theoretical Computer Science concepts with practical, production-style software engineering.

---

## 🌟 Key Features

### 1. Advanced Storage Engine
- **Disk-Backed Paging**: Data is persisted physically to disk in 4KB blocks (Pages) using `java.io.RandomAccessFile`.
- **Slotted Pages**: Supports variable-length records, maintaining tight memory packing.
- **LRU Buffer Pool**: Memory cache that limits the database's RAM footprint, evicting the least recently used pages back to disk automatically.

### 2. High-Performance Indexing
- **Persistent B+Tree**: Implements a disk-backed B+Tree index mapping Primary Keys directly to Heap File record slots. Drastically reduces Disk I/O from `O(N)` scans to `O(log N)` logarithmic lookups.

### 3. ACID Transactions
- **Atomicity & Durability**: Implements Write-Ahead Logging (WAL). Uncommitted transactions and system crashes are instantly detected on startup, automatically triggering a log replay to roll back orphaned operations.
- **Isolation**: Utilizes a strict Two-Phase Locking (2PL) Lock Manager to enforce concurrent thread safety.

### 4. Rich SQL Support
- **Custom Parser Engine**: Hand-written Lexer and Recursive Descent Parser.
- **Supported Operations**: `CREATE TABLE`, `INSERT`, `DELETE`, `UPDATE`, `SELECT`, `JOIN`, `LIMIT/OFFSET`.
- **Advanced Query Features**: Supports projection, dynamic aggregates (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`), multi-table nested-loop joins, `ORDER BY` sorting, and arithmetic evaluations (`SET col = col - 100`).

### 5. Client-Server Architecture
- **TCP Socket Server**: Can be run as a standalone database daemon listening on port `5432`.
- **Thread-Per-Client Concurrency**: Spawns independent threads and execution environments for every network connection, simulating a true multi-user DBMS.

---

## 🏗️ Architecture Diagram

```mermaid
graph TD
    Client1[TCP Network Client 1] -->|SQL String| Server[TCP Server Port: 5432]
    Client2[TCP Network Client 2] -->|SQL String| Server
    REPL[Local Interactive REPL] -->|SQL String| Server

    Server -->|Accepts Connection| Handler[ClientHandler Thread]
    
    subgraph Query Execution Pipeline
        Handler -->|Raw String| Lexer[Tokenizer / Lexer]
        Lexer -->|Tokens| Parser[Recursive Descent Parser]
        Parser -->|AST Tree| Executor[Statement Executor]
        Executor -->|Materialization| Agg[Aggregates & Sort]
    end

    subgraph Transaction Management
        Executor <-->|Lock / Unlock| LockMgr[Strict 2PL Lock Manager]
        Executor -->|Append| WAL[Write-Ahead Log]
    end

    subgraph Storage Engine
        Executor -->|O log N Lookup| Index[B+Tree Manager]
        Executor -->|Heap Scan| Table[SlottedPage Manager]
        Index -->|Request Page| BufferPool[LRU Buffer Pool]
        Table -->|Request Page| BufferPool
        BufferPool -->|Read/Write 4KB| Pager[Disk Pager]
    end

    Pager -->|minidb.data| Disk[(Physical HDD/SSD)]
    WAL -->|minidb.wal| Disk
```

---

## 🚀 How to Build and Run

### Prerequisites
- **Java 17+**
- **Apache Maven 3.8+**

### Building the Project
```bash
mvn clean compile
```

### Running Locally (Embedded REPL)
Launch the database locally directly in your terminal:
```bash
mvn exec:java "-Dexec.mainClass=minidb.repl.MiniDB"
```

### Running Client-Server Mode
While inside the REPL, you can launch the TCP Daemon in the background:
```sql
minidb> .server start
MiniDB Server started on port 5432...
```

Then, open a completely separate terminal and connect to it as a network client:
```bash
mvn exec:java "-Dexec.mainClass=minidb.net.Client"
```

---

## 💻 Example Usage

```sql
minidb> CREATE TABLE accounts (id INT PRIMARY KEY, balance INT, name VARCHAR(50));
Table 'accounts' created successfully.

minidb> INSERT INTO accounts VALUES (1, 1000, 'Alice');
1 row inserted.
minidb> INSERT INTO accounts VALUES (2, 1500, 'Bob');
1 row inserted.

minidb> BEGIN TRANSACTION;
Transaction 1 started.

minidb> UPDATE accounts SET balance = balance - 300 WHERE id = 1;
1 row(s) updated.

minidb> SELECT COUNT(*), SUM(balance), AVG(balance) FROM accounts;
| COUNT(*)        | SUM(balance)    | AVG(balance)    | 
--------------------------------------------------------
| 2               | 2200            | 1100            | 
--------------------------------------------------------
(1 rows)

minidb> SELECT name, balance FROM accounts ORDER BY balance DESC;
| name            | balance         | 
--------------------------------------
| Bob             | 1500            | 
| Alice           | 700             | 
--------------------------------------
(2 rows)

minidb> COMMIT;
Transaction 1 committed.
```

---

## 🚧 Limitations and Future Improvements
As an educational model, MiniDB prioritizes readable, modular code over maximum enterprise performance:
1. **Concurrency Control**: Currently utilizes 2PL (Table-Level Locks). A future implementation would upgrade to MVCC (Multi-Version Concurrency Control) for non-blocking reads.
2. **Query Optimizer**: Lacks an AST query planner. Joins currently default to naive `O(N*M)` Nested Loop Joins rather than Hash Joins.
3. **Data Types**: Limited primarily to `INT`, `VARCHAR`, and `BOOLEAN`. 
4. **B+Tree Deletions**: Underflow node-merging upon deletion is not yet fully implemented; tombstones are utilized instead.
