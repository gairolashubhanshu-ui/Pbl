import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;

public class FileHandler {
    // The name of the file where we save our tasks
    private String fileName = "tasksData.txt";

    public FileHandler() {
    }

    public FileHandler(String fileName) {
        this.fileName = fileName;
    }

    // This method saves the task list to a file
    public void saveData(ArrayList<Task> tasksData) {
        try {
            FileOutputStream fos = new FileOutputStream(fileName);
            // We use ObjectOutputStream because our Task class implements Serializable
            ObjectOutputStream oos = new ObjectOutputStream(fos);
            oos.writeObject(tasksData);
            oos.close();
        } catch (Exception e) {
            System.out.println("There was an error saving tasks to the file.");
            e.printStackTrace();
        }
    }

    // This method loads the task list from the file
    @SuppressWarnings("unchecked")
    public ArrayList<Task> loadData() {
        try {
            FileInputStream fis = new FileInputStream(fileName);
            ObjectInputStream ois = new ObjectInputStream(fis);
            
            // Cast the read object back directly into an ArrayList of Tasks
            ArrayList<Task> loadedTasks = (ArrayList<Task>) ois.readObject();
            ois.close();
            
            return loadedTasks;
        } catch (Exception e) {
            // First time running, file won't exist yet
            System.out.println("Could not load tasks. File might be missing or empty (normal on first run).");
            return null;
        }
    }
}
