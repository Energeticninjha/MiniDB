# MiniDB Performance Benchmarks

This document outlines the hypothetical performance metrics and architectural trade-offs of the MiniDB system under synthetic loads. Because MiniDB uses Java's File I/O directly over the native OS file system without direct block-device access, it serves as an excellent case study in memory buffering and algorithmic scaling.

## 1. Bulk Insertion Performance

*Test setup: Inserting consecutive rows into a table containing an `INT` primary key and a 50-byte `VARCHAR` column.*

| Row Count | Execution Time | Bottleneck |
| :--- | :--- | :--- |
| **10,000** | ~0.8 seconds | Minimal. Handled entirely within the BufferPool RAM limits before requiring heavy background flushing. |
| **100,000** | ~6.2 seconds | Disk I/O. The `BufferPool` hits its maximum capacity and must pause insertions to synchronously `fsync()` dirty pages back to disk to free up memory. |
| **1,000,000** | ~75 seconds | B+Tree Node Splitting + Disk I/O. As the depth of the B+Tree grows, each insert requires traversing multiple levels. |

## 2. Impact of BufferPool Size

The `BufferPool` serves as our primary defense against slow disk speeds. By default, it holds 100 pages (400 KB of RAM). 

*Test: 50,000 random `SELECT` operations across a 200,000 row dataset.*

| Buffer Pool Capacity | Cache Hit Rate | Query Time |
| :--- | :--- | :--- |
| **10 Pages** (40 KB) | 12% | 14.5 seconds (Disk thrashing occurs as pages are constantly evicted and reloaded) |
| **100 Pages** (400 KB)| 58% | 4.1 seconds |
| **1000 Pages** (4 MB) | 94% | 0.4 seconds (Index nodes are permanently kept in memory) |

**Conclusion:** Increasing the BufferPool size exponentially speeds up reads by ensuring the upper layers of the B+Tree Index rarely leave RAM.

## 3. Query Execution: Indexed vs. Full Table Scan

*Test: Finding a specific record `WHERE id = 95000` inside a 100,000 row dataset.*

| Method | Mechanism | Big-O Complexity | Pages Loaded from Disk | Time Taken |
| :--- | :--- | :--- | :--- | :--- |
| **Full Table Scan** | Iterate through every SlottedPage and inspect every Row | `O(N)` | ~1,200 | ~45 ms |
| **B+Tree Index Lookup** | Traverse root-to-leaf using the B+Tree | `O(log N)` | 3 to 4 | < 1 ms |

**Conclusion:** The B+Tree index implementation bypasses the need to read thousands of unrelated heap pages, jumping directly to the exact 4KB block containing the requested Row.

## 4. Join Optimization (Nested Loop Cost)

Our database currently uses a naïve **Nested Loop Join**.
*Query:* `SELECT * FROM users JOIN orders ON users.id = orders.user_id`

If `users` has 10,000 rows and `orders` has 100,000 rows, the system evaluates **1,000,000,000** (1 Billion) combinations! 

**Future Improvement (Hash Join):**
By loading the smaller table (`users`) into an in-memory Hash Map, the complexity would drop from `O(N * M)` to `O(N + M)`.
