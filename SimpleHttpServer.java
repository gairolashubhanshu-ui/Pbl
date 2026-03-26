import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;

public class SimpleHttpServer {
    public static void main(String[] args) throws Exception {
        Scheduler sched = new Scheduler();
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        
        server.createContext("/getTasks", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String response = sched.getAllTasksJson();
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                exchange.sendResponseHeaders(200, response.length());
                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes());
                os.close();
            }
        });

        server.createContext("/addTask", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                if("OPTIONS".equals(ex.getRequestMethod())) {
                    ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                    ex.getResponseHeaders().add("Access-Control-Allow-Methods", "POST");
                    ex.sendResponseHeaders(204, -1);
                    return;
                }
                
                java.io.InputStream is = ex.getRequestBody();
                String body = new String(is.readAllBytes());
                // simple json parsing hack for students: 
                // e.g. {"name":"Hw","priority":1,"deadline":"2026-10-10","category":"Sch"}
                body = body.replace("{", "").replace("}", "").replace("\"", "");
                String[] parts = body.split(",");
                String n = "New Task", dStr = "", c = "";
                int p = 3;
                for(String part : parts) {
                    String[] kv = part.split(":");
                    if(kv.length >= 2) {
                        String k = kv[0].trim();
                        String v = kv[1].trim();
                        if(k.equals("name")) n = v;
                        else if(k.equals("priority")) p = Integer.parseInt(v);
                        else if(k.equals("deadline")) dStr = v;
                        else if(k.equals("category")) c = v;
                    }
                }
                
                java.time.LocalDate dDate = null;
                if(!dStr.isEmpty()) {
                    try { dDate = java.time.LocalDate.parse(dStr); } catch(Exception ignored){}
                }
                sched.addTask(new Task(n, p, dDate, c));
                
                String response = "Success";
                ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, response.length());
                OutputStream os = ex.getResponseBody();
                os.write(response.getBytes());
                os.close();
            }
        });

        server.createContext("/markDone", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                if("OPTIONS".equals(ex.getRequestMethod())) {
                    ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                    ex.getResponseHeaders().add("Access-Control-Allow-Methods", "POST");
                    ex.sendResponseHeaders(204, -1);
                    return;
                }
                java.io.InputStream is = ex.getRequestBody();
                String taskName = new String(is.readAllBytes()).trim();
                sched.markTaskDone(taskName);
                
                String response = "OK";
                ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, response.length());
                OutputStream os = ex.getResponseBody();
                os.write(response.getBytes());
                os.close();
            }
        });

        server.setExecutor(null); // default executor
        System.out.println("Server is starting on port 8080...");
        server.start();
    }
}
