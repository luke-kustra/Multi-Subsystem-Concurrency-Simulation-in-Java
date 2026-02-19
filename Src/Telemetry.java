import java.io.*;
import java.util.*;

/**
 * Telemetry system for logging JSON events to a file for visualization.
 * Maintains a running event log and timestamps for replay.
 */
public class Telemetry {
    private static final Object LOCK = new Object();
    private final String filePath;
    private final BufferedWriter writer;
    private volatile long startTime;
    private volatile int eventCount;

    public Telemetry(String outputPath) throws IOException {
        this.filePath = outputPath;
        // Create parent directories if they don't exist (e.g. logs/)
        File file = new File(outputPath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        this.writer = new BufferedWriter(new FileWriter(outputPath, false));
        this.startTime = System.currentTimeMillis();
        this.eventCount = 0;
    }

    /**
     * Emit a JSON event with automatic timestamp
     */
    public void emit(String eventType, Object data) {
        emit(eventType, null, data);
    }

    /**
     * Emit a JSON event with philosopher/court ID
     */
    public void emit(String eventType, Integer id, Object data) {
        synchronized (LOCK) {
            try {
                long elapsed = System.currentTimeMillis() - startTime;
                Map<String, Object> event = new LinkedHashMap<>();
                event.put("delay", elapsed);
                event.put("eventType", eventType);

                if (id != null) {
                    if (eventType.contains("MATCH") || eventType.contains("SCORE")) {
                        event.put("courtId", id);
                    } else {
                        event.put("philosopherId", id);
                    }
                }

                event.put("data", data);

                String json = mapToJson(event);
                writer.write(json);
                writer.newLine();
                writer.flush();
                eventCount++;
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Simple map to JSON converter
     */
    private String mapToJson(Map<String, Object> map) {
        StringBuilder json = new StringBuilder("{");
        List<String> entries = new ArrayList<>();

        for (Map.Entry<String, Object> entry : map.entrySet()) {
            entries.add(jsonEntry(entry.getKey(), entry.getValue()));
        }

        json.append(String.join(", ", entries));
        json.append("}");
        return json.toString();
    }

    private String jsonEntry(String key, Object value) {
        if (value == null) {
            return "\"" + key + "\": null";
        } else if (value instanceof String) {
            return "\"" + key + "\": \"" + escapeJson((String) value) + "\"";
        } else if (value instanceof Integer || value instanceof Long) {
            return "\"" + key + "\": " + value;
        } else if (value instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> mapValue = (Map<String, Object>) value;
            return "\"" + key + "\": " + mapToJson(mapValue);
        } else if (value instanceof List) {
            return "\"" + key + "\": " + listToJson((List<?>) value);
        } else {
            return "\"" + key + "\": " + value;
        }
    }

    @SuppressWarnings("unchecked")
    private String listToJson(List<?> list) {
        StringBuilder json = new StringBuilder("[");
        List<String> items = new ArrayList<>();

        for (Object item : list) {
            if (item instanceof Map) {
                Map<String, Object> mapItem = (Map<String, Object>) item;
                items.add(mapToJson(mapItem));
            } else if (item instanceof String) {
                items.add("\"" + escapeJson((String) item) + "\"");
            } else {
                items.add(item.toString());
            }
        }

        json.append(String.join(", ", items));
        json.append("]");
        return json.toString();
    }

    private String escapeJson(String str) {
        return str.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public void close() {
        synchronized (LOCK) {
            try {
                writer.close();
                System.out.println("Telemetry logged " + eventCount + " events to " + filePath);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public int getEventCount() {
        return eventCount;
    }
}
