package com.example.cvtailor.service;

import com.example.cvtailor.ollama.OllamaClient;
import com.example.cvtailor.util.DocxUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

@Service
public class CvService {

    private final OllamaClient ollama = new OllamaClient();

    public Map<String, String> tailorCv(MultipartFile cvFile, String jdText) throws Exception {
        // Save uploaded file to temp
        File tmp = Files.createTempFile("cv-", ".docx").toFile();
        cvFile.transferTo(tmp);

        // 1) Convert DOCX -> simple HTML structure
        String html = DocxUtils.docxToHtml(tmp);

        // 2) Parse into sections
        Map<String, List<String>> sections = parseHtmlToSections(html);

        // 3) Extract JD keywords (simple frequency-based)
        List<String> jdKeywords = extractKeywords(jdText, 20);

        // 4) For each important section, build prompts and call Ollama
        Map<String, List<String>> tailored = new LinkedHashMap<>();

        for (Map.Entry<String, List<String>> entry : sections.entrySet()) {
            String title = entry.getKey().toLowerCase();
            List<String> nodes = entry.getValue();
            List<String> newNodes = new ArrayList<>();

            if (title.contains("experience") || title.contains("work") || title.contains("employment")) {
                for (String node : nodes) {
                    String prompt = buildExperienceRewritePrompt(node, jdKeywords);
                    String out = ollama.generate(prompt);
                    if (out == null || out.isEmpty()) out = node;
                    newNodes.add(out.trim());
                }
            } else if (title.contains("profile") || title.contains("summary") || title.contains("about")) {
                String joined = String.join(" ", nodes);
                String prompt = buildProfileRewritePrompt(joined, jdKeywords);
                String out = ollama.generate(prompt);
                newNodes.add(out != null && !out.isEmpty() ? out.trim() : joined);
            } else if (title.contains("skill") || title.contains("technical")) {
                // Reorder skills so JD keywords appear first (do not add skills)
                List<String> skills = new ArrayList<>();
                for (String s : nodes) {
                    String[] parts = s.split("[,;/\\n]+");
                    for (String p : parts) if (!p.trim().isEmpty()) skills.add(p.trim());
                }
                Set<String> jdset = new HashSet<>();
                for (String k : jdKeywords) jdset.add(k.toLowerCase());
                List<String> matched = new ArrayList<>();
                List<String> unmatched = new ArrayList<>();
                for (String s : skills) {
                    if (jdset.contains(s.toLowerCase())) matched.add(s);
                    else unmatched.add(s);
                }
                List<String> ordered = new ArrayList<>();
                ordered.addAll(matched);
                ordered.addAll(unmatched);
                newNodes.add(String.join(", ", ordered));
            } else {
                newNodes.addAll(nodes);
            }
            tailored.put(entry.getKey(), newNodes);
        }

        // 5) Create tailored DOCX
        File outDocx = Files.createTempFile("tailored-", ".docx").toFile();
        DocxUtils.createDocxFromSections(tailored, outDocx);

        // 6) Make a simple preview HTML where we insert the tailored text
        String previewHtml = buildPreviewHtml(tailored);

        Map<String, String> ret = new HashMap<>();
        ret.put("previewHtml", previewHtml);
        ret.put("downloadPath", outDocx.getAbsolutePath());
        return ret;
    }

    private Map<String, List<String>> parseHtmlToSections(String html) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        Document doc = Jsoup.parse(html);
        Elements body = doc.body().children();

        String currentTitle = "top";
        map.put(currentTitle, new ArrayList<>());
        for (Element el : body) {
            String text = el.text().trim();
            if (text.isEmpty()) continue;
            boolean isHeading = el.tagName().matches("h[1-6]") || (el.tagName().equals("p") && el.select("strong, b").size() > 0);
            if (isHeading) {
                currentTitle = text;
                map.putIfAbsent(currentTitle, new ArrayList<>());
            } else if (el.tagName().equals("ul") || el.tagName().equals("ol")) {
                for (Element li : el.select("li")) map.get(currentTitle).add(li.text());
            } else {
                map.get(currentTitle).add(text);
            }
        }
        return map;
    }

    private List<String> extractKeywords(String text, int topN) {
        String t = text.toLowerCase().replaceAll("[^a-z0-9\\s+#_-]", " ");
        String[] tokens = t.split("\\s+");
        Map<String, Integer> freq = new HashMap<>();
        Set<String> stop = new HashSet<>(Arrays.asList("and","the","with","for","to","of","in","on","a","an","experience","years","year","role"));
        for (String w : tokens) {
            if (w.length() < 2) continue;
            if (stop.contains(w)) continue;
            freq.put(w, freq.getOrDefault(w, 0) + 1);
        }
        List<Map.Entry<String,Integer>> list = new ArrayList<>(freq.entrySet());
        list.sort((a,b) -> b.getValue() - a.getValue());
        List<String> out = new ArrayList<>();
        for (int i=0;i<Math.min(topN,list.size());i++) out.add(list.get(i).getKey());
        return out;
    }

    private String buildExperienceRewritePrompt(String bullet, List<String> keywords) {
        String kw = String.join(", ", keywords.subList(0, Math.min(10, keywords.size())));
        return "Rewrite this CV bullet to emphasize these job keywords: " + kw + ".\nDo NOT invent facts, dates, or numbers. Keep meaning and length roughly the same.\nOriginal: " + bullet;
    }

    private String buildProfileRewritePrompt(String profile, List<String> keywords) {
        String kw = String.join(", ", keywords.subList(0, Math.min(10, keywords.size())));
        return "Rewrite this candidate profile into 2-3 concise professional sentences highlighting these keywords: " + kw + ".\nDo NOT invent new facts.\nOriginal: " + profile;
    }

    private String buildPreviewHtml(Map<String, List<String>> tailored) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset='utf-8'><title>Preview</title></head><body>");
        for (Map.Entry<String, List<String>> e : tailored.entrySet()) {
            String title = e.getKey();
            if (!title.equals("top")) sb.append("<h3>").append(title).append("</h3>");
            List<String> nodes = e.getValue();
            sb.append("<ul>");
            for (String n : nodes) sb.append("<li>").append(n).append("</li>");
            sb.append("</ul>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }
}
