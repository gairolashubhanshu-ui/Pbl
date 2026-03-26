import java.util.ArrayList;
import java.util.PriorityQueue;

public class Scheduler {
    private ArrayList<Task> taskList;
    private PriorityQueue<Task> priorityQueue;
    private FileHandler fileHandler; 

    // Constructor initializes everything and loads previous data
    public Scheduler() {
        taskList = new ArrayList<>();
        priorityQueue = new PriorityQueue<>();
        fileHandler = new FileHandler();
        
        loadTasks();
    }

    // Add a new task to our lists and save it
    public void addTask(Task newTask) {
        taskList.add(newTask);
        priorityQueue.add(newTask);
        saveTasks();
    }

    // Returns a JSON representation of all tasks for the frontend
    public String getAllTasksJson() {
        StringBuilder jsonBuilder = new StringBuilder("[");
        
        // Before returning, update to check if any task is overdue today
        for (Task task : taskList) {
            task.checkOverdue();
        }
        
        // Save tasks in case any statuses changed to overdue just now
        saveTasks();
        
        // Build JSON manually
        for (int i = 0; i < taskList.size(); i++) {
            jsonBuilder.append(taskList.get(i).toJson());
            
            // Add a comma if it's not the last task
            if (i < taskList.size() - 1) {
                jsonBuilder.append(",");
            }
        }
        
        jsonBuilder.append("]");
        return jsonBuilder.toString();
    }
    
    // Finds a task by name and toggles its done status
    public void markTaskDone(String taskName) {
        for (Task task : taskList) {
            if (task.getName().equals(taskName)) {
                task.toggleDone();
                break; // We found the task, so stop searching
            }
        }
        
        // Save the updated list once done
        saveTasks();
    }

    // Helper method to save the data easily
    private void saveTasks() {
        fileHandler.saveData(taskList);
    }

    // Load tasks at setup
    private void loadTasks() {
        ArrayList<Task> loadedTasks = fileHandler.loadData();
        
        if (loadedTasks != null) {
            taskList = loadedTasks;
            
            // Check overdue and add them to priority queue as well
            for (Task task : taskList) {
                task.checkOverdue();
                priorityQueue.add(task);
            }
        } else {
            // Start fresh if no file is found
            taskList = new ArrayList<>(); 
        }
    }
}
