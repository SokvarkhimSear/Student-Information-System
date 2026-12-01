package com.sis;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.Scanner;

/**
 * FILE I/O (Chapter 12). All CSV reading/writing is in this one class.
 * Save: PrintWriter. Load: Scanner(File). Errors: try/catch so nothing crashes.
 *
 * Files (in the "data" folder next to pom.xml):
 *   students.csv      id,name,password,major,attendance,hasData
 *   grades.csv        id,g1,g2,g3,g4
 *   faculty.csv       username,password
 *   announcement.csv  one line of text
 *   transactions.csv  txId,studentId,amount,time,receiptFile   (payment log)
 *   receipts/         one receipt .txt per payment
 */
public class FileStorage {
    static final String DIR = "data";
    static final String STUDENTS = DIR + "/students.csv";
    static final String GRADES = DIR + "/grades.csv";
    static final String FACULTY = DIR + "/faculty.csv";
    static final String ANNOUNCEMENT = DIR + "/announcement.csv";
    static final String TRANSACTIONS = DIR + "/transactions.csv";
    static final String RECEIPTS = DIR + "/receipts";

    // ================= SAVE =================
    public static void saveAll() {
        new File(DIR).mkdirs();
        saveStudents();
        saveGrades();
        saveFaculty();
        saveAnnouncement();
    }

