package videocomposer.service;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.concurrent.Executors;

/**
 * 出力フォルダ内のファイルを、同一LAN内の他端末（スマホ等）から
 * ブラウザ経由でダウンロードできるようにする、超軽量なローカルHTTPサーバー。
 * QRコードと組み合わせて「スマホでスキャンしてダウンロード」を実現する。
 */
public class LocalFileServer {

    private HttpServer server;
    private int port = -1;
    private Path servedDir;

    public synchronized String start(Path dirToServe) throws IOException {
        stop();
        this.servedDir = dirToServe.toAbsolutePath().normalize();

        int[] candidatePorts = {8642, 8643, 8765, 9090, 0};
        IOException lastError = null;
        for (int p : candidatePorts) {
            try {
                server = HttpServer.create(new InetSocketAddress(p), 0);
                port = server.getAddress().getPort();
                break;
            } catch (IOException e) {
                lastError = e;
            }
        }
        if (server == null) {
            throw (lastError != null) ? lastError : new IOException("ローカルサーバーの起動に失敗しました");
        }

        server.createContext("/download/", exchange -> {
            try {
                String path = exchange.getRequestURI().getPath();
                String name = URLDecoder.decode(path.substring("/download/".length()), StandardCharsets.UTF_8);
                Path target = servedDir.resolve(name).normalize();
                if (!target.startsWith(servedDir) || !Files.exists(target) || !Files.isRegularFile(target)) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                byte[] data = Files.readAllBytes(target);
                String lower = name.toLowerCase();
                String contentType = lower.endsWith(".mp4") ? "video/mp4"
                        : lower.endsWith(".png") ? "image/png"
                        : lower.endsWith(".jpg") || lower.endsWith(".jpeg") ? "image/jpeg"
                        : "application/octet-stream";
                exchange.getResponseHeaders().add("Content-Type", contentType);
                exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"" + name + "\"");
                exchange.sendResponseHeaders(200, data.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(data);
                }
            } catch (Exception e) {
                try { exchange.sendResponseHeaders(500, -1); } catch (IOException ignored) {}
            } finally {
                exchange.close();
            }
        });

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        return localUrlBase();
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
            port = -1;
        }
    }

    public synchronized boolean isRunning() {
        return server != null;
    }

    public String urlFor(String fileName) {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return localUrlBase() + "/download/" + encoded;
    }

    private String localUrlBase() {
        return "http://" + findLanIp() + ":" + port;
    }

    public static String findLanIp() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (iface.isLoopback() || !iface.isUp() || iface.isVirtual()) continue;
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {
        }
        return "127.0.0.1";
    }
}
