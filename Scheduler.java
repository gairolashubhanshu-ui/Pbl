import java.util.ArrayList;
import java.util.PriorityQueue;

public class Scheduler {
    private ArrayList<Task> taskList;
    private PriorityQueue<Task> pQueue;
    private FileHandler fileH; 

    public Scheduler() {
        taskList = new ArrayList<>();
        pQueue = new PriorityQueue<>();
        fileH = new FileHandler();
        loadTasks();
    }

    public void addTask(Task t) {
        taskList.add(t);
        pQueue.add(t);
        saveTasks();
    }

    public String getAllTasksJson() {
        StringBuilder json = new StringBuilder("[");
        // Update all tasks overdues before showing
        for(Task t : taskList) t.checkOverdue();
        saveTasks(); // resave just in case statuses changed
        
        for (int i = 0; i < taskList.size(); i++) {
            json.append(taskList.get(i).toJson());
            if (i < taskList.size() - 1) json.append(",");
        }
        json.append("]");
        return json.toString();
    }
    
    public void markTaskDone(String taskName) {
        for(Task t : taskList) {
            if(t.getName().equals(taskName)) {
                t.toggleDone();
                break;
            }
        }
        saveTasks();
    }

    private void saveTasks() {
        fileH.saveData(taskList);
    }

    private void loadTasks() {
        taskList = fileH.loadData();
        if(taskList != null) {
            for(Task t : taskList) {
                t.checkOverdue();
                pQueue.add(t);
            }
        } else {
            taskList = new ArrayList<>(); 
        }
    }
}
