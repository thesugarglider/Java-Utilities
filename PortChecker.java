import java.io.FileWriter;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.concurrent.*;

public class PortChecker {

    public static void main(String[] args) {
        // Define hosts and ports to check
        List<HostPort> targets = Arrays.asList(
                new HostPort("google.com", 80),
                new HostPort("github.com", 443),
                new HostPort("localhost", 8080),
                new HostPort("example.com", 22)
        );

        // Check connectivity
        List<PortCheckResult> results = checkPorts(targets);

        // Write results to JSON file
        writeResultsToJson(results, "port_check_results.json");

        System.out.println("Port check completed. Results written to port_check_results.json");
    }

    public static List<PortCheckResult> checkPorts(List<HostPort> targets) {
        List<PortCheckResult> results = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(10);

        try {
            List<Future<PortCheckResult>> futures = new ArrayList<>();

            for (HostPort target : targets) {
                Callable<PortCheckResult> task = () -> checkSinglePort(target);
                futures.add(executor.submit(task));
            }

            for (Future<PortCheckResult> future : futures) {
                try {
                    results.add(future.get(10, TimeUnit.SECONDS));
                } catch (TimeoutException e) {
                    results.add(new PortCheckResult(
                            future.get().getHost(),
                            future.get().getPort(),
                            false,
                            "Timeout after 10 seconds"
                    ));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            executor.shutdown();
        }

        return results;
    }

    private static PortCheckResult checkSinglePort(HostPort target) {
        String host = target.getHost();
        int port = target.getPort();

        try (Socket socket = new Socket()) {
            socket.connect(new java.net.InetSocketAddress(host, port), 5000);
            return new PortCheckResult(host, port, true, "Connection successful");
        } catch (Exception e) {
            return new PortCheckResult(host, port, false, e.getMessage());
        }
    }

    public static void writeResultsToJson(List<PortCheckResult> results, String filename) {
        try (FileWriter file = new FileWriter(filename)) {
            file.write("[\n");

            for (int i = 0; i < results.size(); i++) {
                PortCheckResult result = results.get(i);
                file.write("  {\n");
                file.write("    \"host\": \"" + escapeJson(result.getHost()) + "\",\n");
                file.write("    \"port\": " + result.getPort() + ",\n");
                file.write("    \"reachable\": " + result.isReachable() + ",\n");
                file.write("    \"message\": \"" + escapeJson(result.getMessage()) + "\",\n");
                file.write("    \"timestamp\": \"" + new Date() + "\"\n");
                file.write("  }");

                if (i < results.size() - 1) {
                    file.write(",");
                }
                file.write("\n");
            }

            file.write("]");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\b", "\\b")
                .replace("\f", "\\f")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    // Helper classes
    static class HostPort {
        private final String host;
        private final int port;

        public HostPort(String host, int port) {
            this.host = host;
            this.port = port;
        }

        public String getHost() { return host; }
        public int getPort() { return port; }
    }

    static class PortCheckResult {
        private final String host;
        private final int port;
        private final boolean reachable;
        private final String message;

        public PortCheckResult(String host, int port, boolean reachable, String message) {
            this.host = host;
            this.port = port;
            this.reachable = reachable;
            this.message = message;
        }

        public String getHost() { return host; }
        public int getPort() { return port; }
        public boolean isReachable() { return reachable; }
        public String getMessage() { return message; }
    }
}