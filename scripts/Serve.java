import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.zip.GZIPOutputStream;

/**
 * 开发用静态服务器：把两个前端 dist 按 /m 与 /admin 挂在同一端口，
 * 并把 /api、/uploads、/sse 反代到后端，模拟生产环境的 Nginx 布局。
 *
 * /sse 必须走流式转发：SSE 是长连接，若像普通接口一样读到完整响应再返回，浏览器永远收不到事件。
 *
 * 用法：java Serve.java <port> <mobileDist> <adminDist>
 */
public class Serve {

    private static final String BACKEND = "http://127.0.0.1:8080";
    private static final HttpClient CLIENT =
            HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private static Path mobileRoot;
    private static Path adminRoot;

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(args[0]);
        mobileRoot = Paths.get(args[1]).toAbsolutePath().normalize();
        adminRoot = Paths.get(args[2]).toAbsolutePath().normalize();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", Serve::handle);
        // SSE 长连接会占住线程，线程池留足余量
        server.setExecutor(Executors.newFixedThreadPool(32));
        server.start();
        System.out.println("移动端: http://127.0.0.1:" + port + "/m/");
        System.out.println("后台  : http://127.0.0.1:" + port + "/admin/");
        System.out.println("SSE   : /sse/ 已启用流式反代");
    }

    private static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getRawPath();
        applySecurityHeaders(ex);
        try {
            if (path.startsWith("/sse/")) {
                proxyStream(ex);
            } else if (path.startsWith("/api/") || path.startsWith("/uploads/")) {
                proxy(ex);
            } else if (path.equals("/") || path.equals("/m") || path.equals("/admin")) {
                redirect(ex, path.equals("/admin") ? "/admin/" : "/m/");
            } else if (path.startsWith("/m/")) {
                serveStatic(ex, mobileRoot, path.substring(3));
            } else if (path.startsWith("/admin/")) {
                serveStatic(ex, adminRoot, path.substring(7));
            } else {
                notFound(ex);
            }
        } catch (Exception e) {
            byte[] body = ("server error: " + e).getBytes();
            ex.sendResponseHeaders(500, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        }
    }

    private static void serveStatic(HttpExchange ex, Path root, String rel) throws IOException {
        if (rel.isEmpty()) {
            rel = "index.html";
        }
        Path file = root.resolve(rel).normalize();
        if (!file.startsWith(root)) {
            notFound(ex);
            return;
        }
        if (Files.isDirectory(file)) {
            file = file.resolve("index.html");
        }
        if (!Files.isRegularFile(file)) {
            // 前端路由（history 模式）回落到 index.html
            if (!rel.contains(".")) {
                file = root.resolve("index.html");
            } else {
                notFound(ex);
                return;
            }
        }
        byte[] data = Files.readAllBytes(file);
        String type = contentType(file.toString());
        ex.getResponseHeaders().set("Content-Type", type);
        // 带 hash 的构建产物可以长期缓存，HTML 每次校验，避免更新后仍用旧页面
        if (rel.startsWith("assets/")) {
            ex.getResponseHeaders().set("Cache-Control", "public, max-age=31536000, immutable");
        } else {
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
        }
        if (isCompressible(type) && data.length > 1024 && acceptsGzip(ex)) {
            data = gzip(data);
            ex.getResponseHeaders().set("Content-Encoding", "gzip");
            ex.getResponseHeaders().set("Vary", "Accept-Encoding");
        }
        if ("HEAD".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(200, -1);
            ex.close();
            return;
        }
        ex.sendResponseHeaders(200, data.length);
        ex.getResponseBody().write(data);
        ex.close();
    }

    /** 统一安全响应头（CSP 允许内联样式，兼容 Element Plus / Vant） */
    private static void applySecurityHeaders(HttpExchange ex) {
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.getResponseHeaders().set("X-Frame-Options", "DENY");
        ex.getResponseHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
        ex.getResponseHeaders().set("Permissions-Policy", "geolocation=(), microphone=()");
        ex.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                        + "img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'; "
                        + "object-src 'none'; base-uri 'self'; frame-ancestors 'none'");
    }

    private static boolean isCompressible(String type) {
        return type.startsWith("text/") || type.contains("javascript") || type.contains("json")
                || type.contains("svg");
    }

    private static boolean acceptsGzip(HttpExchange ex) {
        String header = ex.getRequestHeaders().getFirst("Accept-Encoding");
        return header != null && header.toLowerCase().contains("gzip");
    }

    private static byte[] gzip(byte[] data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length / 2);
        try (GZIPOutputStream gzip = new GZIPOutputStream(out)) {
            gzip.write(data);
        }
        return out.toByteArray();
    }

    private static void proxy(HttpExchange ex) throws Exception {
        URI target = URI.create(BACKEND + ex.getRequestURI().toString());
        byte[] body = ex.getRequestBody().readAllBytes();

        HttpRequest.Builder builder = HttpRequest.newBuilder(target);
        builder.method(ex.getRequestMethod(), body.length == 0
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(body));

        copyRequestHeaders(ex, builder);

        HttpResponse<byte[]> resp = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());

        resp.headers().map().forEach((key, values) -> {
            String k = key.toLowerCase();
            if (k.equals("content-length") || k.equals("transfer-encoding") || k.equals("connection")) {
                return;
            }
            for (String v : values) {
                ex.getResponseHeaders().add(key, v);
            }
        });

        byte[] respBody = resp.body();
        ex.sendResponseHeaders(resp.statusCode(), respBody.length == 0 ? -1 : respBody.length);
        if (respBody.length > 0) {
            ex.getResponseBody().write(respBody);
        }
        ex.close();
    }

    /** SSE 流式转发：边收边发、及时 flush，不做整体缓冲 */
    private static void proxyStream(HttpExchange ex) throws Exception {
        URI target = URI.create(BACKEND + ex.getRequestURI().toString());
        HttpRequest.Builder builder = HttpRequest.newBuilder(target).GET();
        copyRequestHeaders(ex, builder);

        HttpResponse<InputStream> resp = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        ex.getResponseHeaders().set("Content-Type",
                resp.headers().firstValue("content-type").orElse("text/event-stream; charset=utf-8"));
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.getResponseHeaders().set("X-Accel-Buffering", "no");
        ex.sendResponseHeaders(resp.statusCode(), 0);

        try (InputStream in = resp.body(); OutputStream out = ex.getResponseBody()) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) >= 0) {
                out.write(buffer, 0, read);
                out.flush();
            }
        } catch (IOException ignored) {
            // 浏览器关闭页面或切换页面，正常断开
        } finally {
            ex.close();
        }
    }

    private static void copyRequestHeaders(HttpExchange ex, HttpRequest.Builder builder) {
        ex.getRequestHeaders().forEach((key, values) -> {
            String k = key.toLowerCase();
            // accept-encoding 交给后端决定；expect/upgrade 等属于受限头，HttpClient 不允许透传
            if (k.equals("host") || k.equals("connection") || k.equals("content-length")
                    || k.equals("accept-encoding") || k.equals("expect")
                    || k.equals("upgrade") || k.equals("te") || k.equals("transfer-encoding")) {
                return;
            }
            for (String v : values) {
                builder.header(key, v);
            }
        });
    }

    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private static void notFound(HttpExchange ex) throws IOException {
        byte[] body = "Not Found".getBytes();
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(404, body.length);
        ex.getResponseBody().write(body);
        ex.close();
    }

    private static String contentType(String name) {
        String lower = name.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=utf-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "text/javascript; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".ico")) return "image/x-icon";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        if (lower.endsWith(".ttf")) return "font/ttf";
        if (lower.endsWith(".map")) return "application/json";
        return "application/octet-stream";
    }
}
