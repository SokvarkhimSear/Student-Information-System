package com.sis;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** CONTROLLER - receives the request, calls the service, returns JSON. No logic here. */
@RestController
@RequestMapping("/api")
public class SisController {
    private final SisService service;

    public SisController(SisService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestParam String user, @RequestParam String pass) {
        return service.login(user, pass);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@RequestParam String token) {
        service.logout(token);
        return Map.of("ok", "logged out");
    }

    @PostMapping("/password")
    public Map<String, String> password(@RequestParam String token, @RequestParam String oldPass,
                                        @RequestParam String newPass) {
        service.changePassword(token, oldPass, newPass);
        return Map.of("ok", "Password updated");
    }

    // ----- student -----
    @GetMapping("/student/me")
    public Map<String, Object> me(@RequestParam String token) {
        return service.myReport(token);
    }

    @PostMapping("/student/pay")
    public Map<String, Object> pay(@RequestParam String token, @RequestParam double amount) {
        return service.pay(token, amount);
    }

    @GetMapping("/student/history")
    public List<Map<String, Object>> history(@RequestParam String token) {
        return service.history(token);
    }

    // ----- faculty -----
    @GetMapping("/faculty/students")
    public List<Map<String, Object>> students(@RequestParam String token) {
        return service.studentList(token);
    }

    @GetMapping("/faculty/report")
    public Map<String, Object> report(@RequestParam String token, @RequestParam String id) {
        return service.report(token, id);
    }

    @PostMapping("/faculty/grades")
    public Map<String, String> grades(@RequestParam String token, @RequestParam String id,
                                      @RequestParam double g1, @RequestParam double g2,
                                      @RequestParam double g3, @RequestParam double g4,
                                      @RequestParam double attendance) {
        service.enterGrades(token, id, new double[]{g1, g2, g3, g4}, attendance);
        return Map.of("ok", "Semester data saved");
    }

    @PostMapping("/faculty/edit")
    public Map<String, String> edit(@RequestParam String token, @RequestParam String id,
                                    @RequestParam int course, @RequestParam double grade) {
        service.editGrade(token, id, course, grade);
        return Map.of("ok", "Grade updated");
    }

    @PostMapping("/faculty/announce")
    public Map<String, String> announce(@RequestParam String token, @RequestParam String text) {
        service.announce(token, text);
        return Map.of("ok", "Announcement posted");
    }

    // any "throw new IllegalArgumentException(...)" becomes 400 + {"error": "..."}
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badInput(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
