import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class AnalyticsManager {

    public static String getAnalyticsJson(ArrayList<Task> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return "{" +
                   "\"mostProductiveCategory\":\"None\"," +
                   "\"avgFocusTime\":0," +
                   "\"completionRatio\":0," +
                   "\"peakHour\":\"None\"," +
                   "\"insights\":[\"No tasks available yet. Add some tasks to begin tracking!\"]," +
                   "\"categoryDistribution\":\"{}\"," +
                   "\"priorityDistribution\":\"{}\"" +
                   "}";
        }

        int totalTasks = tasks.size();
        int completedTasks = 0;
        int totalFocusSecs = 0;
        int tasksWithFocus = 0;
        
        Map<String, Integer> categoryCompletions = new HashMap<>();
        Map<String, Integer> categoryFocusTime = new HashMap<>();
        Map<Integer, Integer> hourFrequencies = new HashMap<>();
        Map<String, Integer> categoryCount = new HashMap<>();
        Map<String, Integer> categoryDoneCount = new HashMap<>();

        for (Task task : tasks) {
            String cat = task.toJson().contains("\"category\":\"\"") || task.toJson().contains("\"category\":\"General\"") ? "General" : task.toJson().replaceAll(".*\"category\":\"([^\"]*)\".*", "$1");
            if (cat.trim().isEmpty()) cat = "General";
            
            categoryCount.put(cat, categoryCount.getOrDefault(cat, 0) + 1);
            totalFocusSecs += task.getFocusTime();
            if (task.getFocusTime() > 0) {
                tasksWithFocus++;
            }

            if ("Done".equals(task.getStatus())) {
                completedTasks++;
                categoryDoneCount.put(cat, categoryDoneCount.getOrDefault(cat, 0) + 1);
                
                // Track completion hour
                String completedAt = task.getCompletedAt();
                if (completedAt != null && completedAt.contains("T")) {
                    try {
                        // Extract hour
                        String timePart = completedAt.split("T")[1];
                        int hour = Integer.parseInt(timePart.split(":")[0]);
                        hourFrequencies.put(hour, hourFrequencies.getOrDefault(hour, 0) + 1);
                    } catch (Exception e) {
                        // Ignore date format issues
                    }
                }
            }
        }

        // 1. Most productive category (by completed tasks or focus time)
        String mostProductiveCat = "General";
        int maxCompleted = -1;
        for (Map.Entry<String, Integer> entry : categoryDoneCount.entrySet()) {
            if (entry.getValue() > maxCompleted) {
                maxCompleted = entry.getValue();
                mostProductiveCat = entry.getKey();
            }
        }
        if (categoryDoneCount.isEmpty()) {
            mostProductiveCat = "None";
        }

        // 2. Average focus time per task (with focus) in minutes
        double avgFocusMins = 0;
        if (tasksWithFocus > 0) {
            avgFocusMins = (double) (totalFocusSecs / 60) / tasksWithFocus;
        }

        // 3. Completion ratio
        double completionRatio = (double) completedTasks / totalTasks;

        // 4. Peak productive hour
        int peakHourVal = -1;
        int maxHourFreq = 0;
        for (Map.Entry<Integer, Integer> entry : hourFrequencies.entrySet()) {
            if (entry.getValue() > maxHourFreq) {
                maxHourFreq = entry.getValue();
                peakHourVal = entry.getKey();
            }
        }
        String peakHourStr = "None";
        if (peakHourVal != -1) {
            int displayHour = peakHourVal % 12;
            if (displayHour == 0) displayHour = 12;
            String ampm = (peakHourVal >= 12) ? "PM" : "AM";
            peakHourStr = displayHour + " " + ampm;
        }

        // 5. Generate dynamic insights
        List<String> insights = new ArrayList<>();
        if (completedTasks == 0) {
            insights.add("Start completing tasks in the Focus Arena to unlock productivity insights!");
        } else {
            insights.add("Your task completion rate is " + Math.round(completionRatio * 100) + "%.");
            
            if (peakHourVal != -1) {
                int nextHour = (peakHourVal + 2) % 24;
                String nextAmpm = (nextHour >= 12) ? "PM" : "AM";
                int nextHourDisplay = nextHour % 12;
                if (nextHourDisplay == 0) nextHourDisplay = 12;
                insights.add("You focus best between " + peakHourStr + " and " + nextHourDisplay + " " + nextAmpm + ".");
            }
            
            if (!"None".equals(mostProductiveCat)) {
                insights.add("'" + mostProductiveCat + "' is your most active category with " + maxCompleted + " task completions.");
            }

            if (avgFocusMins > 0) {
                insights.add("You spend an average of " + String.format("%.1f", avgFocusMins) + " minutes focusing per task.");
            }
            
            // Comparison insight
            if (completionRatio > 0.75) {
                insights.add("Excellent! Your task clearance rate is in the top tier this week.");
            } else if (completionRatio < 0.3) {
                insights.add("Tip: Try breaking down high-priority tasks into smaller parts to improve completion rates.");
            }
        }

        // Build category distribution JSON string
        StringBuilder catDistBuilder = new StringBuilder("{");
        int index = 0;
        for (Map.Entry<String, Integer> entry : categoryCount.entrySet()) {
            catDistBuilder.append("\"").append(entry.getKey()).append("\":").append(entry.getValue());
            if (index < categoryCount.size() - 1) {
                catDistBuilder.append(",");
            }
            index++;
        }
        catDistBuilder.append("}");

        // Build insights list json
        StringBuilder insightsBuilder = new StringBuilder("[");
        for (int i = 0; i < insights.size(); i++) {
            insightsBuilder.append("\"").append(insights.get(i).replace("\"", "\\\"")).append("\"");
            if (i < insights.size() - 1) {
                insightsBuilder.append(",");
            }
        }
        insightsBuilder.append("]");

        return "{" +
               "\"mostProductiveCategory\":\"" + mostProductiveCat + "\"," +
               "\"avgFocusTime\":" + String.format(Locale.US, "%.2f", avgFocusMins) + "," +
               "\"completionRatio\":" + String.format(Locale.US, "%.2f", completionRatio) + "," +
               "\"peakHour\":\"" + peakHourStr + "\"," +
               "\"insights\":" + insightsBuilder.toString() + "," +
               "\"categoryDistribution\":" + catDistBuilder.toString() +
               "}";
    }
}
