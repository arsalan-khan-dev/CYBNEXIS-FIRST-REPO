# Existing Java DSA Audit and Real-Workload Integration Plan

## 1. Audit scope and evidence

The table below is based on the Java source under `src/com/cybnexis/dsa` and
its observed call sites. It distinguishes source presence and current demo
usage from verified correctness: no automated test suite, concurrency test, or
representative load benchmark was found. Proposed production mappings are
candidates, not claims that the current implementations are production-ready.

The current custom structures are `CyberLinkedList`, `CyberQueue`,
`CyberStack`, `CyberMaxHeap`, `CyberMinHeap`, `CyberBST`, `CyberTrie`,
`CyberGraph`, `BFSTraversal`, `DFSTraversal`, `MergeSort`, and `SlidingWindow`.
No custom HashMap or standalone general-purpose searching algorithm was found.
Hash maps in the implementation use Java's `java.util.HashMap`.

## 2. Source-verified structure and workload matrix

| Structure / current status | Current use and meaningful candidate responsibility | Input -> output | Complexity | Thread-safety, capacity, failure and required verification |
|---|---|---|---|---|
| `CyberLinkedList<T>` — implemented; used by queue, stack and suspicious-IP history | Preserve as a DSA primitive and for small bounded ordered histories; not a general production event store | Add/remove/find/get items -> ordered items or selected item | Add/remove at ends O(1); remove/search O(n); indexed get O(n); storage O(n) | Not thread-safe; unbounded. Null elements can be added but `remove`/`contains` dereference values and can fail on null. Test head/tail transitions, singleton removal, index bounds, duplicates, null contract, iterator behavior and randomized comparison to a reference list. |
| `CyberQueue<T>` — implemented; used by event engine, BFS and `SlidingWindow` | FIFO per-worker staging/frontier; a candidate only behind a bounded, observable ingress/backpressure layer | Enqueue item -> dequeue oldest item | Enqueue/dequeue/peek O(1); storage O(n) | Not thread-safe or bounded; current detection queue can grow without limit. Do not use directly across collector threads. Define full-queue policy, counters and shutdown behavior. Test FIFO, empty failures, bursts, limits, backpressure and concurrent ownership. |
| `CyberStack<T>` — implemented; used by DFS, blocklist undo and investigation steps | Retain for bounded local traversal and demos. Persist investigation and response history as authoritative database records, not stack memory. | Push item -> pop most-recent item | Push/pop/peek O(1); storage O(n) | Not thread-safe, unbounded and ephemeral. Test empty behavior, LIFO ordering, per-workflow limits and restart behavior; prove audit/history does not depend on it. |
| `CyberMaxHeap<T>` — implemented; used by alert service and threat scoring | Candidate in-memory priority view for a bounded worker; durable alert state remains authoritative in storage. | Items plus comparator -> highest-priority item | Insert/extract O(log n); peek O(1); snapshot O(n); storage O(n) | Not thread-safe or bounded. No indexed update/removal; mutable priority/status can make entries stale (already observed for alert status). Test comparator ties, ordering, duplicates, empty cases, rebuild after persisted state changes and bounded size. |
| `CyberMinHeap<T>` — implemented; used for oldest alert ordering | Candidate for bounded expiry/deadline scheduling if item updates and recovery are handled safely | Items plus comparator -> lowest-priority item | Insert/extract O(log n); peek O(1); snapshot O(n); storage O(n) | Not thread-safe or bounded; no update/removal handles. Test ordering, equal timestamps, stale entries, rebuild/restart, and maximum capacity. |
| `CyberBST<T>` — implemented; populated by `ThreatScoringService` | Preserve for teaching and small in-memory score demonstrations; not a production range index or database substitute | Comparable item / range -> find, ordered records or range matches | O(h) search/insert; range O(h+k); in-order O(n); worst-case h=n, so O(n) operations; storage O(n) | Not balanced; recursive operations can exhaust stack on skewed input. Threat scorer is not wired into the main detection/persistence path. Test sorted/reverse inserts, duplicates, comparator consistency, range endpoints, deep trees and compare against a reference sorted collection. |
| `CyberTrie` — implemented; used by SQL-signature detector | Keep as a candidate for bounded prefix/signature lookup over authorized normalized metadata or logs. Do not imply packet-payload inspection; initial product excludes full packet capture. | Insert normalized token/signature; scan text -> exact/prefix result or matching signatures | Insert/exact/prefix O(L); substring search worst case O(nL) for text length n and max signature length L; `findAllMatches` also pays repeated-result de-duplication cost | Not thread-safe; unbounded signatures and text. Empty/null insert silently does nothing; case normalization uses default locale; substring matches have no token boundaries. Specify limits and normalization, and test Unicode/locale, overlapping matches, adversarial long input, false positives and authorized source semantics. |
| `CyberGraph` — implemented; used by attack-graph builder and graph UI | Candidate in-memory graph for time-scoped observed communication and analyst investigation; logical observations must remain distinct from verified physical links | Node/edge observations -> adjacency graph and neighbors | Add node/edge expected O(1); neighbors O(degree); full traversal O(V+E); storage O(V+E) | Not thread-safe or bounded; duplicate edges allowed; mutable maps/lists are exposed; auto-created nodes can hide missing metadata. Test duplicate/self edges, directed/undirected counts, mutation isolation, size limits and provenance. Graph builder's positional event/detection association is a known defect. |
| BFS — implemented in `BFSTraversal`; uses custom queue | Bounded level traversal from an asset/host through explicit observed relationships | Graph + start + depth -> visit order, levels, parent map | O(V+E) time and O(V) auxiliary memory over visited subgraph | Depends on mutable, potentially oversized graph and non-thread-safe queue; validates start exists but needs limits and depth semantics. Test disconnected nodes, cycles, duplicate edges, max-depth boundaries and stable parent semantics. |
| DFS — implemented in `DFSTraversal`; uses custom stack | Bounded graph investigation traversal and one-path exploration | Graph + start -> visit order and parent map; optional source/target -> paths | Traversal O(V+E), O(V) auxiliary space. `findAllPaths` can require exponential output/time; recursion stack O(V) | Iterative traversal avoids recursion depth but `findAllPaths` is recursive and unbounded. Do not run all-path enumeration on production graphs without strict node/depth/path/output caps. Test cycles, disconnected targets, limits and traversal order. |
| `MergeSort` — implemented; used by forensic timeline builder | Stable in-memory ordering for bounded result pages where preserving custom sorting is valuable | List + comparator -> in-place ordered list or sorted copy | O(n log n) comparisons, O(n) auxiliary memory, O(log n) recursion | Not synchronized; comparator/list errors propagate. `List.get/set` makes performance dependent on list implementation; avoid linked-list inputs at scale. Test stability, empty/singleton, duplicates, reverse order, comparator ties, null contract and realistic page sizes. |
| `SlidingWindow` — implemented; used by brute-force, port-scan and DDoS detectors | Candidate per-key event-rate counter for normalized event-time detection with explicit expiry and key eviction | Timestamped events -> active count/threshold result | Amortized O(1) per append/eviction; O(k) memory for k events inside the window; a count that evicts many stale entries is O(k) | Not thread-safe; each window is unbounded; detector maps of unique keys can also grow unbounded. Assumes chronological enqueue order; out-of-order events and wall-clock jumps need policy. Validate duration/thresholds and test boundary timestamps, late events, burst caps, stale-key eviction and concurrency ownership. |

