import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Locale;

public class ReportGenerator {

    // A. TXT REPORT
    public static String generateTxtReport(ArrayList<Task> tasks, String username) {
        StringBuilder sb = new StringBuilder();
        sb.append("===================================================\n");
        sb.append("         PRODUCTIVITY REPORT - " + username.toUpperCase() + "\n");
        sb.append("         Generated: " + LocalDate.now() + "\n");
        sb.append("===================================================\n\n");

        int total = tasks.size();
        int pending = 0;
        int completed = 0;
        int overdue = 0;
        int totalFocusSecs = 0;

        for (Task t : tasks) {
            totalFocusSecs += t.getFocusTime();
            if ("Done".equals(t.getStatus())) {
                completed++;
            } else if ("Overdue".equals(t.getStatus())) {
                overdue++;
            } else {
                pending++;
            }
        }

        int focusHours = totalFocusSecs / 3600;
        int focusMins = (totalFocusSecs % 3600) / 60;
        int focusSecs = totalFocusSecs % 60;

        sb.append("SUMMARY STATS:\n");
        sb.append("--------------\n");
        sb.append("Total Tasks:        ").append(total).append("\n");
        sb.append("Completed Tasks:    ").append(completed).append("\n");
        sb.append("Pending Tasks:      ").append(pending).append("\n");
        sb.append("Overdue Tasks:      ").append(overdue).append("\n");
        sb.append("Completion Rate:    ").append(total > 0 ? (completed * 100 / total) : 0).append("%\n");
        sb.append("Total Focus Time:   ").append(focusHours).append("h ").append(focusMins).append("m ").append(focusSecs).append("s\n\n");

        sb.append("TASK DETAILS:\n");
        sb.append("-------------\n");
        sb.append(String.format("%-25s | %-8s | %-12s | %-12s | %-10s | %-10s\n", "Task Name", "Priority", "Deadline", "Category", "Status", "Focus Time"));
        sb.append("-".repeat(88)).append("\n");

        for (Task t : tasks) {
            String pri = t.toJson().contains("\"priority\":1") ? "High" : (t.toJson().contains("\"priority\":2") ? "Medium" : "Low");
            String deadline = t.toJson().replaceAll(".*\"deadline\":\"([^\"]*)\".*", "$1");
            if (deadline.isEmpty()) deadline = "—";
            String cat = t.toJson().replaceAll(".*\"category\":\"([^\"]*)\".*", "$1");
            if (cat.isEmpty()) cat = "General";
            
            int tm = t.getFocusTime();
            String fTime = String.format("%dm %ds", tm / 60, tm % 60);

            sb.append(String.format("%-25.25s | %-8s | %-12s | %-12s | %-10s | %-10s\n", 
                t.getName(), pri, deadline, cat, t.getStatus(), fTime));
        }

        sb.append("\n===================================================\n");
        sb.append("End of Report\n");
        return sb.toString();
    }

    // B. CSV EXPORT
    public static String generateCsvReport(ArrayList<Task> tasks) {
        StringBuilder sb = new StringBuilder();
        sb.append("Name,Priority,Deadline,Category,Status,FocusTimeSeconds\n");

        for (Task t : tasks) {
            String pri = t.toJson().contains("\"priority\":1") ? "High" : (t.toJson().contains("\"priority\":2") ? "Medium" : "Low");
            String deadline = t.toJson().replaceAll(".*\"deadline\":\"([^\"]*)\".*", "$1");
            String cat = t.toJson().replaceAll(".*\"category\":\"([^\"]*)\".*", "$1");
            if (cat.isEmpty()) cat = "General";

            // Escape quotes inside task names for CSV safety
            String safeName = t.getName().replace("\"", "\"\"");
            if (safeName.contains(",") || safeName.contains("\n")) {
                safeName = "\"" + safeName + "\"";
            }
            
            String safeCat = cat.replace("\"", "\"\"");
            if (safeCat.contains(",") || safeCat.contains("\n")) {
                safeCat = "\"" + safeCat + "\"";
            }

            sb.append(safeName).append(",")
              .append(pri).append(",")
              .append(deadline).append(",")
              .append(safeCat).append(",")
              .append(t.getStatus()).append(",")
              .append(t.getFocusTime()).append("\n");
        }
        return sb.toString();
    }

