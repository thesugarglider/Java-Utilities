import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.*;

public class PortChecker {

    public static void main(String[] args) {
        try {
            // Read configuration from JSON file
            List<HostConfig> hosts = readConfigFromJson("hosts_config.json");
            int timeout = 5000;
            int maxThreads = 10;

            if (!hosts.isEmpty()) {
                System.out.println("Loaded " + hosts.size() + " hosts from config");

                // Check port connectivity
                List<PortCheckResult> results = checkPorts(hosts);

                // Write results to JSON file
                writeResultsToJson(results, "port_check_results.json");

                System.out.println("Port check completed. Results written to port_check_results.json");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static List<HostConfig> readConfigFromJson(String configFile) {
        List<HostConfig> hosts = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(configFile))) {
            StringBuilder jsonContent = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                jsonContent.append(line);
            }

            String json = jsonContent.toString();

            // Simple JSON parsing (for basic structure)
            // Extract hosts array content
            int hostsStart = json.indexOf("\"hosts\":") + 8;
            int hostsEnd = json.indexOf("]", hostsStart) + 1;

            if (hostsStart > 8 && hostsEnd > hostsStart) {
                String hostsArray = json.substring(hostsStart, hostsEnd);

                // Split by host objects
                String[] hostObjects = hostsArray.split("\\},\\s*\\{");

                for (String hostObj : hostObjects) {
                    // Clean up the string
                    hostObj = hostObj.replaceAll("[\\[\\]{}]", "").trim();

                    if (!hostObj.isEmpty()) {
                        String[] fields = hostObj.split(",");
                        String host = null;
                        int port = 0;
                        String description = "";

                        for (String field : fields) {
                            String[] keyValue = field.split(":");
                            if (keyValue.length == 2) {
                                String key = keyValue[0].trim().replace("\"", "");
                                String value = keyValue[1].trim().replace("\"", "");

                                switch (key) {
                                    case "host": host = value; break;
                                    case "port": port = Integer.parseInt(value); break;
                                    case "description": description = value; break;
                                }
                            }
                        }

                        if (host != null && port > 0) {
                            hosts.add(new HostConfig(host, port, description));
                        }
                    }
                }
            }

        } catch (Exception e) {
            System.err.println("Error reading config file: " + e.getMessage());
        }

        return hosts;
    }

    // Rest of the methods (checkPorts, checkSinglePort, writeResultsToJson) remain similar
    // to the previous examples, just using HostConfig instead of HostPort

    static class HostConfig {
        private final String host;
        private final int port;
        private final String description;

        public HostConfig(String host, int port, String description) {
            this.host = host;
            this.port = port;
            this.description = description;
        }

        public String getHost() { return host; }
        public int getPort() { return port; }
        public String getDescription() { return description; }
    }

    public static List<PortCheckResult> checkPorts(List<HostConfig> targets) {
        List<PortCheckResult> results = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(10);

        try {
            List<Future<PortCheckResult>> futures = new ArrayList<>();

            for (HostConfig target : targets) {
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

    private static PortCheckResult checkSinglePort(HostConfig target) {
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