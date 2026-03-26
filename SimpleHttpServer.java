import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.LocalDate;

public class SimpleHttpServer {
    
    // We create a single scheduler instance to manage tasks
    private static Scheduler scheduler = new Scheduler();

    public static void main(String[] args) throws Exception {
        // Create an HTTP server that listens on port 8080
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        
        // Define the routes (URL endpoints) our frontend will use
        server.createContext("/getTasks", new GetTasksHandler());
        server.createContext("/addTask", new AddTaskHandler());
        server.createContext("/markDone", new MarkDoneHandler());

        server.setExecutor(null); // Use the default executor
        System.out.println("The Simple Task Server is now running on http://localhost:8080");
        server.start();
    }

    // Handler for getting all tasks as JSON
    static class GetTasksHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Get the JSON string from our scheduler
            String responseBody = scheduler.getAllTasksJson();
            
            // Add CORS headers so the frontend can access it
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(200, responseBody.length());
            
            // Write the response
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    // Handler for adding a new task
    static class AddTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Handle preflight requests for CORS
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST");
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            
            // Read the HTTP request body
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes());
            
            // Since we are not using external libraries, we will parse the JSON manually.
            // First, remove the curly braces and quotes.
            String cleanString = requestBody.replace("{", "").replace("}", "").replace("\"", "");
            
            // Now we have something like: name:Homework,priority:1,deadline:2026-10-10,category:School
            String[] keyValuePairs = cleanString.split(",");
            
            String taskName = "Untitled Task";
            int taskPriority = 3;
            String deadlineString = "";
            String category = "General";
            
            // Go through each key-value pair and extract the data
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
            
            // Convert deadline string to a LocalDate object
            LocalDate deadlineDate = null;
            if (!deadlineString.isEmpty()) {
                try {
                    deadlineDate = LocalDate.parse(deadlineString);
                } catch (Exception e) {
                    System.out.println("Invalid date format received.");
                }
            }
            
            // Create the new task and add it to our scheduler
            Task newTask = new Task(taskName, taskPriority, deadlineDate, category);
            scheduler.addTask(newTask);
            
            // Send success response back to the frontend
            String responseBody = "Task Added Successfully";
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(200, responseBody.length());
            
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }

    // Handler for marking a task as done
    static class MarkDoneHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Handle preflight requests for CORS
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST");
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            
            // Read the task name from the request body
            InputStream is = exchange.getRequestBody();
            String taskName = new String(is.readAllBytes()).trim();
            
            // Mark it as done in our scheduler
            scheduler.markTaskDone(taskName);
            
            // Send okay response
            String responseBody = "Task Marked Done";
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(200, responseBody.length());
            
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes());
            os.close();
        }
    }
}