    // C. PRINTABLE SUMMARY (HTML)
    public static String generateHtmlSummary(ArrayList<Task> tasks, String username) {
        int total = tasks.size();
        int pending = 0;
        int completed = 0;
        int totalFocusSecs = 0;

        for (Task t : tasks) {
            totalFocusSecs += t.getFocusTime();
            if ("Done".equals(t.getStatus())) {
                completed++;
            } else {
                pending++;
            }
        }

        double focusHours = (double) totalFocusSecs / 3600;
        int compPct = total > 0 ? (completed * 100 / total) : 0;

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n")
          .append("<html lang=\"en\">\n")
          .append("<head>\n")
          .append("    <meta charset=\"UTF-8\">\n")
          .append("    <title>Productivity Summary - ").append(username).append("</title>\n")
          .append("    <link href=\"https://fonts.googleapis.com/css2?family=Outfit:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">\n")
          .append("    <style>\n")
          .append("        body { font-family: 'Outfit', sans-serif; background-color: #f4f6f9; color: #333; margin: 0; padding: 40px; }\n")
          .append("        .container { max-width: 800px; margin: 0 auto; background: white; padding: 40px; border-radius: 12px; box-shadow: 0 4px 15px rgba(0,0,0,0.05); }\n")
          .append("        h1 { font-size: 28px; margin-top: 0; color: #1a1b24; border-bottom: 2px solid #3b82f6; padding-bottom: 10px; }\n")
          .append("        .meta { color: #666; font-size: 14px; margin-bottom: 30px; display: flex; justify-content: space-between; }\n")
          .append("        .stats-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; margin-bottom: 35px; }\n")
          .append("        .stat-card { background: #f8fafc; border: 1px solid #e2e8f0; padding: 20px; border-radius: 8px; text-align: center; }\n")
          .append("        .stat-num { font-size: 36px; font-weight: 700; color: #3b82f6; margin-bottom: 5px; }\n")
          .append("        .stat-lbl { font-size: 12px; text-transform: uppercase; color: #64748b; font-weight: 600; letter-spacing: 0.5px; }\n")
          .append("        .table-title { font-size: 18px; font-weight: 600; margin-bottom: 15px; color: #1a1b24; }\n")
          .append("        table { width: 100%; border-collapse: collapse; margin-bottom: 30px; }\n")
          .append("        th, td { text-align: left; padding: 12px 15px; border-bottom: 1px solid #e2e8f0; }\n")
          .append("        th { background-color: #f1f5f9; color: #475569; font-weight: 600; }\n")
          .append("        .badge { padding: 4px 8px; border-radius: 12px; font-size: 11px; font-weight: 600; text-transform: uppercase; }\n")
          .append("        .pri-High { background: #fee2e2; color: #ef4444; }\n")
          .append("        .pri-Medium { background: #fef3c7; color: #d97706; }\n")
          .append("        .pri-Low { background: #dcfce7; color: #16a34a; }\n")
          .append("        .status-Done { background: #e0f2fe; color: #0284c7; }\n")
          .append("        .status-Pending { background: #f1f5f9; color: #475569; }\n")
          .append("        .status-Overdue { background: #fee2e2; color: #ef4444; }\n")
          .append("        .actions { display: flex; gap: 15px; margin-top: 20px; }\n")
          .append("        .btn { padding: 10px 20px; border-radius: 6px; font-weight: 600; cursor: pointer; text-decoration: none; border: none; font-size: 14px; transition: all 0.2s; }\n")
          .append("        .btn-print { background: #3b82f6; color: white; }\n")
          .append("        .btn-print:hover { background: #2563eb; }\n")
          .append("        @media print {\n")
          .append("            body { background-color: white; padding: 0; }\n")
          .append("            .container { box-shadow: none; padding: 0; }\n")
          .append("            .actions { display: none; }\n")
          .append("        }\n")
          .append("    </style>\n")
          .append("</head>\n")
          .append("<body>\n")
          .append("    <div class=\"container\">\n")
          .append("        <h1>Productivity Summary Report</h1>\n")
          .append("        <div class=\"meta\">\n")
          .append("            <span>User: <strong>").append(username).append("</strong></span>\n")
          .append("            <span>Report Date: <strong>").append(LocalDate.now()).append("</strong></span>\n")
          .append("        </div>\n")
          .append("        <div class=\"stats-grid\">\n")
          .append("            <div class=\"stat-card\">\n")
          .append("                <div class=\"stat-num\">").append(compPct).append("%</div>\n")
          .append("                <div class=\"stat-lbl\">Completion Ratio</div>\n")
          .append("            </div>\n")
          .append("            <div class=\"stat-card\">\n")
          .append("                <div class=\"stat-num\">").append(completed).append("/").append(total).append("</div>\n")
          .append("                <div class=\"stat-lbl\">Tasks Cleared</div>\n")
          .append("            </div>\n")
          .append("            <div class=\"stat-card\">\n")
          .append("                <div class=\"stat-num\">").append(String.format(Locale.US, "%.1f", focusHours)).append("h</div>\n")
          .append("                <div class=\"stat-lbl\">Focus Hours</div>\n")
          .append("            </div>\n")
          .append("        </div>\n")
          .append("        <div class=\"table-title\">All Tasks Snapshot</div>\n")
          .append("        <table>\n")
          .append("            <thead>\n")
          .append("                <tr>\n")
          .append("                    <th>Task Name</th>\n")
          .append("                    <th>Priority</th>\n")
          .append("                    <th>Deadline</th>\n")
          .append("                    <th>Category</th>\n")
          .append("                    <th>Status</th>\n")
          .append("                    <th>Focus Spent</th>\n")
          .append("                </tr>\n")
          .append("            </thead>\n")
          .append("            <tbody>\n");

        for (Task t : tasks) {
            String pri = t.toJson().contains("\"priority\":1") ? "High" : (t.toJson().contains("\"priority\":2") ? "Medium" : "Low");
            String deadline = t.toJson().replaceAll(".*\"deadline\":\"([^\"]*)\".*", "$1");
            if (deadline.isEmpty()) deadline = "—";
            String cat = t.toJson().replaceAll(".*\"category\":\"([^\"]*)\".*", "$1");
            if (cat.isEmpty()) cat = "General";

            int seconds = t.getFocusTime();
            String timeStr = String.format("%dm %ds", seconds / 60, seconds % 60);

            sb.append("                <tr>\n")
              .append("                    <td>").append(t.getName()).append("</td>\n")
              .append("                    <td><span class=\"badge pri-").append(pri).append("\">").append(pri).append("</span></td>\n")
              .append("                    <td>").append(deadline).append("</td>\n")
              .append("                    <td>").append(cat).append("</td>\n")
              .append("                    <td><span class=\"badge status-").append(t.getStatus()).append("\">").append(t.getStatus()).append("</span></td>\n")
              .append("                    <td>").append(timeStr).append("</td>\n")
              .append("                </tr>\n");
        }

        sb.append("            </tbody>\n")
          .append("        </table>\n")
          .append("        <div class=\"actions\">\n")
          .append("            <button class=\"btn btn-print\" onclick=\"window.print()\">Print Report / Save as PDF</button>\n")
          .append("        </div>\n")
          .append("    </div>\n")
          .append("</body>\n")
          .append("</html>\n");

        return sb.toString();
    }
}