    static void saveStudents() {
        try (PrintWriter out = new PrintWriter(STUDENTS)) {
            out.println("id,name,password,major,attendance,hasData");
            for (int i = 0; i < App.studentIDs.length; i++) {
                out.println(App.studentIDs[i] + "," + FacultyPortal.names[i] + "," + App.studentPasses[i] + ","
                        + App.studentMajors[i] + "," + FacultyPortal.attendance[i] + "," + FacultyPortal.hasData[i]);
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot write " + STUDENTS);
        }
    }

    static void saveGrades() {
        try (PrintWriter out = new PrintWriter(GRADES)) {
            out.println("id,g1,g2,g3,g4");
            for (int s = 0; s < App.studentIDs.length; s++) {
                String line = App.studentIDs[s];
                for (int i = 0; i < FacultyPortal.COURSES; i++) {
                    line = line + "," + FacultyPortal.grades[s * FacultyPortal.COURSES + i];
                }
                out.println(line);
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot write " + GRADES);
        }
    }

    static void saveFaculty() {
        try (PrintWriter out = new PrintWriter(FACULTY)) {
            out.println("username,password");
            out.println(App.facultyUser + "," + App.facultyPass);
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot write " + FACULTY);
        }
    }

    static void saveAnnouncement() {
        try (PrintWriter out = new PrintWriter(ANNOUNCEMENT)) {
            out.println(FacultyPortal.announcement);
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot write " + ANNOUNCEMENT);
        }
    }

    // ================= LOAD =================
    /** Runs once at startup. First run: no files yet, so save the preset data. */
    public static void loadAll() {
        if (!new File(STUDENTS).exists()) {
            saveAll();
            return;
        }
        loadStudents();
        loadGrades();
        loadFaculty();
        loadAnnouncement();
        loadPaid();
    }

    static void loadStudents() {
        try (Scanner in = new Scanner(new File(STUDENTS))) {
            if (in.hasNextLine()) in.nextLine(); // skip header
            int i = 0;
            while (in.hasNextLine() && i < App.studentIDs.length) {
                String line = in.nextLine().trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                App.studentIDs[i] = p[0];
                FacultyPortal.names[i] = p[1];
                App.studentPasses[i] = p[2];
                App.studentMajors[i] = p[3];
                FacultyPortal.attendance[i] = Double.parseDouble(p[4]);
                FacultyPortal.hasData[i] = Boolean.parseBoolean(p[5]);
                i++;
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + STUDENTS);
        } catch (RuntimeException e) {
            System.out.println("[File error] Bad data in " + STUDENTS + ", using defaults");
        }
    }

    static void loadGrades() {
        try (Scanner in = new Scanner(new File(GRADES))) {
            if (in.hasNextLine()) in.nextLine();
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                int s = App.findStudentIndex(p[0]);
                if (s == -1) continue;
                for (int i = 0; i < FacultyPortal.COURSES; i++) {
                    FacultyPortal.grades[s * FacultyPortal.COURSES + i] = Double.parseDouble(p[i + 1]);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + GRADES);
        } catch (RuntimeException e) {
            System.out.println("[File error] Bad data in " + GRADES);
        }
    }

    static void loadFaculty() {
        try (Scanner in = new Scanner(new File(FACULTY))) {
            if (in.hasNextLine()) in.nextLine();
            if (in.hasNextLine()) {
                String[] p = in.nextLine().trim().split(",");
                App.facultyUser = p[0];
                App.facultyPass = p[1];
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + FACULTY);
        } catch (RuntimeException e) {
            System.out.println("[File error] Bad data in " + FACULTY);
        }
    }

    static void loadAnnouncement() {
        try (Scanner in = new Scanner(new File(ANNOUNCEMENT))) {
            FacultyPortal.announcement = in.hasNextLine() ? in.nextLine() : "";
        } catch (FileNotFoundException e) {
            FacultyPortal.announcement = "";
        }
    }

    /** "Paid so far" is rebuilt by adding up transactions.csv. */
    static void loadPaid() {
        for (int i = 0; i < DegreeAuditTuition.paid.length; i++) {
            DegreeAuditTuition.paid[i] = 0;
        }
        File f = new File(TRANSACTIONS);
        if (!f.exists()) return;
        try (Scanner in = new Scanner(f)) {
            if (in.hasNextLine()) in.nextLine();
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                int s = App.findStudentIndex(p[1]);
                if (s != -1) {
                    DegreeAuditTuition.paid[s] += Double.parseDouble(p[2]);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + TRANSACTIONS);
        } catch (RuntimeException e) {
            System.out.println("[File error] Bad data in " + TRANSACTIONS);
        }
    }

    // ================= TRANSACTIONS + RECEIPTS =================
    static String now() {
        return LocalDateTime.now().withNano(0).toString().replace('T', ' ');
    }

    /** Next payment number = number of rows already in transactions.csv + 1. */
    public static int nextTransactionId() {
        int count = 0;
        File f = new File(TRANSACTIONS);
        if (f.exists()) {
            try (Scanner in = new Scanner(f)) {
                if (in.hasNextLine()) in.nextLine();
                while (in.hasNextLine()) {
                    if (!in.nextLine().trim().isEmpty()) count++;
                }
            } catch (FileNotFoundException e) {
                System.out.println("[File error] Cannot read " + TRANSACTIONS);
            }
        }
        return count + 1;
    }

    /** Adds one line to the END of transactions.csv (FileWriter with true = append). */
    public static void logTransaction(int txId, String studentId, double amount, String receipt) {
        new File(DIR).mkdirs();
        boolean isNew = !new File(TRANSACTIONS).exists();
        try (PrintWriter out = new PrintWriter(new FileWriter(TRANSACTIONS, true))) {
            if (isNew) {
                out.println("txId,studentId,amount,time,receipt");
            }
            out.println(txId + "," + studentId + "," + amount + "," + now() + "," + receipt);
        } catch (IOException e) {
            System.out.println("[File error] Cannot write " + TRANSACTIONS);
        }
    }

    /** Saves a receipt as a text file and returns its file name. */
    public static String writeReceipt(int txId, String studentId, String name, double amount, double balance) {
        new File(RECEIPTS).mkdirs();
        String fileName = "receipt_" + studentId + "_" + txId + ".txt";
        try (PrintWriter out = new PrintWriter(RECEIPTS + "/" + fileName)) {
            out.println("=========== PAYMENT RECEIPT ===========");
            out.println("Receipt no : " + txId);
            out.println("Date       : " + now());
            out.println("Student    : " + name + " (" + studentId + ")");
            out.printf("Paid       : $%.2f%n", amount);
            out.printf("Balance    : $%.2f%n", balance);
            out.println(balance <= 0 ? "Status     : PAID" : "Status     : PARTIAL");
            out.println("=======================================");
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot write receipt");
            return "";
        }
        return fileName;
    }

    /** History report: reads transactions.csv and returns this student's rows (plain arrays). */
    public static String[][] readTransactions(String studentId) {
        File f = new File(TRANSACTIONS);
        if (!f.exists()) {
            return new String[0][];
        }
        // pass 1: count the rows that belong to this student
        int count = 0;
        try (Scanner in = new Scanner(f)) {
            if (in.hasNextLine()) in.nextLine();
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (!line.isEmpty() && line.split(",")[1].equals(studentId)) {
                    count++;
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + TRANSACTIONS);
        }
        // pass 2: copy them into an array of the right size
        String[][] rows = new String[count][];
        int i = 0;
        try (Scanner in = new Scanner(f)) {
            if (in.hasNextLine()) in.nextLine();
            while (in.hasNextLine() && i < count) {
                String line = in.nextLine().trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                if (p[1].equals(studentId)) {
                    rows[i] = p;
                    i++;
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("[File error] Cannot read " + TRANSACTIONS);
        }
        return rows;
    }
}
