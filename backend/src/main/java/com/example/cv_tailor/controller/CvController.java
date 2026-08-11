package com.example.cvtailor.controller;

import com.example.cvtailor.service.CvService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CvController {

    @Autowired
    private CvService cvService;

    @PostMapping(value = "/tailor", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> tailor(
            @RequestPart("cv") MultipartFile cv,
            @RequestPart("jdText") String jdText
    ) throws Exception {
        Map<String, String> result = cvService.tailorCv(cv, jdText);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@RequestParam String path) throws Exception {
        File f = new File(path);
        if (!f.exists()) return ResponseEntity.notFound().build();
        byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=tailored.docx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .body(bytes);
    }
}
