package com.cybnexis.dsa;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

public final class DSAStabilityTest {

    private static int assertions;

    private DSAStabilityTest() {}

    public static void main(String[] args) {
        testLinkedList();
        testQueueAndStack();
        testHeaps();
        testBinarySearchTree();
        testGraphAndTraversals();
        testTrie();
        testSlidingWindow();
        testMergeSort();
        System.out.println("DSA stability tests passed (" + assertions + " assertions).");
    }

    private static void testLinkedList() {
        CyberLinkedList<String> list = new CyberLinkedList<>();
        assertTrue(list.isEmpty(), "new list is empty");
        assertThrows(NoSuchElementException.class, list::removeFirst, "removeFirst on empty");
        assertThrows(NoSuchElementException.class, list::removeLast, "removeLast on empty");
        list.addLast(null);
        list.addFirst("duplicate");
        list.addLast("duplicate");
        assertEquals(3, list.size(), "list size");
        assertTrue(list.contains(null), "null lookup");
        assertTrue(list.remove(null), "remove null");
        assertTrue(list.remove("duplicate"), "remove first duplicate");
        assertEquals("duplicate", list.get(0), "remaining duplicate");

        IteratorProbe<String> probe = new IteratorProbe<>(list);
        list.addLast("changed");
        assertThrows(ConcurrentModificationException.class, probe::hasNext, "fail-fast iterator");

        list.clear();
        for (int i = 0; i < 100_000; i++) list.addLast(String.valueOf(i));
        assertEquals(100_000, list.size(), "large list size");
        assertEquals("0", list.getFirst(), "large list first");
        assertEquals("99999", list.getLast(), "large list last");
        assertEquals("99999", list.removeLast(), "large list tail removal");
    }

    private static void testQueueAndStack() {
        CyberQueue<Integer> queue = new CyberQueue<>();
        assertThrows(NoSuchElementException.class, queue::dequeue, "dequeue on empty");
        for (int i = 0; i < 50_000; i++) queue.enqueue(i);
        assertEquals(0, queue.peek(), "queue FIFO peek");
        for (int i = 0; i < 50_000; i++) assertEquals(i, queue.dequeue(), "queue FIFO order");
        assertTrue(queue.isEmpty(), "queue drained");

        CyberStack<Integer> stack = new CyberStack<>();
        assertThrows(NoSuchElementException.class, stack::pop, "pop on empty");
        stack.push(1);
        stack.push(2);
        assertEquals(2, stack.pop(), "stack LIFO");
        assertEquals(1, stack.pop(), "stack LIFO remainder");
    }

    private static void testHeaps() {
        CyberMaxHeap<Integer> max = new CyberMaxHeap<>(Integer::compare);
        CyberMinHeap<Integer> min = new CyberMinHeap<>(Integer::compare);
        assertThrows(NoSuchElementException.class, max::extractMax, "extract max on empty");
        assertThrows(NoSuchElementException.class, min::extractMin, "extract min on empty");
        int[] values = new int[10_000];
        for (int i = 0; i < values.length; i++) {
            values[i] = (i * 7919) % 997;
            max.insert(values[i]);
            min.insert(values[i]);
        }
        assertHeapInvariant(max.toList(), Integer::compare, true);
        assertHeapInvariant(min.toList(), Integer::compare, false);
        Arrays.sort(values);
        for (int i = values.length - 1; i >= 0; i--) {
            assertEquals(values[i], max.extractMax(), "max heap ordering");
        }
        for (int value : values) assertEquals(value, min.extractMin(), "min heap ordering");
        for (int value : new int[]{1, 2, 3, 4}) {
            max.insert(value);
            min.insert(value);
        }
        assertEquals(2, max.removeIf(value -> value % 2 == 0), "max heap remove matches");
        assertEquals(2, min.removeIf(value -> value % 2 == 0), "min heap remove matches");
        assertEquals(3, max.peekMax(), "max heap invariant after remove");
        assertEquals(1, min.peekMin(), "min heap invariant after remove");
    }

    private static void testBinarySearchTree() {
        CyberBST<Integer> tree = new CyberBST<>(Integer::compare);
        assertTrue(tree.min() == null && tree.max() == null, "empty tree extrema");
        tree.insert(5);
        tree.insert(5);
        tree.insert(3);
        tree.insert(7);
        assertEquals(Arrays.asList(5, 5), tree.rangeQuery(5, 5), "inclusive duplicate range");
        assertTrue(tree.contains(3), "tree contains");
        assertEquals(Integer.valueOf(3), tree.min(), "tree minimum");
        assertEquals(Integer.valueOf(7), tree.max(), "tree maximum");

        tree.clear();
        for (int i = 0; i < 5_000; i++) tree.insert(i);
        List<Integer> sorted = tree.inOrder();
        assertEquals(5_000, sorted.size(), "large tree size");
        assertEquals(Integer.valueOf(0), sorted.get(0), "large tree first");
        assertEquals(Integer.valueOf(4_999), sorted.get(sorted.size() - 1), "large tree last");
        assertEquals(101, tree.rangeQuery(2_000, 2_100).size(), "large tree range");
        assertThrows(IllegalArgumentException.class, () -> tree.rangeQuery(2, 1), "reversed range");
    }

