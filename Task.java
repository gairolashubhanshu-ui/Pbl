import java.io.Serializable;
import java.time.LocalDate;

public class Task implements Serializable, Comparable<Task> {
    private static final long serialVersionUID = 1L;

    private String name;
    private int priority; // 1 = High, 2 = Medium, 3 = Low
    private LocalDate deadline;
    private String category;
    private String status; // Can be: "Pending", "Done", "Overdue"
    private int focusTime; // Total time spent in seconds
    private String completedAt; // ISO format string when completed, null otherwise

    public Task(String name, int priority, LocalDate deadline, String category) {
        this.name = name;
        this.priority = priority;
        this.deadline = deadline;
        this.category = category;
        this.status = "Pending"; // All new tasks start as pending
        this.focusTime = 0;
        this.completedAt = null;
    }

    public String getName() { 
        return name; 
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getStatus() { 
        return status; 
    }
    
    public void setStatus(String status) { 
        this.status = status; 
    }

    public String getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(String completedAt) {
        this.completedAt = completedAt;
    }
    
    // Toggle between done and pending
    public void toggleDone() {
        if (this.status.equals("Done")) {
            this.status = "Pending";
            this.completedAt = null;
            this.checkOverdue();
        } else {
            this.status = "Done";
            this.completedAt = java.time.LocalDateTime.now().toString();
        }
    }

    // Check if the task has passed its deadline and update status
    public void checkOverdue() {
        if (!status.equals("Done") && deadline != null && LocalDate.now().isAfter(deadline)) {
            status = "Overdue";
        }
    }

    public int getFocusTime() {
        return focusTime;
    }

    public void setFocusTime(int focusTime) {
        this.focusTime = focusTime;
    }

    public void addFocusTime(int seconds) {
        this.focusTime += seconds;
    }

    // Simple manual JSON conversion
    public String toJson() {
        String deadlineString = (deadline != null) ? deadline.toString() : "";
        String completedStr = (completedAt != null) ? completedAt : "";
        return "{" +
               "\"name\":\"" + name + "\"," +
               "\"priority\":" + priority + "," +
               "\"deadline\":\"" + deadlineString + "\"," +
               "\"category\":\"" + category + "\"," +
               "\"status\":\"" + status + "\"," +
               "\"focusTime\":" + focusTime + "," +
               "\"completedAt\":\"" + completedStr + "\"" +
               "}";
    }

    @Override
    public int compareTo(Task otherTask) {
        // High priority first (lower number means higher priority)
        if (this.priority != otherTask.priority) {
            return Integer.compare(this.priority, otherTask.priority);
        }
        
        // Handle cases where deadlines might be null
        if (this.deadline == null && otherTask.deadline == null) return 0;
        if (this.deadline == null) return 1;
        if (otherTask.deadline == null) return -1;
        
        // If same priority, earlier deadline comes first
        return this.deadline.compareTo(otherTask.deadline);
    }
}
