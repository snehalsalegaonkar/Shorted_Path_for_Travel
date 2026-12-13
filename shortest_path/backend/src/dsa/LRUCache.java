package dsa;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LRUCache {
    private static class Node {
        String key;
        String value;
        Node prev;
        Node next;

        Node(String key, String value) {
            this.key = key;
            this.value = value;
        }
    }

    private final int capacity;
    private final Map<String, Node> map = new HashMap<>();
    private final Node head = new Node("", "");
    private final Node tail = new Node("", "");
    private int hits = 0;
    private int misses = 0;

    public LRUCache(int capacity) {
        this.capacity = capacity;
        head.next = tail;
        tail.prev = head;
    }

    public synchronized String get(String key) {
        Node node = map.get(key);
        if (node == null) {
            misses++;
            return null;
        }
        hits++;
        moveToFront(node);
        return node.value;
    }

    public synchronized void put(String key, String value) {
        Node existing = map.get(key);
        if (existing != null) {
            existing.value = value;
            moveToFront(existing);
            return;
        }
        if (map.size() == capacity) {
            Node lru = tail.prev;
            remove(lru);
            map.remove(lru.key);
        }
        Node fresh = new Node(key, value);
        map.put(key, fresh);
        addFront(fresh);
    }

    public synchronized List<String> getOrderedKeys() {
        List<String> keys = new ArrayList<>();
        Node curr = head.next;
        while (curr != tail) {
            keys.add(curr.key);
            curr = curr.next;
        }
        return keys;
    }

    public synchronized int getHits() { return hits; }
    public synchronized int getMisses() { return misses; }
    public synchronized int getCapacity() { return capacity; }

    private void moveToFront(Node node) {
        remove(node);
        addFront(node);
    }

    private void remove(Node node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void addFront(Node node) {
        node.next = head.next;
        node.prev = head;
        head.next.prev = node;
        head.next = node;
    }
}
