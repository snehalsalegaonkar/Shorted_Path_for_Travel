package dsa;

import java.util.*;

public class RouteGraph {
    public static class Edge {
        public final String to;
        public final int cost;

        public Edge(String to, int cost) {
            this.to = to;
            this.cost = cost;
        }
    }

    public static class RouteResult {
        public final List<String> path;
        public final int totalCost;

        public RouteResult(List<String> path, int totalCost) {
            this.path = path;
            this.totalCost = totalCost;
        }
    }

    private final Map<String, List<Edge>> adj = new HashMap<>();

    public synchronized void addBidirectionalRoute(String a, String b, int cost) {
        adj.computeIfAbsent(a, k -> new ArrayList<>()).add(new Edge(b, cost));
        adj.computeIfAbsent(b, k -> new ArrayList<>()).add(new Edge(a, cost));
    }

    public synchronized Set<String> getCities() {
        return new TreeSet<>(adj.keySet());
    }

    public synchronized RouteResult shortestPath(String source, String target) {
        if (!adj.containsKey(source) || !adj.containsKey(target)) {
            return new RouteResult(Collections.emptyList(), -1);
        }

        Map<String, Integer> dist = new HashMap<>();
        Map<String, String> parent = new HashMap<>();
        for (String city : adj.keySet()) {
            dist.put(city, Integer.MAX_VALUE);
        }
        dist.put(source, 0);

        PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingInt(dist::get));
        pq.offer(source);

        while (!pq.isEmpty()) {
            String u = pq.poll();
            if (u.equals(target)) break;

            int d = dist.get(u);
            for (Edge edge : adj.getOrDefault(u, Collections.emptyList())) {
                int nd = d + edge.cost;
                if (nd < dist.get(edge.to)) {
                    dist.put(edge.to, nd);
                    parent.put(edge.to, u);
                    pq.offer(edge.to);
                }
            }
        }

        if (dist.get(target) == Integer.MAX_VALUE) {
            return new RouteResult(Collections.emptyList(), -1);
        }

        LinkedList<String> path = new LinkedList<>();
        String curr = target;
        while (curr != null) {
            path.addFirst(curr);
            curr = parent.get(curr);
        }

        return new RouteResult(path, dist.get(target));
    }
}
