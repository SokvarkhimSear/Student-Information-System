package com.sis;

import java.util.*;
import org.springframework.stereotype.Service;

/**
 * SERVICE - the SIS rules. Data lives in your arrays (App, FacultyPortal,
 * DegreeAuditTuition). FileStorage loads them at startup and saves after changes.
 */
@Service
public class SisService {
    private final Map<String, String> sessions = new HashMap<>(); // token -> user id

    public SisService() {
        FileStorage.loadAll(); // read the CSV files into the arrays
    }

    // ---------- login / session ----------
    public Map<String, Object> login(String user, String pass) {
        String id = null;
        String role = null;
        if (user.equals(App.facultyUser) && pass.equals(App.facultyPass)) {
            id = App.facultyUser;
            role = "FACULTY";
        } else {
            int i = App.findStudentIndex(user);
            if (i != -1 && pass.equals(App.studentPasses[i])) {
                id = App.studentIDs[i];
                role = "STUDENT";
            }
        }
        if (id == null) {
            throw new IllegalArgumentException("Invalid credentials");
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, id);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("token", token);
        r.put("role", role);
        r.put("id", id);
        return r;
    }

    public void logout(String token) {
        sessions.remove(token);
    }

    private String who(String token) {
        String id = sessions.get(token);
        if (id == null) {
            throw new IllegalArgumentException("Please log in first");
        }
        return id;
    }

    private int studentOf(String token) {
        int s = App.findStudentIndex(who(token));
        if (s == -1) {
            throw new IllegalArgumentException("Students only");
        }
        return s;
    }

    private void requireFaculty(String token) {
        if (!who(token).equals(App.facultyUser)) {
            throw new IllegalArgumentException("Faculty only");
        }
    }

    private int pickStudent(String id) {
        int s = App.findStudentIndex(id);
        if (s == -1) {
            throw new IllegalArgumentException("Student not found");
        }
        return s;
    }

    private void checkRange(double v, String label) {
        if (v < 0 || v > 100) {
            throw new IllegalArgumentException(label + " must be from 0 to 100");
        }
    }

    // ---------- tuition helpers ----------
    private double discountRate(double gpa) {
        if (gpa >= 3.5) return 0.2;
        else if (gpa >= 3.0) return 0.1;
        else return 0.0;
    }

    private double amountDue(int s) {
        double tuition = FacultyPortal.COURSES * DegreeAuditTuition.COST_PER_COURSE;
        double gpa = FacultyPortal.calculateGpa(s);
        return tuition - tuition * discountRate(gpa) - DegreeAuditTuition.paid[s];
    }

    // ---------- report used by BOTH student and faculty ----------
    public Map<String, Object> summary(int s) {
        String major = App.studentMajors[s];
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", App.studentIDs[s]);
        m.put("name", FacultyPortal.names[s]);
        m.put("major", major);
        m.put("hasData", FacultyPortal.hasData[s]);
        m.put("announcement", FacultyPortal.announcement);
        if (!FacultyPortal.hasData[s]) {
            return m;
        }

        List<Map<String, Object>> courses = new ArrayList<>();
        for (int i = 0; i < FacultyPortal.COURSES; i++) {
            double g = FacultyPortal.grades[s * FacultyPortal.COURSES + i];
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", StudentAcademicView.getCourseName(major, i + 1));
            c.put("grade", g);
            c.put("status", g >= StudentAcademicView.PASS_MARK ? "PASS" : "FAIL");
            courses.add(c);
        }
        double gpa = FacultyPortal.calculateGpa(s);
        m.put("courses", courses);
        m.put("gpa", gpa);
        m.put("attendance", FacultyPortal.attendance[s]);
        m.put("lowAttendance", FacultyPortal.attendance[s] < StudentAcademicView.ATTENDANCE_WARNING);

        int required = DegreeAuditTuition.getRequiredCredits(major);
        int completed = DegreeAuditTuition.countPassedCredits(s);
        int remaining = Math.max(0, required - completed);
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("required", required);
        audit.put("completed", completed);
        audit.put("remaining", remaining);
        audit.put("percent", completed * 100.0 / required);
        audit.put("eligible", remaining == 0);
        m.put("audit", audit);

        double tuition = FacultyPortal.COURSES * DegreeAuditTuition.COST_PER_COURSE;
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("tuition", tuition);
        t.put("discount", tuition * discountRate(gpa));
        t.put("paid", DegreeAuditTuition.paid[s]);
        t.put("due", amountDue(s));
        m.put("tuition", t);
        return m;
    }

