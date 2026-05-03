package com.fingerprint.test.controller;

import com.fingerprint.test.entity.Student;
import com.fingerprint.test.repo.StudentRepo;
import com.zkteco.biometric.FingerprintSensorEx;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/api")
public class StudentController {

    private final StudentRepo studentRepo;

    public StudentController(StudentRepo studentRepo) {
        this.studentRepo = studentRepo;
        int ret = FingerprintSensorEx.Init();
        if (ret == 0) {
            System.out.println("SDK Initialized successfully in Controller");
        }
    }

    @GetMapping("")
    public String creatStudent(Model model) {
        model.addAttribute("student", new Student());
        return "form";
    }

    @PostMapping("/save")
    public String saveStudent(@ModelAttribute Student student, Model model) {
        // ডাটাবেজে মাস্টার টেমপ্লেট সেভ হবে


        // StudentController এর saveStudent মেথডে
        student.setFingerprintTemplate(student.getFingerprintTemplate().replaceAll("\\s", ""));
        studentRepo.save(student);

        return "redirect:/api/list" ;
    }

    @PostMapping("/identify")
    @ResponseBody
    public ResponseEntity<?> identifyStudent(@RequestBody Map<String, String> payload) {
        String scannedTemplate = payload.get("template");
        if (scannedTemplate == null || scannedTemplate.isEmpty()) {
            return ResponseEntity.badRequest().body("No template provided");
        }

        List<Student> students = studentRepo.findAll();

        for (Student student : students) {
            String dbTemplate = student.getFingerprintTemplate();
            if (dbTemplate == null || dbTemplate.isEmpty()) continue;

            try {
                URL url = new URL("http://localhost:8085/verify");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(2000);

                String data = scannedTemplate.trim() + "|" + dbTemplate.trim();
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(data.getBytes(StandardCharsets.UTF_8));
                }

                if (conn.getResponseCode() == 200) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    String response = br.readLine();
                    int score = (response != null) ? Integer.parseInt(response) : 0;

                    // যদি স্কোর ৭০ এর বেশি হয়, তার মানে এই আঙুলটি আগে থেকেই আছে
                    if (score > 80) {
                        return ResponseEntity.ok(student);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error calling helper during duplicate check: " + e.getMessage());
            }
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No duplicate found");
    }


    @GetMapping("/list")
    public String studentList(Model model) {
        model.addAttribute("students", studentRepo.findAll());
        return "list";
    }
}