package com.interviewmentor.service;

import com.interviewmentor.model.Question;

import java.util.*;

/**
 * Curated bank of 48 technical interview questions across 6 core engineering tracks.
 * Used to seed both MySQL and the local JSON store on first launch.
 */
public final class QuestionBankSeed {

    public static final List<String> CATEGORIES = List.of(
            "Data Structures & Algorithms",
            "Java & OOP",
            "SQL & Databases",
            "System Design",
            "Web & APIs",
            "OS & Networking"
    );

    private QuestionBankSeed() {}

    public static List<Question> buildQuestions() {
        List<Question> list = new ArrayList<>();

        // ==================== 1. DATA STRUCTURES & ALGORITHMS (8) ====================
        list.add(q(
                "dsa-two-sum-tradeoffs",
                "Two Sum: Time vs Space Trade-offs",
                "Data Structures & Algorithms", "Easy",
                "Given an integer array and a target sum, how would you find two indices whose values sum to the target? Compare the brute-force, sorting, and hash map approaches.",
                "The brute-force approach checks every pair using two nested loops in O(n^2) time and O(1) space. Sorting with two pointers takes O(n log n) time, though you must preserve original indices if the prompt requires indices instead of values. The optimal single-pass HashMap approach stores each seen value mapped to its index; for every element x, we check if (target - x) is already in the map. This achieves O(n) average time and O(n) space.",
                "public int[] twoSum(int[] nums, int target) {\n    Map<Integer, Integer> seen = new HashMap<>();\n    for (int i = 0; i < nums.length; i++) {\n        int complement = target - nums[i];\n        if (seen.containsKey(complement)) {\n            return new int[]{seen.get(complement), i};\n        }\n        seen.put(nums[i], i);\n    }\n    return new int[0];\n}",
                "java",
                List.of("brute force O(n^2)", "hash map lookup", "complement target minus x", "O(n) time and space", "duplicate handling", "two pointers with sorting"),
                "What if the array is already sorted and memory is severely constrained?",
                List.of("arrays", "hashing", "two-pointers"), 5
        ));

        list.add(q(
                "dsa-array-vs-linked-list",
                "ArrayList vs LinkedList Internals & Complexity",
                "Data Structures & Algorithms", "Easy",
                "Compare dynamic arrays (ArrayList) and doubly linked lists (LinkedList) in terms of memory layout, cache locality, random access, and insertion/deletion performance.",
                "ArrayList uses a contiguous backing array, giving O(1) random access by index and strong CPU cache locality. Appending at the end is amortized O(1) (resizing copies elements occasionally), while inserting/deleting in the middle requires shifting elements in O(n). LinkedList stores doubly-linked nodes scattered on the heap with extra pointer overhead per node. It offers O(1) insertion/deletion when you already hold a node/iterator reference (such as at head or tail), but O(n) lookup by index and poorer cache performance. In practice, ArrayList is faster for most workloads.",
                "// ArrayList: contiguous memory, O(1) get(i)\nObject[] elementData;\n// LinkedList: node + prev/next pointers\nclass Node<E> { E item; Node<E> next; Node<E> prev; }",
                "java",
                List.of("contiguous memory", "cache locality", "O(1) random access", "amortized resizing", "pointer memory overhead", "O(n) middle insertion shift"),
                "Why does ArrayDeque typically outperform LinkedList when used as a queue or stack?",
                List.of("arrays", "linked-list", "memory"), 5
        ));

        list.add(q(
                "dsa-detect-cycle-linked-list",
                "Detecting a Cycle in a Linked List (Floyd's Algorithm)",
                "Data Structures & Algorithms", "Medium",
                "How do you detect whether a singly linked list contains a cycle using O(1) extra space? How do you also locate the exact node where the cycle starts?",
                "Use Floyd's Tortoise and Hare algorithm with two pointers: slow moves one step per iteration and fast moves two steps. If there is no cycle, fast reaches null. If there is a cycle, fast gains one node per step relative to slow and they must collide inside the cycle in O(n) time and O(1) space. To find the cycle entry point, reset one pointer to head and advance both pointers one step at a time; they meet precisely at the start of the cycle because the distance from head to entry equals the remaining distance around the cycle modulo cycle length.",
                "public ListNode detectCycle(ListNode head) {\n    ListNode slow = head, fast = head;\n    while (fast != null && fast.next != null) {\n        slow = slow.next;\n        fast = fast.next.next;\n        if (slow == fast) {\n            ListNode entry = head;\n            while (entry != slow) {\n                entry = entry.next;\n                slow = slow.next;\n            }\n            return entry;\n        }\n    }\n    return null;\n}",
                "java",
                List.of("slow and fast pointers", "O(1) space", "O(n) time", "fast reaches null if acyclic", "reset pointer to head", "meeting point proves cycle"),
                "How does this algorithm compare to using a HashSet of visited nodes?",
                List.of("linked-list", "two-pointers", "floyd"), 6
        ));

        list.add(q(
                "dsa-bfs-vs-dfs",
                "BFS vs DFS: When to Choose Each",
                "Data Structures & Algorithms", "Easy",
                "Explain the differences between Breadth-First Search (BFS) and Depth-First Search (DFS) on graphs, including data structures, complexity, and real-world use cases.",
                "Both BFS and DFS visit every reachable vertex and edge in O(V + E) time. BFS uses a FIFO queue and explores level by level, making it ideal for finding the shortest path in an unweighted graph, peer discovery within k hops, and level-order traversal. DFS uses a LIFO stack or recursion and goes as deep as possible before backtracking, making it great for topological sorting, cycle detection, connected components, backtracking puzzles, and memory-efficient traversal on deep narrow trees. Space complexity is O(width) for BFS and O(height/depth) for DFS.",
                "void bfs(int start, List<List<Integer>> adj) {\n    boolean[] vis = new boolean[adj.size()];\n    Deque<Integer> q = new ArrayDeque<>();\n    vis[start] = true;\n    q.offer(start);\n    while (!q.isEmpty()) {\n        int node = q.poll();\n        for (int nxt : adj.get(node)) {\n            if (!vis[nxt]) { vis[nxt] = true; q.offer(nxt); }\n        }\n    }\n}",
                "java",
                List.of("queue FIFO for BFS", "stack or recursion for DFS", "O(V + E) time complexity", "shortest path unweighted graph", "topological sort cycle detection", "space complexity width vs depth"),
                "What algorithm would you switch to when edges have positive weights, or negative weights?",
                List.of("graphs", "bfs", "dfs"), 5
        ));

        list.add(q(
                "dsa-lru-cache-design",
                "Designing an O(1) LRU Cache",
                "Data Structures & Algorithms", "Hard",
                "How would you design a Least Recently Used (LRU) cache supporting get(key) and put(key, value) in O(1) time? Walk through every edge case.",
                "Combine a HashMap<Integer, Node> for O(1) lookup with a doubly linked list ordered from most recently used (head) to least recently used (tail). Use dummy head and tail sentinel nodes to eliminate null checks when inserting or unlinking nodes. On get(key), if absent return -1; otherwise remove the node from its current position and move it to the front, returning its value. On put(key, value), if key exists update its value and move to front; otherwise insert a new node at front and map it. If size exceeds capacity, unlink the tail's predecessor and remove its key from the HashMap. Edge cases include capacity 0/1 and repeated updates to the same key.",
                "// Core structures:\n// Map<Integer, Node> map\n// Doubly linked list: dummyHead <-> MRU <-> ... <-> LRU <-> dummyTail\n// In Java, LinkedHashMap(cap, 0.75f, true) also provides access-order LRU.",
                "java",
                List.of("hash map for O(1) lookup", "doubly linked list for O(1) reorder", "dummy head and tail sentinels", "evict least recently used tail", "move node to front on get", "update existing key capacity edge case"),
                "How would you make this LRU cache thread-safe under high read concurrency?",
                List.of("design", "caching", "linked-list", "hashing"), 10
        ));

        list.add(q(
                "dsa-dynamic-programming",
                "Memoization vs Tabulation in Dynamic Programming",
                "Data Structures & Algorithms", "Medium",
                "When is a problem suitable for Dynamic Programming? Compare top-down memoization with bottom-up tabulation and discuss space optimization.",
                "Dynamic Programming applies when a problem exhibits two properties: optimal substructure (an optimal solution is composed of optimal sub-solutions) and overlapping subproblems (the same subproblems are solved repeatedly). Top-down memoization starts with recursion and caches computed states; it only computes reachable states and mirrors the mathematical recurrence, though deep recursion risks stack overflow. Bottom-up tabulation iterates in topological order to fill a DP table, avoiding recursion overhead and enabling rolling-array space optimization (often reducing O(n*m) or O(n) space to O(m) or O(1)).",
                "// Space-optimized Fibonacci: O(n) time, O(1) space\nint fib(int n) {\n    if (n <= 1) return n;\n    int prev2 = 0, prev1 = 1;\n    for (int i = 2; i <= n; i++) {\n        int cur = prev1 + prev2;\n        prev2 = prev1;\n        prev1 = cur;\n    }\n    return prev1;\n}",
                "java",
                List.of("optimal substructure", "overlapping subproblems", "top-down recursion memoization", "bottom-up iteration tabulation", "stack overflow risk", "rolling array space optimization"),
                "How do you reconstruct the actual optimal path or subsequence rather than just its value?",
                List.of("dp", "recursion", "optimization"), 6
        ));

        list.add(q(
                "dsa-binary-search-bounds",
                "Binary Search Pitfalls & Finding Bounds",
                "Data Structures & Algorithms", "Medium",
                "Why is binary search notoriously easy to get wrong? Explain overflow-safe midpoint calculation and how to find the first occurrence of a target with duplicates.",
                "Common binary search bugs include integer overflow in (left + right) / 2 (use left + (right - left) / 2 instead), infinite loops from wrong boundary updates (left = mid instead of mid + 1), and off-by-one termination conditions (left <= right vs left < right). To find the first occurrence (lower bound), maintain a candidate answer when nums[mid] == target and keep shrinking right = mid - 1, or maintain the half-open invariant [left, right) where nums[mid] >= target sets right = mid and otherwise left = mid + 1. Time complexity is O(log n) with O(1) space.",
                "int lowerBound(int[] nums, int target) {\n    int left = 0, right = nums.length;\n    while (left < right) {\n        int mid = left + (right - left) / 2;\n        if (nums[mid] >= target) right = mid;\n        else left = mid + 1;\n    }\n    return left;\n}",
                "java",
                List.of("overflow-safe midpoint", "infinite loop boundary update", "first occurrence lower bound", "O(log n) time O(1) space", "loop invariant left right", "duplicate elements"),
                "How can you apply binary search to answer optimization problems (binary search on the answer)?",
                List.of("binary-search", "arrays"), 6
        ));

        list.add(q(
                "dsa-trie-prefix-search",
                "Trie (Prefix Tree) vs HashMap for Autocomplete",
                "Data Structures & Algorithms", "Hard",
                "Explain how a Trie works, its time/space complexity, and why you would choose it over a HashMap for autocomplete or prefix matching.",
                "A Trie is a tree where each edge represents a character and paths from root to marked nodes represent stored words. Insert, exact search, and prefix search all run in O(L) time where L is the word length, independent of the dictionary size N. Unlike a HashMap, a Trie naturally supports prefix queries (startsWith), lexicographical ordering, and wildcard searches without scanning every key. Its main drawback is higher memory usage from child arrays/maps at every node; compressed tries (radix trees) reduce memory by merging single-child chains. HashMaps remain better when you only need exact O(1) lookups.",
                "class TrieNode {\n    TrieNode[] children = new TrieNode[26];\n    boolean isEndOfWord;\n}",
                "java",
                List.of("prefix matching startsWith", "O(L) word length complexity", "independent of dictionary size", "memory overhead", "compressed radix tree", "lexicographical ordering"),
                "How would you rank autocomplete suggestions by frequency in real time?",
                List.of("trie", "strings", "trees"), 8
        ));

        // ==================== 2. JAVA & OOP (8) ====================
        list.add(q(
                "java-oop-pillars",
                "The Four Pillars of OOP with Real Java Examples",
                "Java & OOP", "Easy",
                "Explain encapsulation, abstraction, inheritance, and polymorphism in Java, and discuss when to prefer composition over inheritance.",
                "Encapsulation bundles data and behavior while hiding internal state behind private fields and controlled public methods to enforce invariants. Abstraction exposes essential operations via interfaces or abstract classes while hiding implementation details. Inheritance models an 'is-a' relationship allowing subclasses to reuse and specialize parent behavior. Polymorphism lets one interface represent multiple forms via compile-time overloading and runtime overriding (dynamic dispatch). Prefer composition ('has-a') over inheritance when sharing behavior across unrelated types, because deep inheritance hierarchies tightly couple subclasses to parent internals and Java restricts classes to single inheritance.",
                "public interface PaymentMethod { void pay(double amount); }\npublic class Checkout {\n    private final PaymentMethod method; // composition\n    public Checkout(PaymentMethod method) { this.method = method; }\n}",
                "java",
                List.of("encapsulation private fields", "abstraction interface abstract class", "inheritance is-a", "polymorphism overriding overloading", "composition over inheritance", "dynamic dispatch"),
                "What happens if a subclass breaks the Liskov Substitution Principle?",
                List.of("oop", "design", "java"), 5
        ));

        list.add(q(
                "java-hashmap-internals",
                "How HashMap Works Internally in Java 8+",
                "Java & OOP", "Medium",
                "Explain how Java's HashMap computes buckets, handles hash collisions, resizes, and why equals() and hashCode() must follow a strict contract.",
                "HashMap stores entries in an array of Node buckets (default capacity 16, load factor 0.75). On put/get, it computes hashCode(), mixes high bits into low bits to reduce clustering, and maps to a bucket using (n - 1) & hash. Collisions inside a bucket form a linked list, which in Java 8+ treeifies into a balanced Red-Black Tree once a bucket exceeds 8 nodes and capacity is at least 64 (turning worst-case O(n) lookup into O(log n)). When size crosses capacity * loadFactor, the map doubles capacity and rehashes entries. The equals/hashCode contract requires equal objects to return identical hash codes; violating it breaks lookups.",
                "// Contract:\n// if a.equals(b) == true  =>  a.hashCode() == b.hashCode()\n// Always override both together and prefer immutable keys (e.g., String, Integer, record).",
                "java",
                List.of("bucket array and load factor 0.75", "hash collision chaining", "red-black tree threshold 8", "resize doubles capacity", "equals and hashCode contract", "immutable keys"),
                "Why is HashMap not thread-safe, and how does ConcurrentHashMap achieve better concurrency than Hashtable?",
                List.of("collections", "hashmap", "java-8"), 7
        ));

        list.add(q(
                "java-jvm-memory-gc",
                "JVM Architecture, Memory Areas & Garbage Collection",
                "Java & OOP", "Medium",
                "Describe the major JVM runtime memory areas and explain how generational garbage collection (Young/Old gen) works.",
                "JVM memory separates thread-private and shared regions. Each thread has its own Stack (frames, local variables, references) and PC register. Shared regions include the Heap (all objects and arrays), Metaspace (class metadata stored in native memory since Java 8), and Code Cache. Generational GC relies on the weak generational hypothesis: most objects die young. New objects allocate in Eden; minor GCs copy survivors between Survivor spaces (S0/S1) and promote long-lived objects to Old Generation. Modern collectors like G1 GC and ZGC split the heap into regions to keep stop-the-world pause times predictable.",
                "// Typical tuning flags:\n// -Xms512m -Xmx2g -XX:+UseG1GC -XX:MaxGCPauseMillis=200",
                "text",
                List.of("stack thread-private", "heap shared objects", "metaspace class metadata", "eden survivor old generation", "minor vs major GC", "G1 GC ZGC pause times"),
                "How would you diagnose a java.lang.OutOfMemoryError: Java heap space in production?",
                List.of("jvm", "gc", "memory"), 7
        ));

        list.add(q(
                "java-concurrency-volatile-synchronized",
                "volatile vs synchronized vs AtomicInteger",
                "Java & OOP", "Hard",
                "Explain the differences between volatile, synchronized, and AtomicInteger in Java concurrency. What problems does each solve and NOT solve?",
                "volatile guarantees visibility (writes flush to main memory and reads see latest writes) and prevents instruction reordering via happens-before semantics, but it does NOT guarantee atomicity for compound actions like count++. synchronized provides both mutual exclusion (atomicity) and visibility by acquiring an intrinsic monitor lock, ensuring only one thread enters the critical section at a time—at the risk of contention or deadlocks. AtomicInteger uses lock-free Compare-And-Swap (CAS) CPU instructions to perform atomic increments/updates without blocking threads, making it fast under low-to-moderate contention.",
                "private volatile boolean running = true; // visibility only\nprivate final AtomicInteger counter = new AtomicInteger(0); // lock-free CAS\npublic synchronized void transfer(...) { /* atomic + visible */ }",
                "java",
                List.of("volatile visibility happens-before", "volatile not atomic", "synchronized mutual exclusion monitor", "AtomicInteger CAS lock-free", "instruction reordering", "deadlock contention"),
                "When would you choose ReentrantReadWriteLock or StampedLock over synchronized?",
                List.of("concurrency", "threads", "java"), 8
        ));

        list.add(q(
                "java-equals-vs-double-equals",
                "== vs equals() and String Constant Pool",
                "Java & OOP", "Easy",
                "What is the difference between == and equals() in Java? Explain String immutability and how the String Pool behaves with literals vs new String().",
                "The == operator compares primitive values directly and compares object memory references for reference types. The equals() method defines logical equality (Object's default checks reference equality unless overridden, as in String, Integer, and records). Strings are immutable for security, thread safety, caching hash codes, and safe sharing inside the String Constant Pool. Two string literals with the same text point to the same pooled instance, so == may return true. Using new String(\"abc\") forces a new heap object outside the pool, so == returns false while equals() returns true.",
                "String a = \"mentor\";\nString b = \"mentor\";\nString c = new String(\"mentor\");\n// a == b -> true (same pooled ref)\n// a == c -> false, a.equals(c) -> true",
                "java",
                List.of("== compares reference", "equals compares logical value", "string immutability", "string constant pool", "new String creates heap object", "thread safety and hash caching"),
                "Why should you use StringBuilder instead of + concatenation inside loops?",
                List.of("strings", "core-java"), 4
        ));

        list.add(q(
                "java-streams-vs-loops",
                "Java Streams API: Lazy Evaluation & Pitfalls",
                "Java & OOP", "Medium",
                "How do Java Streams work internally? Explain intermediate vs terminal operations, lazy evaluation, and when a classic loop is still preferable.",
                "A Stream is a functional pipeline over a data source—it does not store data or mutate the original collection. Intermediate operations (filter, map, flatMap, sorted) are lazy and only record pipeline stages; nothing executes until a terminal operation (collect, reduce, findFirst, count) triggers traversal. This enables short-circuiting operations like findFirst() to stop early. Parallel streams split work via the common ForkJoinPool, but can hurt performance on small datasets, I/O tasks, or shared mutable state. For tiny hot loops, checked exceptions, or complex index manipulation, plain loops are clearer and slightly faster.",
                "List<String> topNames = users.stream()\n    .filter(u -> u.score() >= 80)\n    .map(User::name)\n    .sorted()\n    .limit(5)\n    .toList();",
                "java",
                List.of("intermediate vs terminal operations", "lazy evaluation", "short-circuiting", "does not mutate source", "parallel stream ForkJoinPool", "avoid shared mutable state"),
                "What is the difference between map() and flatMap()?",
                List.of("streams", "java-8", "functional"), 5
        ));

        list.add(q(
                "java-checked-vs-unchecked",
                "Checked vs Unchecked Exceptions & Best Practices",
                "Java & OOP", "Easy",
                "Compare checked exceptions, unchecked (Runtime) exceptions, and Errors in Java. How should you design exception handling in a layered backend?",
                "Throwable branches into Error (serious JVM conditions like OutOfMemoryError that apps generally shouldn't catch) and Exception. Checked exceptions (e.g., IOException, SQLException) are verified at compile time and must be caught or declared with throws—suitable for recoverable external failures. Unchecked exceptions extend RuntimeException (e.g., IllegalArgumentException, NullPointerException) and signal programming bugs or invalid inputs. In layered backends, avoid swallowing exceptions, preserve original causes when wrapping, use try-with-resources for AutoCloseable resources, and translate internal exceptions into structured HTTP error responses at the controller boundary.",
                "try (Connection conn = dataSource.getConnection();\n     PreparedStatement ps = conn.prepareStatement(sql)) {\n    // automatically closed in reverse order\n}",
                "java",
                List.of("Error vs Exception", "checked compile-time enforcement", "unchecked RuntimeException", "try-with-resources AutoCloseable", "never swallow exceptions", "preserve root cause"),
                "Why is throwing a generic Exception or catching Throwable discouraged?",
                List.of("exceptions", "best-practices", "java"), 5
        ));

        list.add(q(
                "java-interface-vs-abstract",
                "Abstract Class vs Interface & Java 17/21 Features",
                "Java & OOP", "Medium",
                "Compare abstract classes and interfaces in modern Java. How do default methods, records, and sealed classes influence API design?",
                "An abstract class can hold mutable instance fields, constructors, and non-public helpers, representing shared identity ('is-a') with single inheritance. An interface defines a capability contract ('can-do') and a class may implement multiple interfaces; since Java 8/9 interfaces can include default, static, and private helper methods, though fields are implicitly public static final constants. Modern Java adds records (concise immutable data carriers with generated equals/hashCode/toString) and sealed classes/interfaces (restricting permitted subtypes so switch pattern matching can be exhaustive).",
                "public sealed interface EvalResult permits Pass, Retry {}\npublic record Pass(int score) implements EvalResult {}\npublic record Retry(String reason) implements EvalResult {}",
                "java",
                List.of("single inheritance vs multiple interfaces", "instance state and constructors", "default and static methods", "public static final constants", "immutable records", "sealed classes exhaustive switch"),
                "How does Java resolve the diamond problem when two interfaces define the same default method?",
                List.of("oop", "java-21", "interfaces"), 6
        ));

        // ==================== 3. SQL & DATABASES (8) ====================
        list.add(q(
                "sql-acid-transactions",
                "ACID Properties & Transaction Isolation Levels",
                "SQL & Databases", "Medium",
                "Explain ACID properties in relational databases and describe the four SQL isolation levels along with the anomalies they prevent.",
                "ACID stands for Atomicity (all-or-nothing transaction execution), Consistency (data moves between valid states obeying constraints), Isolation (concurrent transactions don't corrupt each other), and Durability (committed changes survive crashes via write-ahead logging/redo logs). SQL defines four isolation levels: Read Uncommitted (allows dirty reads), Read Committed (prevents dirty reads; default in Postgres/Oracle), Repeatable Read (prevents dirty & non-repeatable reads; InnoDB default using MVCC + gap locks), and Serializable (prevents phantom reads too, highest isolation but lowest concurrency).",
                "SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;\nSTART TRANSACTION;\nUPDATE accounts SET balance = balance - 100 WHERE id = 1;\nUPDATE accounts SET balance = balance + 100 WHERE id = 2;\nCOMMIT;",
                "sql",
                List.of("atomicity all or nothing", "consistency constraints", "isolation concurrency", "durability crash recovery redo log", "dirty non-repeatable phantom reads", "MVCC repeatable read serializable"),
                "How does MySQL InnoDB implement MVCC to allow non-blocking reads?",
                List.of("transactions", "mysql", "acid"), 7
        ));

        list.add(q(
                "sql-indexing-btree",
                "How Database Indexes (B+ Trees) Speed Up Queries",
                "SQL & Databases", "Medium",
                "Explain how B+ Tree indexes work in MySQL InnoDB, the difference between clustered and secondary indexes, and when an index can hurt performance.",
                "InnoDB stores tables and indexes as B+ Trees where internal nodes hold keys and child pointers, and leaf nodes hold sorted entries linked doubly for fast range scans. A clustered index (usually the primary key) stores the actual row data in leaf nodes—each table has exactly one. Secondary indexes store the indexed column plus the primary key reference, requiring a secondary lookup unless the query is covered by the index (covering index). Remember the leftmost prefix rule for composite indexes (a, b, c). Indexes speed up reads/JOINs/ORDER BY but slow down writes (INSERT/UPDATE/DELETE) and consume disk/RAM.",
                "CREATE INDEX idx_attempts_user_date\nON activity_log (user_id, activity_date);\n-- Supports WHERE user_id = ? and WHERE user_id = ? AND activity_date >= ?",
                "sql",
                List.of("B+ tree linked leaf nodes", "clustered vs secondary index", "covering index avoids lookup", "leftmost prefix composite index", "write overhead insert update", "range scans"),
                "Why might MySQL ignore an existing index even when the column appears in the WHERE clause?",
                List.of("indexing", "mysql", "performance"), 6
        ));

        list.add(q(
                "sql-normalization-vs-denorm",
                "Database Normalization (1NF–3NF) vs Denormalization",
                "SQL & Databases", "Easy",
                "Walk through 1NF, 2NF, and 3NF with concrete examples. When is controlled denormalization justified?",
                "Normalization reduces redundancy and prevents insert, update, and delete anomalies. 1NF requires atomic column values with no repeating groups. 2NF builds on 1NF by ensuring every non-key attribute depends on the entire composite primary key (no partial dependency). 3NF builds on 2NF by removing transitive dependencies (non-key columns depend only on the key, not another non-key column). Denormalization intentionally duplicates data—such as storing order_total or cached counts—to eliminate expensive joins in read-heavy analytics, dashboards, or high-scale APIs when read latency outweighs update complexity.",
                "-- Normalized: orders(id, user_id) + order_items(order_id, product_id, qty, price)\n-- Denormalized read optimization: orders(..., item_count, total_amount)",
                "sql",
                List.of("1NF atomic values", "2NF no partial dependency", "3NF no transitive dependency", "update insert delete anomalies", "denormalization for read performance", "redundancy trade-off"),
                "How would you keep a denormalized summary column consistent under concurrent updates?",
                List.of("schema", "normalization", "sql"), 5
        ));

        list.add(q(
                "sql-joins-deep-dive",
                "SQL JOIN Types & Finding Unmatched Records",
                "SQL & Databases", "Easy",
                "Compare INNER JOIN, LEFT JOIN, RIGHT JOIN, FULL OUTER JOIN, and CROSS JOIN. How do you find users who have never completed a mock interview?",
                "INNER JOIN returns rows matching in both tables. LEFT JOIN returns all left rows plus matched right rows (NULLs when unmatched). RIGHT JOIN mirrors LEFT JOIN for the right table. FULL OUTER JOIN keeps unmatched rows from both sides (emulated in MySQL with UNION of LEFT and RIGHT joins). CROSS JOIN produces a Cartesian product. To find users without completed mock interviews, use LEFT JOIN with WHERE m.id IS NULL (anti-join) or NOT EXISTS—preferring NOT EXISTS over NOT IN because NOT IN behaves unexpectedly when the subquery returns NULL.",
                "SELECT u.id, u.full_name\nFROM users u\nLEFT JOIN mock_interviews m\n  ON m.user_id = u.id AND m.status = 'completed'\nWHERE m.id IS NULL;",
                "sql",
                List.of("INNER JOIN matching rows", "LEFT JOIN preserves left table", "NULL for unmatched rows", "NOT EXISTS vs NOT IN NULL trap", "anti-join pattern", "MySQL FULL OUTER via UNION"),
                "Why is placing a filter on the right table inside the WHERE clause different from placing it inside the ON clause of a LEFT JOIN?",
                List.of("joins", "sql", "queries"), 5
        ));

        list.add(q(
                "sql-where-vs-having",
                "WHERE vs HAVING & SQL Logical Execution Order",
                "SQL & Databases", "Easy",
                "Explain the difference between WHERE and HAVING, and list the logical execution order of a SQL SELECT query.",
                "WHERE filters individual rows before grouping and cannot reference aggregate functions like COUNT() or AVG(). HAVING filters grouped buckets after GROUP BY has run, so it can filter on aggregates. The logical execution order is: FROM / JOIN -> WHERE -> GROUP BY -> HAVING -> SELECT (aliases and expressions) -> DISTINCT -> ORDER BY -> LIMIT / OFFSET. Understanding this order explains why you generally cannot reference a SELECT column alias inside WHERE.",
                "SELECT category, AVG(score) AS avg_score\nFROM mock_interview_answers\nWHERE skipped = FALSE\nGROUP BY category\nHAVING COUNT(*) >= 5\nORDER BY avg_score DESC;",
                "sql",
                List.of("WHERE filters rows before grouping", "HAVING filters groups after aggregation", "logical execution order FROM WHERE GROUP BY", "SELECT runs after HAVING", "ORDER BY LIMIT last", "cannot use aggregates in WHERE"),
                "Why does pushing filter conditions into WHERE instead of HAVING improve performance?",
                List.of("sql", "aggregation", "fundamentals"), 4
        ));

        list.add(q(
                "sql-window-functions",
                "Window Functions vs GROUP BY (Top-N per Group)",
                "SQL & Databases", "Medium",
                "Compare ROW_NUMBER(), RANK(), and DENSE_RANK(). Write a query to retrieve the highest-scoring mock interview per user.",
                "Unlike GROUP BY, which collapses multiple rows into one summary row per group, window functions compute aggregates or rankings across a related window of rows while preserving every individual row. ROW_NUMBER() assigns unique sequential integers (1,2,3,4). RANK() assigns equal ranks to ties and skips numbers (1,1,3). DENSE_RANK() assigns equal ranks without gaps (1,1,2). Using a CTE with ROW_NUMBER() OVER (PARTITION BY user_id ORDER BY overall_score DESC, completed_at DESC) cleanly extracts each user's top mock interview.",
                "WITH ranked AS (\n  SELECT user_id, id, overall_score,\n         ROW_NUMBER() OVER (PARTITION BY user_id ORDER BY overall_score DESC) AS rn\n  FROM mock_interviews\n  WHERE status = 'completed'\n)\nSELECT user_id, id, overall_score FROM ranked WHERE rn = 1;",
                "sql",
                List.of("preserves individual rows", "PARTITION BY and ORDER BY", "ROW_NUMBER unique sequential", "RANK skips ties", "DENSE_RANK no gaps", "top-N per group CTE"),
                "How would you compute a rolling 7-day average score using a window frame clause?",
                List.of("window-functions", "sql", "analytics"), 6
        ));

        list.add(q(
                "sql-query-optimization",
                "Diagnosing Slow SQL Queries with EXPLAIN",
                "SQL & Databases", "Hard",
                "A production query suddenly takes 8 seconds instead of 40 ms. Walk through how you diagnose and optimize it systematically.",
                "Start by running EXPLAIN (and EXPLAIN ANALYZE in MySQL 8+) to inspect the execution plan: look for type=ALL (full table scans), large estimated rows, Using filesort, Using temporary, and unused indexes (key=NULL). Check for non-sargable predicates such as functions on indexed columns (WHERE YEAR(created_at) = 2026) or leading wildcards (LIKE '%abc'). Verify composite index column order, avoid SELECT *, eliminate N+1 query loops in application code using batching/JOINs, and inspect stale statistics or lock contention. Measure before and after with realistic cardinality.",
                "EXPLAIN ANALYZE\nSELECT id, title FROM questions\nWHERE category = 'System Design' AND difficulty = 'Hard';\n-- Check: index scan vs ALL, filesort, actual row count & loop time",
                "sql",
                List.of("EXPLAIN ANALYZE execution plan", "full table scan type ALL", "filesort temporary tables", "sargable range predicates", "N+1 query problem", "covering index avoid SELECT *"),
                "How does deep OFFSET pagination (e.g., LIMIT 20 OFFSET 100000) degrade, and how do you fix it with keyset pagination?",
                List.of("performance", "mysql", "debugging"), 8
        ));

        list.add(q(
                "sql-sql-vs-nosql",
                "SQL vs NoSQL: Choosing the Right Database",
                "SQL & Databases", "Medium",
                "How do you decide between a relational SQL database (MySQL/Postgres) and a NoSQL store (MongoDB, Redis, Cassandra, DynamoDB)?",
                "Choose SQL when you have structured relational data, complex multi-table joins, ad-hoc reporting, and strong ACID transaction guarantees (e.g., billing, user accounts, orders). Choose NoSQL when specific access patterns justify relaxing joins or strong consistency: document DBs for flexible evolving schemas, key-value stores (Redis) for ultra-low-latency caching/sessions, wide-column stores (Cassandra) for massive write-heavy time-series logs distributed across regions. Often the best architecture uses polyglot persistence—SQL as the source of truth paired with Redis for caching or OpenSearch for full-text search.",
                "// Example pairing:\n// MySQL     -> users, orders, transactions (ACID source of truth)\n// Redis     -> session cache, rate limiter counters (in-memory)\n// OpenSearch -> full-text question/document search",
                "text",
                List.of("ACID transactions SQL", "structured schema and joins", "flexible document schema", "access pattern driven NoSQL", "horizontal write scaling", "polyglot persistence"),
                "What challenges arise when you need cross-document consistency in a NoSQL database?",
                List.of("architecture", "nosql", "sql"), 6
        ));

        // ==================== 4. SYSTEM DESIGN (8) ====================
        list.add(q(
                "sd-url-shortener",
                "Design a URL Shortener (TinyURL)",
                "System Design", "Medium",
                "Design a scalable URL shortening service supporting custom aliases, fast redirects, expiration, and click analytics.",
                "Clarify read/write ratio (typically 100:1 reads to writes), short link length, expiration, and analytics. For key generation, use Base62 encoding ([a-zA-Z0-9]) over a distributed unique ID (Snowflake or pre-allocated ID range from a coordinator/DB) giving 62^7 ≈ 3.5 trillion unique 7-character codes without collision checks. Redirects return HTTP 301 (permanent, cached by browsers—fewer hits on analytics) or 302 (temporary, hits server so clicks are tracked accurately). Put Redis in front of the primary DB for hot URLs, shard storage by short_code hash, and emit click events asynchronously via Kafka to an analytics store.",
                "// Base62 capacity:\n// 6 chars = 62^6 ≈ 56.8 billion URLs\n// 7 chars = 62^7 ≈ 3.52 trillion URLs",
                "text",
                List.of("Base62 encoding", "301 vs 302 redirect analytics", "Redis read-through cache", "distributed unique ID Snowflake", "sharding by short code", "async click analytics queue"),
                "How would you prevent abuse, spam URLs, and cache penetration from nonexistent short codes?",
                List.of("system-design", "caching", "scalability"), 10
        ));

        list.add(q(
                "sd-caching-strategies",
                "Caching Patterns & Handling Cache Failures",
                "System Design", "Medium",
                "Compare cache-aside, write-through, and write-behind caching. How do you mitigate cache stampede, cache penetration, and cache avalanche?",
                "In cache-aside (lazy loading), the app checks Redis first, loads from DB on miss, and populates the cache—simple and resilient but risks brief staleness. Write-through writes synchronously to cache and DB together for strong freshness with higher write latency. Write-behind buffers writes in cache and flushes asynchronously for huge write throughput, risking data loss on crash. Prevent cache stampede (thundering herd on hot key expiry) with request coalescing/single-flight locks or background refresh. Prevent penetration (missing keys) using Bloom filters or short-TTL null caching. Prevent avalanche (mass simultaneous expiry) with jittered TTLs.",
                "// Add random jitter to avoid simultaneous mass expiry:\nlong ttlSeconds = 300 + ThreadLocalRandom.current().nextInt(60);",
                "java",
                List.of("cache-aside lazy loading", "write-through vs write-behind", "cache stampede single-flight lock", "cache penetration bloom filter", "cache avalanche TTL jitter", "invalidation staleness"),
                "How do you handle race conditions between a concurrent DB read filling the cache and a DB write invalidating it?",
                List.of("caching", "redis", "reliability"), 7
        ));

        list.add(q(
                "sd-rate-limiter",
                "Designing a Distributed Rate Limiter",
                "System Design", "Hard",
                "Design an API rate limiter supporting per-user and per-IP quotas across multiple API servers. Compare token bucket and sliding window algorithms.",
                "Rate limiting protects backends from abuse, burst traffic, and noisy neighbors, typically placed at the API Gateway. Common algorithms: Fixed Window Counter (simple, but allows 2x burst across window boundaries), Sliding Window Log (accurate, high memory), Sliding Window Counter (good approximation with low memory), Token Bucket (allows controlled bursts up to bucket capacity refilled steadily), and Leaky Bucket (smooths output at a fixed rate). In a distributed cluster, store counters in Redis and execute checks + decrements atomically via a Lua script to prevent race conditions. Return HTTP 429 Too Many Requests with Retry-After and X-RateLimit-* headers. Fail open or closed based on business criticality.",
                "-- Response on limit exceeded:\nHTTP/1.1 429 Too Many Requests\nRetry-After: 12\nX-RateLimit-Limit: 100\nX-RateLimit-Remaining: 0",
                "http",
                List.of("token bucket bursts", "sliding window counter", "Redis atomic Lua script", "HTTP 429 Retry-After", "API gateway placement", "fail open vs fail closed"),
                "What happens if Redis becomes unreachable—do you fail open or fail closed for login vs search endpoints?",
                List.of("rate-limiting", "distributed", "redis"), 9
        ));

        list.add(q(
                "sd-cap-theorem",
                "CAP Theorem & Eventual Consistency in Practice",
                "System Design", "Medium",
                "Explain the CAP theorem accurately. Why can't you simply 'drop P'? Give real examples of CP vs AP systems.",
                "CAP states that during a network partition (P) in a distributed data store, you must choose between Consistency (C: every read returns the latest write or an error) and Availability (A: every non-failing node returns a response, even if stale). Because network partitions inevitably happen in real distributed systems, you cannot sacrifice P—you design either CP (preferring linearizability/rejecting writes on minority side, e.g., etcd, ZooKeeper, bank ledgers) or AP (serving reads/writes on both sides and reconciling later via eventual consistency, conflict resolution, or CRDTs, e.g., DynamoDB, Cassandra, DNS). During normal operation without partitions, PACELC describes the latency vs consistency trade-off.",
                "// CP example: banking ledger, distributed lock manager (rejects stale writes)\n// AP example: shopping cart, DNS, social feed likes (eventual convergence)",
                "text",
                List.of("consistency availability partition tolerance", "partitions are inevitable", "CP rejects stale reads", "AP eventual consistency", "conflict resolution CRDT", "PACELC latency trade-off"),
                "What is the difference between strong consistency, read-your-writes consistency, and eventual consistency?",
                List.of("distributed-systems", "cap", "theory"), 6
        ));

        list.add(q(
                "sd-load-balancing",
                "Load Balancing Algorithms & L4 vs L7",
                "System Design", "Easy",
                "Compare Layer 4 (transport) and Layer 7 (application) load balancers, health checks, and common routing algorithms.",
                "An L4 load balancer routes TCP/UDP traffic using IP and port without inspecting payloads—very fast with low overhead. An L7 load balancer terminates HTTP/HTTPS and understands URLs, headers, and cookies, enabling path-based routing (/api vs /static), TLS termination, WAF rules, and canary rollouts. Common algorithms include Round Robin, Weighted Round Robin, Least Connections (better when request durations vary), and Consistent Hashing (useful for stateful caches so node additions remap minimal keys). Active and passive health checks remove unhealthy nodes automatically, and load balancers themselves use active-passive/DNS failover to avoid becoming a single point of failure.",
                "// L7 routing example:\n// /api/*    -> backend-service-pool\n// /static/* -> CDN / object storage\n// Header X-Canary: true -> v2-pool",
                "text",
                List.of("L4 TCP IP fast", "L7 HTTP path header routing", "round robin least connections", "consistent hashing", "TLS termination", "health checks failover"),
                "Why should session state be stored externally (e.g., Redis or signed JWT) rather than relying solely on sticky sessions?",
                List.of("load-balancing", "infrastructure", "scalability"), 5
        ));

        list.add(q(
                "sd-message-queues",
                "Message Queues vs Event Streams (RabbitMQ vs Kafka)",
                "System Design", "Medium",
                "Why do distributed architectures introduce asynchronous messaging? Compare task queues (RabbitMQ) with durable event logs (Kafka).",
                "Async messaging decouples producers from consumers, absorbs traffic spikes (load leveling), improves user-facing latency (offloading emails, video processing, webhooks), and isolates downstream outages. RabbitMQ uses smart brokers/dumb consumers with push delivery, flexible routing exchanges, and removes messages once acknowledged—ideal for complex job queues. Kafka is an append-only distributed commit log organized into partitioned topics; consumers pull at their own pace and track offsets, allowing multiple independent consumer groups and historical replay. Always design consumers to be idempotent and configure dead-letter queues (DLQ) for poison messages.",
                "// Reliability essentials:\n// 1. At-least-once delivery + idempotent consumer (dedupe by event_id)\n// 2. Exponential backoff retries\n// 3. Dead-Letter Queue (DLQ) for permanently failing messages",
                "text",
                List.of("decoupling and load leveling", "Kafka append-only log replay", "consumer groups and offsets", "RabbitMQ push delete on ack", "idempotent consumers", "dead-letter queue DLQ"),
                "How do you guarantee ordering of events for a single user or order in Kafka?",
                List.of("kafka", "messaging", "async"), 7
        ));

        list.add(q(
                "sd-database-sharding",
                "Database Scaling: Read Replicas, Partitioning & Sharding",
                "System Design", "Hard",
                "Walk through the progression of scaling a relational database from a single node to handling tens of thousands of queries per second.",
                "Scale in order of increasing complexity: (1) Optimize queries, add indexes, and tune connection pools; (2) Add caching (Redis/CDN) to cut redundant reads; (3) Vertical scaling (more RAM/CPU/NVMe); (4) Read replicas for read-heavy workloads while watching replication lag; (5) Vertical partitioning (split big blobs or separate domains); (6) Horizontal sharding—splitting rows across independent DB nodes by a shard key (e.g., hash(user_id) or range). Watch out for hot shards (celebrity problem), cross-shard joins, distributed transactions, and painful resharding (mitigated with consistent hashing or virtual shards).",
                "// Shard key checklist:\n// - High cardinality & even distribution\n// - Matches primary query access pattern (e.g., user_id / tenant_id)\n// - Avoids hot spots and cross-shard fan-out",
                "text",
                List.of("indexes and caching first", "read replicas replication lag", "vertical vs horizontal sharding", "shard key selection", "hot shard celebrity problem", "cross-shard joins consistent hashing"),
                "How would you zero-downtime migrate a live database when resharding from 4 shards to 8?",
                List.of("sharding", "databases", "scalability"), 9
        ));

        list.add(q(
                "sd-consistent-hashing",
                "Consistent Hashing Explained",
                "System Design", "Hard",
                "Why does naive hash(key) % N break when nodes are added or removed in a distributed cache? Explain consistent hashing and virtual nodes.",
                "With modulo hashing hash(key) % N, changing N from 4 to 5 remaps nearly all keys simultaneously, causing a massive cache miss storm and DB overload. Consistent hashing places both nodes and keys on a circular hash ring (0 to 2^32 - 1). Each key routes clockwise to the first node encountered. When a node is added or removed, only about K/N keys belonging to the neighboring arc need to move. Adding virtual nodes (many hash points per physical server) smooths uneven load distribution and lets higher-capacity servers take proportionally more keys.",
                "// Ring lookup:\n// SortedMap<Long, String> ring (TreeMap)\n// tailMap(keyHash) -> firstEntry(), else wrap around to ring.firstEntry()",
                "java",
                List.of("modulo rehashing storm", "circular hash ring", "K/N keys remapped", "virtual nodes even distribution", "clockwise lookup TreeMap", "heterogeneous server weights"),
                "How does consistent hashing behave when a single hot key receives 30% of all traffic?",
                List.of("distributed-systems", "hashing", "caching"), 8
        ));

        // ==================== 5. WEB & APIs (8) ====================
        list.add(q(
                "web-rest-http-methods",
                "REST Principles, Idempotency & HTTP Status Codes",
                "Web & APIs", "Easy",
                "Explain the difference between PUT and PATCH, define idempotency in HTTP APIs, and list the most important HTTP status codes for REST services.",
                "An HTTP method is idempotent if repeating the identical request produces the same server state as sending it once. GET, HEAD, PUT, and DELETE are idempotent; POST is generally not (it may create duplicate resources unless protected by an idempotency key). PUT replaces the full target resource, whereas PATCH applies a partial update. Key status codes: 200 OK, 201 Created (with Location header), 204 No Content, 400 Bad Request, 401 Unauthorized (unauthenticated), 403 Forbidden (authenticated but lacks permission), 404 Not Found, 409 Conflict, 422 Unprocessable Entity, 429 Too Many Requests, and 500/502/503 server errors.",
                "// Example idempotency key header for safe payment retries:\nPOST /api/payments\nIdempotency-Key: 9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
                "http",
                List.of("idempotency definition", "PUT full replace vs PATCH partial", "POST not idempotent", "401 vs 403 distinction", "200 201 204 409 429", "idempotency key retries"),
                "Why shouldn't a REST API return HTTP 200 OK with `{ \"error\": true }` inside the JSON body?",
                List.of("rest", "http", "apis"), 5
        ));

        list.add(q(
                "web-jwt-vs-sessions",
                "JWT vs Server-Side Sessions for Authentication",
                "Web & APIs", "Medium",
                "Compare opaque server-side sessions (stored in Redis/MySQL) with stateless JWTs. Where should tokens be stored in a browser?",
                "Server-side sessions store auth state in a DB or Redis and send only a random session ID cookie to the browser; revocation is instant (delete the record) and payloads stay tiny, at the cost of a shared store lookup per request. JWTs are signed self-contained JSON payloads (header.payload.signature) allowing stateless verification across microservices without DB lookups—however, JWTs are harder to revoke early (requiring short TTLs + refresh tokens or a denylist) and anyone can base64-decode claims (never store secrets inside). In browsers, store tokens in HttpOnly, Secure, SameSite cookies rather than localStorage to mitigate XSS theft.",
                "// Recommended browser cookie flags:\nSet-Cookie: im_session=<token>; HttpOnly; Secure; SameSite=Lax; Path=/",
                "http",
                List.of("stateful opaque session vs stateless JWT", "instant revocation session advantage", "JWT payload is base64 not encrypted", "short TTL refresh token", "HttpOnly Secure SameSite cookie", "localStorage XSS risk"),
                "How do you safely implement logout and token rotation when using JWT access + refresh tokens?",
                List.of("auth", "jwt", "security"), 7
        ));

        list.add(q(
                "web-cors-preflight",
                "CORS Explained & Preflight OPTIONS Requests",
                "Web & APIs", "Easy",
                "What problem does the Same-Origin Policy solve, how does CORS relax it safely, and when does a browser send a preflight OPTIONS request?",
                "The Same-Origin Policy blocks scripts on one origin (scheme + host + port) from reading responses fetched from a different origin, preventing malicious sites from reading authenticated data from another domain. CORS (Cross-Origin Resource Sharing) lets a server explicitly whitelist allowed origins, methods, and headers via response headers like Access-Control-Allow-Origin. Note that CORS is enforced by browsers—not curl or Postman. For 'non-simple' requests (e.g., PUT/DELETE, JSON Content-Type, or custom Authorization headers), the browser first sends an OPTIONS preflight request to verify permission before executing the actual request.",
                "Access-Control-Allow-Origin: https://app.example.com\nAccess-Control-Allow-Methods: GET, POST, PUT, DELETE\nAccess-Control-Allow-Headers: Content-Type, Authorization\nAccess-Control-Allow-Credentials: true",
                "http",
                List.of("same-origin scheme host port", "browser enforced security", "Access-Control-Allow-Origin", "preflight OPTIONS request", "non-simple headers Content-Type", "wildcard invalid with credentials"),
                "Why does `Access-Control-Allow-Origin: *` fail when the client sends cookies with `credentials: 'include'`?",
                List.of("cors", "http", "browser"), 5
        ));

        list.add(q(
                "web-xss-csrf-sqli",
                "Preventing XSS, CSRF, and SQL Injection",
                "Web & APIs", "Medium",
                "Explain XSS, CSRF, and SQL Injection attack vectors and the primary defensive controls for each.",
                "XSS (Cross-Site Scripting) injects malicious JavaScript into a page viewed by other users; prevent it by context-aware output encoding (using textContent / escaping HTML instead of raw innerHTML), strict Content-Security-Policy (CSP), and HttpOnly cookies. CSRF (Cross-Site Request Forgery) tricks a logged-in user's browser into submitting an unintended state-changing request; defend with SameSite=Lax/Strict cookies, anti-CSRF tokens, and checking Origin/Referer headers. SQL Injection alters query syntax via unsanitized input; ALWAYS prevent it using parameterized PreparedStatements or ORM bindings—never string concatenation.",
                "// Safe SQL with PreparedStatement:\nPreparedStatement ps = conn.prepareStatement(\n    \"SELECT id, full_name FROM users WHERE email = ?\");\nps.setString(1, email);",
                "java",
                List.of("XSS output encoding CSP", "HttpOnly cookies", "CSRF SameSite anti-CSRF token", "SQL injection parameterized PreparedStatement", "never concatenate SQL strings", "textContent vs innerHTML"),
                "Why isn't input sanitization alone sufficient to prevent XSS or SQL injection?",
                List.of("security", "owasp", "web"), 7
        ));

        list.add(q(
                "web-websockets-vs-sse-polling",
                "WebSockets vs SSE vs Long Polling",
                "Web & APIs", "Medium",
                "How do you deliver real-time updates from server to browser? Compare short polling, long polling, Server-Sent Events (SSE), and WebSockets.",
                "Short polling requests updates on a fixed timer—simple, but wastes bandwidth and adds delay. Long polling holds an HTTP request open until new data arrives or it times out, then immediately reconnects. Server-Sent Events (SSE) keeps a single unidirectional HTTP stream open (server -> client) with automatic reconnection and works naturally over HTTP/2—ideal for live notifications, stock tickers, or AI token streaming. WebSockets upgrade HTTP to a full-duplex persistent TCP channel (bidirectional)—best for chat, multiplayer games, and collaborative editing where clients send frequent messages too.",
                "// Browser SSE subscription:\nconst es = new EventSource('/api/events');\nes.onmessage = (e) => console.log(JSON.parse(e.data));",
                "javascript",
                List.of("short polling wasteful", "long polling open request", "SSE server to client unidirectional", "SSE auto reconnect HTTP/2", "WebSocket full-duplex bidirectional", "real-time use cases"),
                "What scaling challenges arise when horizontally scaling WebSocket servers behind a load balancer?",
                List.of("realtime", "websockets", "http"), 6
        ));

        list.add(q(
                "web-browser-url-journey",
                "What Happens When You Type a URL Into a Browser?",
                "Web & APIs", "Easy",
                "Trace the complete lifecycle from typing https://example.com in a browser address bar to pixels painted on screen.",
                "1) Parse URL and check HSTS/caches. 2) DNS lookup (browser cache -> OS cache -> resolver -> root/TLD/authoritative nameservers) resolves hostname to an IP. 3) TCP 3-way handshake (SYN, SYN-ACK, ACK) and TLS handshake (certificate verification, key exchange). 4) Browser sends HTTP GET request; server/CDN processes and returns HTML response. 5) Browser parses HTML into DOM and CSS into CSSOM, combines them into a Render Tree, runs Layout (geometry), Paint, and Compositing while executing JavaScript (respecting defer/async).",
                "// High-level pipeline:\n// URL -> DNS -> TCP/TLS -> HTTP -> HTML/CSS Parse -> DOM+CSSOM -> Layout -> Paint -> Composite",
                "text",
                List.of("DNS resolution cache hierarchy", "TCP three-way handshake", "TLS certificate key exchange", "HTTP request response", "DOM CSSOM render tree", "layout paint composite"),
                "How do script tags with `defer` vs `async` affect HTML parsing?",
                List.of("browser", "networking", "fundamentals"), 6
        ));

        list.add(q(
                "web-js-event-loop",
                "JavaScript Event Loop: Microtasks vs Macrotasks",
                "Web & APIs", "Medium",
                "Explain how single-threaded JavaScript handles asynchronous code using the call stack, Web APIs, microtask queue, and macrotask queue.",
                "JavaScript executes code synchronously on a single call stack. Async operations (timers, fetch, DOM events) are handed off to browser/runtime Web APIs. When ready, callbacks queue into either the Microtask Queue (Promise .then/.catch, queueMicrotask, MutationObserver) or the Macrotask/Task Queue (setTimeout, setInterval, I/O). Whenever the call stack empties, the event loop drains EVERY pending microtask first (even newly queued ones) before taking a single macrotask and potentially repainting the UI. This is why resolved Promises always execute before setTimeout(..., 0).",
                "console.log('1');\nsetTimeout(() => console.log('2'), 0);\nPromise.resolve().then(() => console.log('3'));\nconsole.log('4');\n// Output: 1, 4, 3, 2",
                "javascript",
                List.of("single-threaded call stack", "Web APIs offloading", "microtask queue Promises", "macrotask queue setTimeout", "microtasks drain before macrotask", "1 4 3 2 execution order"),
                "How can an infinite Promise recursion freeze the browser UI?",
                List.of("javascript", "async", "event-loop"), 6
        ));

        list.add(q(
                "web-api-pagination-versioning",
                "API Design: Pagination, Filtering & Versioning",
                "Web & APIs", "Hard",
                "How would you design a clean, backward-compatible REST API for a high-traffic feed endpoint supporting pagination, filtering, and evolving schemas?",
                "Avoid returning unbounded arrays. Use cursor-based (keyset) pagination (`?cursor=...&limit=20`) for large or frequently changing feeds because it stays O(log n) and avoids duplicate/skipped items caused by concurrent inserts (unlike OFFSET pagination). Include `nextCursor` and `hasMore` metadata. Standardize error envelopes (code, message, requestId, fieldErrors), support idempotency keys for mutations, and maintain backward compatibility by only adding optional fields. For breaking changes, version via URI path (`/api/v2/...`) or version header with a documented deprecation sunset policy.",
                "{\n  \"items\": [ ... ],\n  \"pageInfo\": { \"nextCursor\": \"eyJpZCI6MTQyfQ\", \"hasMore\": true }\n}",
                "json",
                List.of("cursor keyset pagination", "OFFSET skips duplicates", "structured error envelope", "additive backward compatibility", "URI or header versioning", "deprecation sunset policy"),
                "What metadata would you encode inside an opaque cursor token, and why should it include a tie-breaker ID?",
                List.of("api-design", "pagination", "rest"), 7
        ));

        // ==================== 6. OS & NETWORKING (8) ====================
        list.add(q(
                "os-process-vs-thread",
                "Process vs Thread & Context Switching",
                "OS & Networking", "Easy",
                "Compare processes and threads in an operating system. Why is switching between threads cheaper than switching between processes?",
                "A process is an isolated running program with its own virtual address space, heap, file descriptors, and security context. A thread is the smallest unit of CPU execution inside a process; threads share the parent's heap, code, and open files, while each thread keeps its own stack, registers, and program counter. Context switching between threads only saves/restores CPU registers and stack pointers. Switching between processes additionally switches page tables (CR3 register) and flushes/invalidates TLB cache entries, adding significant overhead. Processes communicate via IPC (pipes, sockets, shared memory), whereas threads share memory and need synchronization.",
                "// Shared by threads: Code, Data, Heap, File Descriptors\n// Private per thread: Stack, Registers, Program Counter, TLS",
                "text",
                List.of("process isolated address space", "threads share heap code", "thread private stack registers", "context switch page table TLB flush", "IPC vs shared memory", "synchronization race conditions"),
                "How do virtual threads (Java 21 Project Loom) differ from OS platform threads?",
                List.of("os", "concurrency", "threads"), 5
        ));

        list.add(q(
                "os-deadlock-conditions",
                "Deadlocks: Four Coffman Conditions & Prevention",
                "OS & Networking", "Medium",
                "State the four necessary conditions for a deadlock. How do production systems prevent, avoid, or recover from deadlocks?",
                "A deadlock occurs when threads/transactions wait forever on each other in a cycle. All four Coffman conditions must hold simultaneously: (1) Mutual Exclusion (non-shareable resource), (2) Hold and Wait (holding one lock while waiting for another), (3) No Preemption (locks can't be forcibly taken), and (4) Circular Wait. The most practical prevention strategy is breaking Circular Wait via strict global lock ordering (always lock Account A with smaller ID before B). Alternatively, use tryLock() with timeouts, keep critical sections tiny, or let databases run wait-for-graph deadlock detection and abort one victim transaction.",
                "// Break circular wait with deterministic lock ordering:\nObject first = a.id < b.id ? a : b;\nObject second = a.id < b.id ? b : a;\nsynchronized (first) { synchronized (second) { /* transfer */ } }",
                "java",
                List.of("mutual exclusion", "hold and wait", "no preemption", "circular wait", "global lock ordering", "timeout tryLock deadlock detection"),
                "What is the difference between deadlock, livelock, and thread starvation?",
                List.of("os", "deadlock", "concurrency"), 6
        ));

        list.add(q(
                "os-virtual-memory-paging",
                "Virtual Memory, Paging & Page Faults",
                "OS & Networking", "Medium",
                "How does virtual memory work? Explain page tables, the TLB, page faults, and thrashing.",
                "Virtual memory gives every process the illusion of a contiguous private address space larger than physical RAM. Memory is divided into fixed-size pages (typically 4 KB) mapped to physical frames via page tables managed by the OS and hardware MMU. The TLB (Translation Lookaside Buffer) caches recent virtual-to-physical translations for fast lookups. Accessing an unmapped/swapped-out page triggers a page fault: the OS loads the page from disk (major fault) or allocates a zeroed/copy-on-write page (minor fault). If working sets exceed physical RAM, constant swapping causes thrashing—CPU utilization collapses as the system spends all time doing disk I/O.",
                "// Address translation flow:\n// Virtual Addr -> TLB lookup (hit: fast!) -> Page Table walk -> Physical Frame\n// If absent -> Page Fault trap -> OS loads page from disk -> retry instruction",
                "text",
                List.of("virtual contiguous address space", "pages and physical frames", "MMU page table translation", "TLB cache", "minor vs major page fault", "thrashing working set"),
                "How does copy-on-write make fork() fast on Unix/Linux systems?",
                List.of("os", "memory", "paging"), 7
        ));

        list.add(q(
                "net-tcp-vs-udp",
                "TCP vs UDP & The 3-Way Handshake",
                "OS & Networking", "Easy",
                "Compare TCP and UDP in terms of reliability, ordering, header overhead, and use cases. Explain TCP's 3-way handshake and graceful close.",
                "TCP is connection-oriented, reliable, and ordered: it performs a 3-way handshake (SYN, SYN-ACK, ACK), uses sequence numbers, ACKs, retransmissions, flow control (sliding window), and congestion control—making it ideal for HTTP, databases, email, and file transfer. UDP is connectionless, lightweight (8-byte header vs 20+ bytes), unordered, and doesn't retransmit—ideal for DNS, VoIP, live video, and fast-paced games where stale packets are worse than dropped ones. Closing a TCP connection uses a 4-way handshake (FIN/ACK both ways) with TIME_WAIT to handle delayed packets.",
                "// TCP 3-way handshake:\n// Client --[SYN seq=x]----------> Server\n// Client <--[SYN-ACK seq=y,ack=x+1]-- Server\n// Client --[ACK ack=y+1]--------> Server",
                "text",
                List.of("TCP reliable ordered connection", "SYN SYN-ACK ACK handshake", "flow and congestion control", "UDP connectionless low overhead", "retransmission vs latency", "DNS VoIP streaming use cases"),
                "Why does HTTP/3 switch from TCP to QUIC (built on UDP)?",
                List.of("networking", "tcp", "udp"), 5
        ));

        list.add(q(
                "net-tls-https",
                "How HTTPS & TLS 1.3 Secure Traffic",
                "OS & Networking", "Medium",
                "Explain how TLS uses both asymmetric and symmetric cryptography to establish a secure HTTPS connection in 1-RTT.",
                "Asymmetric cryptography (RSA/ECDSA/ECDHE) is secure for key exchange and authentication without a pre-shared secret, but is too slow for bulk data. Symmetric encryption (AES-GCM, ChaCha20) is blazingly fast for encrypting traffic once both sides share a session key. During the TLS 1.3 handshake, the client sends its supported cipher suites and key share; the server replies with its certificate (signed by a trusted CA), proof of private key possession, and key share. Both derive the same ephemeral session key via Diffie-Hellman (providing Forward Secrecy). After 1 round trip, all HTTP data flows encrypted and integrity-checked.",
                "// TLS 1.3 hybrid encryption:\n// Asymmetric (Cert + ECDHE) -> verify identity & derive shared key\n// Symmetric (AES-256-GCM)   -> fast encrypted bulk data + integrity",
                "text",
                List.of("asymmetric key exchange and auth", "symmetric fast bulk encryption", "certificate authority CA verification", "ECDHE forward secrecy", "1-RTT TLS 1.3 handshake", "AES-GCM integrity"),
                "What is Forward Secrecy, and why does it matter if a server's private key leaks later?",
                List.of("security", "tls", "https"), 7
        ));

        list.add(q(
                "os-cpu-scheduling",
                "CPU Scheduling Algorithms & Trade-offs",
                "OS & Networking", "Easy",
                "Compare FCFS, Shortest Job First (SJF), Round Robin, and Multilevel Feedback Queue (MLFQ) scheduling algorithms.",
                "FCFS (First-Come First-Served) is simple and non-preemptive but suffers from the convoy effect when a long job blocks short ones. SJF minimizes average waiting time but requires knowing burst lengths in advance and can starve long jobs. Round Robin gives each runnable thread a fixed time quantum preemptively, providing fair responsiveness for interactive systems (too small wastes time on context switches; too large acts like FCFS). MLFQ (used conceptually in Linux/Windows) boosts interactive/I/O-bound threads to higher-priority queues while demoting CPU hogs, balancing responsiveness and throughput.",
                "// Key metrics:\n// Turnaround Time = Completion - Arrival\n// Waiting Time    = Turnaround - Burst\n// Response Time   = First CPU Run - Arrival",
                "text",
                List.of("FCFS convoy effect", "SJF optimal average wait starvation", "Round Robin time quantum", "context switch overhead", "MLFQ priority feedback", "interactive vs CPU-bound"),
                "How does priority inversion happen, and how does priority inheritance solve it?",
                List.of("os", "scheduling", "fundamentals"), 5
        ));

        list.add(q(
                "net-dns-architecture",
                "How DNS Works, Record Types & TTL Caching",
                "OS & Networking", "Easy",
                "Explain the hierarchical DNS lookup flow, key DNS record types (A, AAAA, CNAME, MX, TXT), and the trade-offs of DNS TTL.",
                "DNS translates domain names to IP addresses via a distributed hierarchy. On a cache miss, a recursive resolver queries Root servers -> TLD servers (.com/.dev) -> Authoritative nameserver for the domain, then caches the result for its TTL (Time To Live). Common records: A (IPv4), AAAA (IPv6), CNAME (alias to another hostname), MX (mail server routing), TXT (verification, SPF/DKIM), and NS (delegation). A long TTL improves lookup speed and lowers load on authoritative DNS; a short TTL allows faster failover and blue/green migrations at the cost of higher query volume.",
                "// Common record examples:\n// example.com.   A      93.184.216.34\n// www            CNAME  example.com.\n// example.com.   MX 10  mail.example.com.",
                "text",
                List.of("root TLD authoritative hierarchy", "recursive resolver caching", "A AAAA CNAME MX TXT records", "TTL speed vs failover trade-off", "distributed UDP port 53", "DNS cache poisoning DNSSEC"),
                "Why is CNAME generally not allowed on the zone apex (root domain like example.com)?",
                List.of("dns", "networking", "web"), 5
        ));

        list.add(q(
                "os-concurrency-io-models",
                "Blocking I/O vs Non-Blocking I/O & epoll",
                "OS & Networking", "Hard",
                "Explain the C10K problem and how I/O multiplexing (select/poll/epoll) allows a single server to handle tens of thousands of concurrent connections.",
                "In a classic thread-per-connection blocking I/O model, 10,000 idle sockets require 10,000 OS threads—consuming gigabytes of stack memory and drowning the CPU in context switching. Non-blocking I/O returns immediately if data isn't ready, while I/O multiplexing lets a small event-loop thread pool watch thousands of sockets simultaneously. Older select/poll scan every file descriptor in O(n) on every call and copy sets between user/kernel space. Linux epoll (and macOS kqueue) maintains an interest list inside the kernel and returns only ready file descriptors in O(1) per ready event—powering Nginx, Netty, and Node.js.",
                "// Classic thread-per-conn: 10k conns = 10k threads (high RAM + context switches)\n// epoll event loop: few worker threads handle 10k+ sockets with O(ready) cost",
                "text",
                List.of("C10K thread-per-connection problem", "blocking vs non-blocking I/O", "I/O multiplexing event loop", "select poll O(n) scan", "epoll O(1) ready events", "kernel space Nginx Netty"),
                "Compare epoll level-triggered vs edge-triggered modes.",
                List.of("os", "networking", "performance"), 8
        ));

        return list;
    }

    private static Question q(
            String slug,
            String title,
            String category,
            String difficulty,
            String prompt,
            String idealAnswer,
            String codeSnippet,
            String codeLanguage,
            List<String> keyPoints,
            String followUp,
            List<String> tags,
            int estimatedMinutes
    ) {
        Question q = new Question();
        q.slug = slug;
        q.title = title;
        q.category = category;
        q.difficulty = difficulty;
        q.prompt = prompt;
        q.idealAnswer = idealAnswer;
        q.codeSnippet = codeSnippet;
        q.codeLanguage = codeLanguage;
        q.keyPoints = new ArrayList<>(keyPoints);
        q.followUp = followUp;
        q.tags = new ArrayList<>(tags);
        q.estimatedMinutes = estimatedMinutes;
        return q;
    }
}