    // ---------- student actions ----------
    public Map<String, Object> myReport(String token) {
        return summary(studentOf(token));
    }

    public Map<String, Object> pay(String token, double amount) {
        int s = studentOf(token);
        if (!FacultyPortal.hasData[s]) {
            throw new IllegalArgumentException("Tuition is not available until your grades are entered");
        }
        double due = amountDue(s);
        if (due <= 0) {
            throw new IllegalArgumentException("Already paid");
        }
        if (amount <= 0 || amount > due) {
            throw new IllegalArgumentException(String.format("Enter an amount from 0.01 to %.2f", due));
        }
        int txId = FileStorage.nextTransactionId();
        DegreeAuditTuition.paid[s] += amount;
        String receipt = FileStorage.writeReceipt(txId, App.studentIDs[s], FacultyPortal.names[s], amount, due - amount);
        FileStorage.logTransaction(txId, App.studentIDs[s], amount, receipt);
        Map<String, Object> r = summary(s);
        r.put("receipt", receipt);
        return r;
    }

    /** Payment history = transactions.csv read back (only this student's rows). */
    public List<Map<String, Object>> history(String token) {
        int s = studentOf(token);
        List<Map<String, Object>> list = new ArrayList<>();
        for (String[] p : FileStorage.readTransactions(App.studentIDs[s])) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p[0]);
            m.put("amount", Double.parseDouble(p[2]));
            m.put("time", p[3]);
            m.put("receipt", p[4]);
            list.add(m);
        }
        return list;
    }

    // ---------- faculty actions ----------
    public List<Map<String, Object>> studentList(String token) {
        requireFaculty(token);
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < App.studentIDs.length; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", App.studentIDs[i]);
            m.put("name", FacultyPortal.names[i]);
            m.put("hasData", FacultyPortal.hasData[i]);
            list.add(m);
        }
        return list;
    }

    public Map<String, Object> report(String token, String id) {
        requireFaculty(token);
        return summary(pickStudent(id));
    }

    public void enterGrades(String token, String id, double[] g, double attendance) {
        requireFaculty(token);
        int s = pickStudent(id);
        for (int i = 0; i < FacultyPortal.COURSES; i++) {
            checkRange(g[i], "Grade " + (i + 1));
        }
        checkRange(attendance, "Attendance");
        for (int i = 0; i < FacultyPortal.COURSES; i++) {
            FacultyPortal.grades[s * FacultyPortal.COURSES + i] = g[i];
        }
        FacultyPortal.attendance[s] = attendance;
        FacultyPortal.hasData[s] = true;
        FileStorage.saveAll();
    }

    public void editGrade(String token, String id, int course, double grade) {
        requireFaculty(token);
        int s = pickStudent(id);
        if (!FacultyPortal.hasData[s]) {
            throw new IllegalArgumentException("Enter semester data first");
        }
        if (course < 1 || course > FacultyPortal.COURSES) {
            throw new IllegalArgumentException("Course must be 1 to " + FacultyPortal.COURSES);
        }
        checkRange(grade, "Grade");
        FacultyPortal.grades[s * FacultyPortal.COURSES + (course - 1)] = grade;
        FileStorage.saveAll();
    }

    public void announce(String token, String text) {
        requireFaculty(token);
        FacultyPortal.announcement = text.replace("\n", " ").trim();
        FileStorage.saveAll();
    }

    // ---------- both roles ----------
    public void changePassword(String token, String oldPass, String newPass) {
        String id = who(token);
        boolean isFaculty = id.equals(App.facultyUser);
        int s = isFaculty ? -1 : App.findStudentIndex(id);
        String actual = isFaculty ? App.facultyPass : App.studentPasses[s];
        if (!oldPass.equals(actual)) {
            throw new IllegalArgumentException("Incorrect current password");
        }
        if (newPass.length() < App.MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("New password must be at least " + App.MIN_PASSWORD_LENGTH + " characters");
        }
        if (newPass.contains(",")) {
            throw new IllegalArgumentException("Password cannot contain a comma (it is saved in a CSV file)");
        }
        if (isFaculty) {
            App.facultyPass = newPass;
        } else {
            App.studentPasses[s] = newPass;
        }
        FileStorage.saveAll();
    }
}