## 3. Custom algorithm inventory boundaries

- **HashMap:** no custom implementation exists in the inspected source. Use of
  JDK `HashMap` is verified. Do not add a custom map merely to satisfy the
  product vision.
- **Search:** BST lookup and graph traversals exist; no standalone binary or
  general searching algorithm suite was found.
- **Sorting:** custom generic merge sort exists and is used by timeline code.
- **Other algorithms:** attack graph construction and the detector rules are
  application algorithms, not additional data-structure implementations.

## 4. Recommended Java processing boundary

The product and custom processing engine remain Java-based. The Swing desktop
client is the primary operator console; it must not own a high-rate shared
collector queue or block the UI thread with ingestion/detection. For an
authorized pilot, place adapters and the custom DSA-backed processing pipeline
in a Java central service and/or separately deployed Java collectors, with a
versioned normalized-event contract.

`CyberQueue` is intrinsically unbounded; it is not made bounded by a worker
pool. Use it in the live path only behind an explicit bounded admission gate,
with a single owner enforcing capacity and overflow telemetry. Use a standard
bounded handoff queue between threads. If an enforceable bound cannot be
provided, retain `CyberQueue` as an educational implementation rather than a
live ingress queue. Use durable storage for source events and authoritative
alert/incident/audit state. Treat heaps, trees, windows and graphs as bounded,
rebuildable derived state with explicit partitioning, expiry and restart
behavior.