    private static void testGraphAndTraversals() {
        CyberGraph graph = new CyberGraph(false);
        graph.addNode("A", "HOST", "a");
        graph.addEdge("A", "B", "ab");
        graph.addEdge("A", "C", "ac");
        graph.addEdge("B", "D", "bd");
        graph.addEdge("C", "D", "cd");
        graph.addEdge("D", "D", "loop");
        assertEquals(5, graph.edgeCount(), "logical edge count including self-loop");
        assertEquals(4, graph.nodeCount(), "graph nodes");
        assertThrows(UnsupportedOperationException.class, () -> graph.getNodes().clear(), "node map snapshot");
        assertThrows(UnsupportedOperationException.class, () -> graph.getEdges("A").clear(), "edge list snapshot");

        BFSTraversal.BFSResult bfs = new BFSTraversal(graph).run("A");
        assertEquals(Arrays.asList("A", "B", "C", "D"), bfs.visitOrder, "BFS order");
        assertEquals(Integer.valueOf(2), bfs.levelMap.get("D"), "BFS shortest distance");
        assertEquals(Arrays.asList("A", "B", "C"), new BFSTraversal(graph).run("A", 1).visitOrder,
                "BFS depth limit");
        assertThrows(IllegalArgumentException.class, () -> new BFSTraversal(graph).run("A", -1),
                "negative BFS depth");

        DFSTraversal dfs = new DFSTraversal(graph);
        DFSTraversal.DFSResult result = dfs.run("A");
        assertEquals(Arrays.asList("A", "B", "D", "C"), result.visitOrder, "DFS recursive-order equivalent");
        assertEquals("D", result.parentMap.get("C"), "DFS parent follows actual traversal tree");
        assertEquals(1, result.paths.size(), "DFS spanning-tree leaf paths");
        assertEquals(Arrays.asList("A", "B", "D", "C"), result.paths.get(0), "DFS leaf path");
        assertEquals(Arrays.asList(Arrays.asList("A", "B", "D")), dfs.findAllPaths("A", "D", 1),
                "bounded simple paths");

        CyberGraph chain = new CyberGraph(true);
        for (int i = 0; i < 20_000; i++) {
            chain.addNode("n" + i, "N", "");
            if (i > 0) chain.addEdge("n" + (i - 1), "n" + i, "");
        }
        assertEquals(20_000, new DFSTraversal(chain).run("n0").visitOrder.size(), "iterative deep DFS");
        assertEquals(20_000, new BFSTraversal(chain).run("n0").visitOrder.size(), "large BFS");
    }

    private static void testTrie() {
        CyberTrie trie = new CyberTrie();
        assertTrue(!trie.hasPrefix(""), "empty trie has no signatures");
        trie.insert("Select");
        trie.insert("SELECT");
        trie.insert("union");
        assertEquals(2, trie.getSignatureCount(), "case-insensitive duplicate insert");
        assertTrue(trie.exactMatch("sElEcT"), "case-insensitive exact match");
        assertTrue(trie.hasPrefix("sel"), "prefix match");
        assertEquals("union", trie.findMatch("UNION all select"), "first text-order match");
        assertEquals(Arrays.asList("union", "select"), trie.findAllMatches("union select UNION"),
                "unique matches in text order");
        assertEquals(null, trie.findMatch(null), "null text");
        assertEquals(new ArrayList<String>(), new CyberTrie().findAllMatches("select"),
                "no match in empty trie");
    }

    private static void testSlidingWindow() {
        assertThrows(IllegalArgumentException.class, () -> new SlidingWindow(0), "zero window");
        assertThrows(ArithmeticException.class, () -> new SlidingWindow(Long.MAX_VALUE), "overflow window");
        SlidingWindow window = new SlidingWindow(10);
        window.add(1_000);
        window.add(2_000);
        assertEquals(2, window.count(11_000), "window includes exact boundary");
        assertEquals(1, window.count(11_001), "window expires past boundary");
        assertThrows(IllegalArgumentException.class, () -> window.add(1_500), "out-of-order event");
        window.clear();
        window.add(500);
        assertEquals(1, window.count(500), "window usable after clear");
        assertThrows(IllegalArgumentException.class, () -> window.isThresholdReached(0), "zero threshold");
    }

    private static void testMergeSort() {
        record StableItem(int key, String value) {}
        List<StableItem> items = new ArrayList<>(Arrays.asList(
                new StableItem(2, "first"), new StableItem(1, "middle"), new StableItem(2, "last")));
        List<StableItem> sorted = MergeSort.sorted(items, Comparator.comparingInt(StableItem::key));
        assertEquals(Arrays.asList("middle", "first", "last"),
                Arrays.asList(sorted.get(0).value(), sorted.get(1).value(), sorted.get(2).value()),
                "stable merge sort");
        assertEquals(2, items.get(0).key(), "sorted copy leaves input unchanged");
        MergeSort.sort(items, Comparator.comparingInt(StableItem::key));
        assertEquals(1, items.get(0).key(), "in-place merge sort");
        assertThrows(NullPointerException.class,
                () -> MergeSort.sorted((List<Integer>) null, Comparator.<Integer>naturalOrder()),
                "null sorted input");
    }

    private static <T> void assertHeapInvariant(List<T> heap, Comparator<T> comparator, boolean maxHeap) {
        for (int i = 1; i < heap.size(); i++) {
            int parent = (i - 1) / 2;
            int order = comparator.compare(heap.get(parent), heap.get(i));
            assertTrue(maxHeap ? order >= 0 : order <= 0, "heap invariant at index " + i);
        }
    }

    private static void assertTrue(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        assertions++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void assertThrows(Class<? extends Throwable> type, Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (Throwable actual) {
            if (type.isInstance(actual)) return;
            throw new AssertionError(message + ": expected " + type.getName() + " but got " + actual, actual);
        }
        throw new AssertionError(message + ": expected " + type.getName());
    }

    private static final class IteratorProbe<T> {
        private final java.util.Iterator<T> iterator;

        IteratorProbe(Iterable<T> iterable) {
            iterator = iterable.iterator();
        }

        boolean hasNext() {
            return iterator.hasNext();
        }
    }
}
