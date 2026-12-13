package dsa;

import java.util.ArrayList;
import java.util.List;

public class Trie {
    private static class Node {
        Node[] children = new Node[26];
        boolean isEnd;
        String originalWord;
    }

    private final Node root = new Node();

    public synchronized void insert(String word) {
        if (word == null || word.isEmpty()) return;
        String clean = word.toLowerCase().trim();
        Node curr = root;
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch < 'a' || ch > 'z') continue;
            int idx = ch - 'a';
            if (curr.children[idx] == null) {
                curr.children[idx] = new Node();
            }
            curr = curr.children[idx];
        }
        curr.isEnd = true;
        curr.originalWord = word.trim();
    }

    public synchronized List<String> searchPrefix(String prefix, int limit) {
        List<String> results = new ArrayList<>();
        if (prefix == null) return results;
        String clean = prefix.toLowerCase().trim();
        Node curr = root;

        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch < 'a' || ch > 'z') return results;
            int idx = ch - 'a';
            if (curr.children[idx] == null) return results;
            curr = curr.children[idx];
        }

        dfs(curr, results, limit);
        return results;
    }

    private void dfs(Node node, List<String> results, int limit) {
        if (results.size() >= limit) return;
        if (node.isEnd && node.originalWord != null) {
            results.add(node.originalWord);
        }
        for (int i = 0; i < 26; i++) {
            if (node.children[i] != null) {
                dfs(node.children[i], results, limit);
                if (results.size() >= limit) return;
            }
        }
    }
}