### Explicit thread-safety and worker ownership

None of the inspected custom structures may be assumed thread-safe. Production
defaults are:

- `CyberLinkedList`, `CyberQueue`, `CyberStack`, `CyberMaxHeap`,
  `CyberMinHeap`, `CyberBST`, `CyberTrie`, and `CyberGraph`: confined to one
  owning worker/module at a time; do not mutate concurrently or expose their
  mutable internals to other workers.
- `SlidingWindow` and each detector's per-key maps: single-writer per stable
  partition. Route an event key to one worker; any cross-partition aggregation
  uses a separate bounded reduction stage with immutable results.
- `BFSTraversal` / `DFSTraversal`: operate on an immutable graph snapshot or a
  graph exclusively owned for the duration; never traverse a graph while
  another worker mutates it.
- `MergeSort`: operate on a worker-owned copy/page; do not sort a collection
  another thread can mutate.
- All API/model values crossing worker boundaries are immutable snapshots or
  defensive copies. Database claims/leases, not a shared custom queue, decide
  authoritative ownership of durable work.

For partitioned detection, assign a stable `partition_key` (for example
source/destination identity or exporter + observation domain) and route each
partition serially to one worker. Different partitions can run concurrently.
Ordering for flow template/sequence parsing is enforced before event creation;
event-time windows use explicit bounded late-arrival handling. On worker
failure, discard its volatile DSA state and rebuild from retained events or
durable checkpoints; never infer that volatile state was persisted.

Do not add synchronization wrappers to every DSA by default: that can hide
contention and does not address unbounded capacity. If concurrent sharing is
necessary, first define ownership, bounds and expected contention, then add
targeted synchronization/concurrency tests and benchmark it against the
single-writer partition design. A custom structure only enters the live path
after its exact usage mode passes those tests.

## 5. Shared production acceptance requirements

Before any custom DSA participates in real monitoring:

1. Define and enforce input size, cardinality, time-window, graph traversal,
   result-count and memory limits appropriate to its workload.
2. Define ownership (single-thread confinement or explicit synchronization),
   lifecycle, restart/rebuild behavior, observability and failure policy.
3. Keep authoritative security records and workflow history durable and
   auditable; a failed DSA operation must be visible and must not become a
   success-shaped detection, dropped event, or invented relationship.
4. Add unit tests for empty/singleton/duplicate/boundary/error cases and
   property/randomized comparison against trusted reference behavior.
5. Add concurrency tests where the ownership model permits shared access,
   integration/replay tests with labeled authorized fixtures, and performance
   tests at surveyed event rates and realistic cardinalities.
6. Require the thread-confinement/partition rules above or explicit
   synchronization proof for each live structure and usage.
7. Document measured throughput, tail latency, memory and degradation behavior.
   No structure is considered production-qualified from asymptotic complexity
   alone.

## 6. Existing defects and phase ordering

- The final scheduler in `DetectionEngine` is shut down permanently by stop
  and cannot restart.
- Port-scan detection does not enforce the documented TCP-probe condition.
- The configured global DDoS threshold is not used to emit a global alert.
- `ThreatScoringService` is disconnected from the main detection/alert and
  score-persistence path.
- Alert heaps can become stale after database status changes.
- Graph event/detection matching is positional rather than explicit.
- Investigation history and blocklist undo are in-memory only.
- Detector windows and per-key maps have no explicit eviction/capacity policy.

These are stabilization and test priorities before the DSA engine is connected
to live authorized telemetry. Preserve academic value even if a production
workload uses a bounded/concurrent/durable alternative around or instead of a
specific custom structure.
