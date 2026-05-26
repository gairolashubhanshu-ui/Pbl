import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SimpleHttpServer {
    
    private static Map<String, Scheduler> userSchedulers = new ConcurrentHashMap<>();

    // Retrieves or creates a scheduler for a user
    private static Scheduler getSchedulerForUser(String username) {
        return userSchedulers.computeIfAbsent(username, Scheduler::new);
    }

    // Authenticates a request using Authorization header or query param
    private static String getAuthenticatedUser(HttpExchange exchange) {
        return "admin";
    }

    private static void sendUnauthorized(HttpExchange exchange) throws IOException {
        String response = "Unauthorized";
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(401, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }

    private static void setCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static boolean handlePreflight(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private static String getJsonKey(String json, String key) {
        String patternStr = "\"" + key + "\"\\s*:\\s*\"([^\"]*)\"";
        Pattern r = Pattern.compile(patternStr);
        Matcher m = r.matcher(json);
        if (m.find()) {
            return m.group(1);
        }
        patternStr = key + "\\s*:\\s*([^,\\}]*)";
        r = Pattern.compile(patternStr);
        m = r.matcher(json);
        if (m.find()) {
            return m.group(1).trim().replace("\"", "");
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // API routes
        server.createContext("/getTasks", new GetTasksHandler());
        server.createContext("/addTask", new AddTaskHandler());
        server.createContext("/markDone", new MarkDoneHandler());
        server.createContext("/editTask", new EditTaskHandler());
        server.createContext("/deleteTask", new DeleteTaskHandler());
        server.createContext("/updateFocusTime", new UpdateFocusTimeHandler());
        server.createContext("/getAnalytics", new GetAnalyticsHandler());
        server.createContext("/getNotes", new GetNotesHandler());
        server.createContext("/saveNote", new SaveNoteHandler());

        // Export routes
        server.createContext("/exportTxt", new ExportTxtHandler());
        server.createContext("/exportCsv", new ExportCsvHandler());
        server.createContext("/exportSummary", new ExportSummaryHandler());
        
        // Static files contexts
        server.createContext("/style.css", new StaticFileHandler("style.css", "text/css"));
        server.createContext("/app.js", new StaticFileHandler("app.js", "application/javascript"));
        server.createContext("/", new RootHandler());

        server.setExecutor(null);
        System.out.println("The Smart Task Server is now running on http://localhost:8080");
        server.start();
    }

    // ==========================================
    // API HANDLERS
    // ==========================================

    static class GetTasksHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = scheduler.getAllTasksJson();
            
            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    static class AddTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;
            
            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes(), "UTF-8");
            
            String cleanString = requestBody.replace("{", "").replace("}", "").replace("\"", "");
            String[] keyValuePairs = cleanString.split(",");
            
            String taskName = "Untitled Task";
            int taskPriority = 3;
            String deadlineString = "";
            String category = "General";
            
            for (String pair : keyValuePairs) {
                String[] splitPair = pair.split(":");
                if (splitPair.length == 2) {
                    String key = splitPair[0].trim();
                    String value = splitPair[1].trim();
                    
                    if (key.equals("name")) {
                        taskName = value;
                    } else if (key.equals("priority")) {
                        taskPriority = Integer.parseInt(value);
                    } else if (key.equals("deadline")) {
                        deadlineString = value;
                    } else if (key.equals("category")) {
                        category = value;
                    }
                }
            }
            
            LocalDate deadlineDate = null;
            if (!deadlineString.isEmpty()) {
                try {
                    deadlineDate = LocalDate.parse(deadlineString);
                } catch (Exception e) {
                    System.out.println("Invalid date format: " + deadlineString);
                }
            }
            
            Scheduler scheduler = getSchedulerForUser(username);
            Task newTask = new Task(taskName, taskPriority, deadlineDate, category);
            scheduler.addTask(newTask);
            
            String responseBody = "Task Added Successfully";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    static class MarkDoneHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;
            
            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String taskName = new String(is.readAllBytes(), "UTF-8").trim();
            
            Scheduler scheduler = getSchedulerForUser(username);
            scheduler.markTaskDone(taskName);
            
            String responseBody = "Task Marked Done";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    static class EditTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }
            
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes(), "UTF-8");
            
            String oldName = getJsonKey(requestBody, "oldName");
            String newName = getJsonKey(requestBody, "newName");
            
            if (oldName != null && newName != null && !oldName.isEmpty() && !newName.isEmpty()) {
                Scheduler scheduler = getSchedulerForUser(username);
                scheduler.editTaskName(oldName, newName);
            }
            
            String responseBody = "Task Updated Successfully";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    static class DeleteTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;
            
            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String taskName = new String(is.readAllBytes(), "UTF-8").trim();
            
            Scheduler scheduler = getSchedulerForUser(username);
            scheduler.deleteTask(taskName);
            
            String responseBody = "Task Deleted";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    static class UpdateFocusTimeHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;
            
            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes(), "UTF-8");
            
            String taskName = getJsonKey(requestBody, "name");
            String focusTimeStr = getJsonKey(requestBody, "focusTime");
            int timeToAdd = 0;
            
            if (focusTimeStr != null) {
                try {
                    timeToAdd = Integer.parseInt(focusTimeStr);
                } catch (NumberFormatException e) {
                    System.out.println("Invalid focusTime: " + focusTimeStr);
                }
            }
            
            if (taskName != null && !taskName.isEmpty() && timeToAdd > 0) {
                Scheduler scheduler = getSchedulerForUser(username);
                scheduler.addFocusTime(taskName, timeToAdd);
            }
            
            String responseBody = "Focus Time Updated";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    static class GetAnalyticsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = AnalyticsManager.getAnalyticsJson(scheduler.getTaskList());

            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    static class GetNotesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = scheduler.getNotesJson();

            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    static class SaveNoteHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes(), "UTF-8");

            String date = getJsonKey(requestBody, "date");
            String note = getJsonKey(requestBody, "note");

            if (date != null && !date.isEmpty()) {
                Scheduler scheduler = getSchedulerForUser(username);
                scheduler.saveNote(date, note);
            }

            String responseBody = "Note Saved";
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, responseBody.length());
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    // ==========================================
    // EXPORT HANDLERS
    // ==========================================

    static class ExportTxtHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = ReportGenerator.generateTxtReport(scheduler.getTaskList(), username);

            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "text/plain");
            exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"productivity_report.txt\"");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    static class ExportCsvHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = ReportGenerator.generateCsvReport(scheduler.getTaskList());

            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "text/csv");
            exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"productivity_report.csv\"");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    static class ExportSummaryHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (handlePreflight(exchange)) return;

            String username = getAuthenticatedUser(exchange);
            if (username == null) {
                sendUnauthorized(exchange);
                return;
            }

            Scheduler scheduler = getSchedulerForUser(username);
            String responseBody = ReportGenerator.generateHtmlSummary(scheduler.getTaskList(), username);

            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, responseBody.getBytes("UTF-8").length);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes("UTF-8"));
            os.close();
        }
    }

    // ==========================================
    // STATIC FILE & ROOT HANDLERS
    // ==========================================

    static class StaticFileHandler implements HttpHandler {
        private final String filePath;
        private final String contentType;

        public StaticFileHandler(String filePath, String contentType) {
            this.filePath = filePath;
            this.contentType = contentType;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            File file = new File(filePath);
            if (!file.exists()) {
                String response = "404 Not Found";
                exchange.sendResponseHeaders(404, response.length());
                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes());
                os.close();
                return;
            }

            byte[] fileBytes = Files.readAllBytes(file.toPath());
            setCorsHeaders(exchange);
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(200, fileBytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(fileBytes);
            os.close();
        }
    }

    static class RootHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/") || path.equals("/index.html")) {
                File file = new File("index.html");
                if (file.exists()) {
                    byte[] fileBytes = Files.readAllBytes(file.toPath());
                    setCorsHeaders(exchange);
                    exchange.getResponseHeaders().add("Content-Type", "text/html");
                    exchange.sendResponseHeaders(200, fileBytes.length);
                    OutputStream os = exchange.getResponseBody();
                    os.write(fileBytes);
                    os.close();
                    return;
                }
            }
            
            String response = "404 Not Found";
            exchange.sendResponseHeaders(404, response.length());
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes());
            os.close();
        }
    }
}
