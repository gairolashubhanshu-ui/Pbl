import java.io.Serializable;
import java.time.LocalDate;

public class Task implements Serializable, Comparable<Task> {
    private String name;
    private int priority; // 1 = High, 2 = Medium, 3 = Low
    private LocalDate deadline;
    private String category;
    private String status; // "Pending", "Done", "Overdue"

    public Task(String n, int p, LocalDate d, String c) {
        this.name = n;
        this.priority = p;
        this.deadline = d;
        this.category = c;
        this.status = "Pending"; // default status
    }

    public String getName() { return name; }
    public String getStatus() { return status; }
    public void setStatus(String s) { this.status = s; }
    
    public void toggleDone() {
        if (this.status.equals("Done")) {
            this.status = "Pending";
            this.checkOverdue();
        } else {
            this.status = "Done";
        }
    }

    public void checkOverdue() {
        if (!status.equals("Done") && deadline != null && LocalDate.now().isAfter(deadline)) {
            status = "Overdue";
        }
    }

    public String toJson() {
        String dStr = (deadline != null) ? deadline.toString() : "";
        return "{" +
               "\"name\":\"" + name + "\"," +
               "\"priority\":" + priority + "," +
               "\"deadline\":\"" + dStr + "\"," +
               "\"category\":\"" + category + "\"," +
               "\"status\":\"" + status + "\"" +
               "}";
    }

    @Override
    public int compareTo(Task t) {
        // High priority first
        if (this.priority != t.priority) {
            return Integer.compare(this.priority, t.priority);
        }
        if(this.deadline == null && t.deadline == null) return 0;
        if(this.deadline == null) return 1;
        if(t.deadline == null) return -1;
        // if same priority, earlier deadline first
        return this.deadline.compareTo(t.deadline);
    }
}
