# Project Reflection and Learnings

Building MiniDB from the ground up without relying on external libraries was a profound journey into the core of computer science. This project served as the ultimate capstone, merging multiple theoretical domains into a single, cohesive software engineering challenge.

## 🧠 Hardest Technical Challenges

**1. The B+Tree Implementation**
Without a doubt, designing the persistent B+Tree was the most algorithmically demanding portion of the project. A typical in-memory binary search tree relies on simple pointer assignments. However, a disk-backed B+Tree requires packing nodes neatly into rigid 4KB pages. Handling root-node splitting, recursive propagation of split keys to internal parent nodes, and tracking `RecordId` physical pointers rather than Java object references forced an entirely different paradigm of algorithmic thinking.

**2. Buffer Pool and Memory Leaks**
Writing an LRU Cache seems straightforward until it is bound to the file system. Ensuring that every `pin()` had a matching `unpin()`, and making absolutely sure that dirty pages were correctly identified before eviction, required meticulous attention to detail. A missed `unpin()` would silently lock up the cache, causing the database to run out of memory.

**3. Write-Ahead Logging (WAL) & Crash Recovery**
Implementing ACID compliance fundamentally broke my original query pipeline. Moving from "immediately write to disk" to a "Read-Modify-Write cycle that logs to an append-only file before allowing the BufferPool to evict" required a substantial architectural shift. Writing the crash-recovery script to reverse `INSERT`s and `DELETE`s based on orphaned Transaction IDs was a fantastic exercise in state management.

---

## 📚 Core CS Concepts Connected

This project beautifully unified the 5 pillars of the Computer Science curriculum:

### Data Structures & Algorithms (DSA)
- Built a **B+Tree** from scratch to reduce Disk I/O from `O(N)` scans to `O(log N)` traversals.
- Implemented an `O(1)` **LRU Cache** using a combination of a Hash Map and a Doubly-Linked List to manage memory eviction.
- Navigated the `O(N*M)` time complexity of **Nested Loop Joins** and the `O(N log N)` complexities of sorting algorithms via `ORDER BY`.

### Operating Systems (OS)
- Gained a hands-on appreciation for **Virtual Memory** and **Paging**. The `BufferPool` acts exactly like an OS memory manager, swapping 4KB blocks in and out of limited RAM.
- Explored file system APIs (`RandomAccessFile`), discovering the massive latency differences between memory bounds and disk seeks.

### Database Management Systems (DBMS)
- Mastered the inner workings of **ACID**.
- Constructed a **Strict 2-Phase Locking (2PL)** manager to handle thread-safe concurrency and avoid lost updates.
- Understood relational algebra firsthand by building an executor that materializes projections, applies predicates, and evaluates aggregations.

### Computer Networks (CN)
- Engineered a custom Application-Layer Protocol running over **TCP/IP Sockets**.
- Encountered and solved issues with blocking streams, EOF markers, and connection lifecycle management across network drops.

### Object-Oriented Programming (OOP)
- Extensively utilized polymorphism and the **SOLID** principles. The `StatementExecutor` is completely decoupled from the physical disk layer. It asks the `Table` for data; the `Table` asks the `BufferPool`; the `BufferPool` asks the `Pager`.

---

## ⚖️ Trade-offs Made

1. **Table-Level Locking vs Row-Level Locking**
   - *Trade-off*: To maintain a manageable scope for the Lock Manager, locks are acquired on an entire table. 
   - *Result*: This makes transactions incredibly safe and avoids deadlocks easily, but severely bottlenecks concurrent users who simply want to write to different rows in the same table.
2. **Nested Loop Join vs Hash Join**
   - *Trade-off*: Joins are executed via nested iterations rather than building temporary in-memory hash tables.
   - *Result*: Saves significant engineering time for the initial build, but query performance drops exponentially as table sizes scale.
3. **Java Serialization vs Custom Byte Buffers**
   - *Trade-off*: Used `ObjectOutputStream` for serializing B+Tree nodes to simplify saving lists of keys/children.
   - *Result*: Java serialization is notoriously slow and bulky compared to manually mapping `int` and `string` bytes.

---

## 🔄 What I Would Do Differently

If I were to start this project over from day one:
1. **Start with the Parser First**: I built the storage engine first. However, writing the parser earlier would have given me a better understanding of exactly what metadata the executor needed, potentially avoiding a few refactoring sessions.
2. **Test-Driven Development (TDD)**: I relied heavily on the REPL to manually verify transactions. Writing unit tests for the BufferPool and LockManager *before* writing the logic would have caught race conditions much earlier.
3. **Use Custom Byte Buffers Everywhere**: Bypassing Java serialization entirely and writing a custom binary packer for the index nodes would have vastly increased the packing density of the B+Tree pages.
