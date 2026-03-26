import java.io.*;
import java.util.ArrayList;

public class FileHandler {
    private String fileName = "tasksData.txt"; // simple text or dat file

    public void saveData(ArrayList<Task> tasksData) {
        try {
            FileOutputStream fos = new FileOutputStream(fileName);
            // using ObjectOutputStream for easy storing
            ObjectOutputStream oos = new ObjectOutputStream(fos);
            oos.writeObject(tasksData);
            oos.close();
        } catch(Exception e) {
            System.out.println("Error saving file... " + e.getMessage());
        }
    }

    public ArrayList<Task> loadData() {
        try {
            FileInputStream fis = new FileInputStream(fileName);
            ObjectInputStream ois = new ObjectInputStream(fis);
            ArrayList<Task> list = (ArrayList<Task>) ois.readObject();
            ois.close();
            return list;
        } catch(Exception e) {
            // simple error print
            System.out.println("No previous tasks found or error loading");
            return null;
        }
    }
}
