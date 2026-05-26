import java.io.*;
import java.util.*;
import java.util.PriorityQueue;

public class Scheduler {
    private ArrayList<Task> taskList;
    private PriorityQueue<Task> priorityQueue;
    private FileHandler fileHandler; 

    private String username;
    private HashMap<String, String> calendarNotes;

    // Constructor initializes everything and loads previous data
    public Scheduler() {
        this.username = "default";
        taskList = new ArrayList<>();
        priorityQueue = new PriorityQueue<>();
        fileHandler = new FileHandler();
        calendarNotes = new HashMap<>();
        
        loadTasks();
        loadNotes();
    }

    public Scheduler(String username) {
        this.username = username;
        taskList = new ArrayList<>();
        priorityQueue = new PriorityQueue<>();
        fileHandler = new FileHandler("tasksData_" + username + ".txt");
        calendarNotes = new HashMap<>();
        
        loadTasks();
        loadNotes();
    }

    public ArrayList<Task> getTaskList() {
        return taskList;
    }

    // Add a new task to our lists and save it
    public void addTask(Task newTask) {
        taskList.add(newTask);
        priorityQueue.add(newTask);
        saveTasks();
    }

    // Returns a JSON representation of all tasks for the frontend (sorted by PriorityQueue)
    public String getAllTasksJson() {
        // Before returning, update to check if any task is overdue today
        for (Task task : taskList) {
            task.checkOverdue();
        }
        
        // Rebuild queue to ensure it reflects current state and is sorted correctly
        rebuildQueue();
        
        // Save tasks in case any statuses changed to overdue just now
        saveTasks();
        
        // Create a copy of priorityQueue to poll from so we don't empty the main one
        PriorityQueue<Task> tempQueue = new PriorityQueue<>(priorityQueue);
        StringBuilder jsonBuilder = new StringBuilder("[");
        
        while (!tempQueue.isEmpty()) {
            Task task = tempQueue.poll();
            jsonBuilder.append(task.toJson());
            
            // Add a comma if it's not the last task
            if (!tempQueue.isEmpty()) {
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
        rebuildQueue();
        // Save the updated list once done
        saveTasks();
    }

    // Edits the name of a task
    public void editTaskName(String oldName, String newName) {
        for (Task task : taskList) {
            if (task.getName().equals(oldName)) {
                task.setName(newName);
                break;
            }
        }
        rebuildQueue();
        saveTasks();
    }

    // Adds focus time to a task by name
    public void addFocusTime(String taskName, int seconds) {
        for (Task task : taskList) {
            if (task.getName().equals(taskName)) {
                task.addFocusTime(seconds);
                break;
            }
        }
        rebuildQueue();
        saveTasks();
    }

    // Deletes a task by name
    public void deleteTask(String taskName) {
        taskList.removeIf(task -> task.getName().equals(taskName));
        rebuildQueue();
        saveTasks();
    }

    // Rebuilds the PriorityQueue to stay in sync with the taskList
    private void rebuildQueue() {
        priorityQueue.clear();
        for (Task task : taskList) {
            priorityQueue.add(task);
        }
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

    // Load calendar notes at setup
    @SuppressWarnings("unchecked")
    private void loadNotes() {
        File file = new File("calendarNotes_" + username + ".txt");
        if (file.exists()) {
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
                calendarNotes = (HashMap<String, String>) ois.readObject();
            } catch (Exception e) {
                System.out.println("Error loading calendar notes: " + e.getMessage());
                calendarNotes = new HashMap<>();
            }
        } else {
            calendarNotes = new HashMap<>();
        }
    }

    // Save calendar note
    public void saveNote(String date, String note) {
        if (note == null || note.trim().isEmpty()) {
            calendarNotes.remove(date);
        } else {
            calendarNotes.put(date, note);
        }
        File file = new File("calendarNotes_" + username + ".txt");
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(calendarNotes);
        } catch (Exception e) {
            System.out.println("Error saving calendar notes: " + e.getMessage());
        }
    }

    // Convert notes map to JSON
    public String getNotesJson() {
        StringBuilder sb = new StringBuilder("{");
        int i = 0;
        for (Map.Entry<String, String> entry : calendarNotes.entrySet()) {
            sb.append("\"").append(entry.getKey()).append("\":\"")
              .append(entry.getValue().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")).append("\"");
            if (i < calendarNotes.size() - 1) {
                sb.append(",");
            }
            i++;
        }
        sb.append("}");
        return sb.toString();
    }
}
