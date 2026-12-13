import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dsa.LRUCache;
import dsa.RouteGraph;
import dsa.Trie;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainServer {
    private static final Trie cityTrie = new Trie();
    private static final LRUCache routeCache = new LRUCache(4);
    private static final RouteGraph graph = new RouteGraph();
    private static Path frontendDir;

    public static void main(String[] args) throws IOException {
        seedData();
        frontendDir = locateFrontendDir();

        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", MainServer::handleStatic);
        server.createContext("/api/suggest", MainServer::handleSuggest);
        server.createContext("/api/add-city", MainServer::handleAddCity);
        server.createContext("/api/route", MainServer::handleRoute);
        server.createContext("/api/cache", MainServer::handleCacheState);

        server.setExecutor(null);
        System.out.println("====================================================");
        System.out.println("DSA Full-Stack Explorer Server Started!");
        System.out.println("Frontend folder : " + (frontendDir != null ? frontendDir.toAbsolutePath() : "NOT FOUND"));
        System.out.println("Open in Chrome  : http://localhost:" + port);
        System.out.println("====================================================");
        server.start();
    }

    private static Path locateFrontendDir() {
        List<Path> searchRoots = new ArrayList<>();
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        searchRoots.add(cwd);
        if (cwd.getParent() != null) searchRoots.add(cwd.getParent());
        if (cwd.getParent() != null && cwd.getParent().getParent() != null) {
            searchRoots.add(cwd.getParent().getParent());
        }

        try {
            Path codeLoc = Paths.get(MainServer.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            searchRoots.add(codeLoc);
            if (codeLoc.getParent() != null) searchRoots.add(codeLoc.getParent());
            if (codeLoc.getParent() != null && codeLoc.getParent().getParent() != null) {
                searchRoots.add(codeLoc.getParent().getParent());
            }
        } catch (URISyntaxException ignored) {
        }

        for (Path root : searchRoots) {
            Path direct = root.resolve("frontend").normalize();
            if (Files.isDirectory(direct) && Files.exists(direct.resolve("index.html"))) {
                return direct;
            }
            Path nested = root.resolve("dsa-fullstack-explorer-fixed").resolve("frontend").normalize();
            if (Files.isDirectory(nested) && Files.exists(nested.resolve("index.html"))) {
                return nested;
            }
        }
        return null;
    }

    private static void seedData() {
        String[] cities = {
            "Nagpur", "Nashik", "Nanded", "Pune", "Mumbai",
            "Hyderabad", "Bengaluru", "Delhi", "Chennai", "Kolkata"
        };
        for (String city : cities) {
            cityTrie.insert(city);
        }

        graph.addBidirectionalRoute("Nagpur", "Pune", 700);
        graph.addBidirectionalRoute("Nagpur", "Hyderabad", 500);
        graph.addBidirectionalRoute("Nagpur", "Delhi", 1050);
        graph.addBidirectionalRoute("Pune", "Mumbai", 150);
        graph.addBidirectionalRoute("Pune", "Nashik", 210);
        graph.addBidirectionalRoute("Mumbai", "Nashik", 170);
        graph.addBidirectionalRoute("Nagpur", "Nanded", 330);
        graph.addBidirectionalRoute("Nanded", "Hyderabad", 280);
        graph.addBidirectionalRoute("Hyderabad", "Bengaluru", 570);
        graph.addBidirectionalRoute("Bengaluru", "Chennai", 350);
        graph.addBidirectionalRoute("Hyderabad", "Chennai", 630);
        graph.addBidirectionalRoute("Delhi", "Kolkata", 1500);
    }

    private static void handleStatic(HttpExchange exchange) throws IOException {
        String reqPath = exchange.getRequestURI().getPath();
        if (reqPath.equals("/") || reqPath.isEmpty()) {
            reqPath = "/index.html";
        }

        if (frontendDir == null) {
            frontendDir = locateFrontendDir();
        }

        if (frontendDir == null) {
            sendJson(exchange, 404, "{\"error\":\"Frontend directory not found\",\"cwd\":\"" + escape(Paths.get("").toAbsolutePath().toString()) + "\"}");
            return;
        }

        String relative = reqPath.startsWith("/") ? reqPath.substring(1) : reqPath;
        Path filePath = frontendDir.resolve(relative).normalize();

        if (!filePath.startsWith(frontendDir) || !Files.exists(filePath) || Files.isDirectory(filePath)) {
            sendJson(exchange, 404, "{\"error\":\"File not found: " + escape(reqPath) + "\"}");
            return;
        }

        String contentType = "text/plain; charset=utf-8";
        if (reqPath.endsWith(".html")) contentType = "text/html; charset=utf-8";
        else if (reqPath.endsWith(".css")) contentType = "text/css; charset=utf-8";
        else if (reqPath.endsWith(".js")) contentType = "application/javascript; charset=utf-8";

        byte[] bytes = Files.readAllBytes(filePath);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void handleSuggest(HttpExchange exchange) throws IOException {
        long start = System.nanoTime();
        Map<String, String> params = queryParams(exchange.getRequestURI().getRawQuery());
        String q = params.getOrDefault("q", "");
        List<String> suggestions = cityTrie.searchPrefix(q, 10);
        long elapsedMicros = (System.nanoTime() - start) / 1_000;

        String json = String.format(
            "{\"query\":\"%s\",\"timeMicros\":%d,\"suggestions\":[%s]}",
            escape(q), elapsedMicros, toJsonArray(suggestions)
        );
        sendJson(exchange, 200, json);
    }

    private static void handleAddCity(HttpExchange exchange) throws IOException {
        Map<String, String> params = queryParams(exchange.getRequestURI().getRawQuery());
        String city = params.getOrDefault("name", "").trim();
        if (city.isEmpty()) {
            sendJson(exchange, 400, "{\"error\":\"City name required\"}");
            return;
        }
        cityTrie.insert(city);
        sendJson(exchange, 200, "{\"status\":\"inserted\",\"city\":\"" + escape(city) + "\"}");
    }

    private static void handleRoute(HttpExchange exchange) throws IOException {
        long start = System.nanoTime();
        Map<String, String> params = queryParams(exchange.getRequestURI().getRawQuery());
        String from = params.getOrDefault("from", "").trim();
        String to = params.getOrDefault("to", "").trim();
        String cacheKey = from + " -> " + to;

        String cached = routeCache.get(cacheKey);
        boolean cacheHit = cached != null;
        String payload;

        if (cacheHit) {
            long elapsedMicros = (System.nanoTime() - start) / 1_000;
            payload = cached.replace("\"cacheHit\":false", "\"cacheHit\":true")
                            .replaceFirst("\"timeMicros\":\\d+", "\"timeMicros\":" + elapsedMicros);
        } else {
            RouteGraph.RouteResult res = graph.shortestPath(from, to);
            long elapsedMicros = (System.nanoTime() - start) / 1_000;
            payload = String.format(
                "{\"from\":\"%s\",\"to\":\"%s\",\"totalCost\":%d,\"path\":[%s],\"cacheHit\":false,\"timeMicros\":%d}",
                escape(from), escape(to), res.totalCost, toJsonArray(res.path), elapsedMicros
            );
            if (res.totalCost >= 0) {
                routeCache.put(cacheKey, payload);
            }
        }
        sendJson(exchange, 200, payload);
    }

    private static void handleCacheState(HttpExchange exchange) throws IOException {
        String json = String.format(
            "{\"capacity\":%d,\"hits\":%d,\"misses\":%d,\"keys\":[%s]}",
            routeCache.getCapacity(), routeCache.getHits(), routeCache.getMisses(),
            toJsonArray(routeCache.getOrderedKeys())
        );
        sendJson(exchange, 200, json);
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, String> queryParams(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) return map;
        for (String pair : rawQuery.split("&")) {
            String[] kv = pair.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(k, v);
        }
        return map;
    }

    private static String toJsonArray(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(escape(items.get(i))).append("\"");
        }
        return sb.toString();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
