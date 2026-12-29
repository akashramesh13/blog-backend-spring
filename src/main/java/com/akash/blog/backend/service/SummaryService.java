package com.akash.blog.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.text.BreakIterator;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class SummaryService {

    private static final Logger logger = LoggerFactory.getLogger(SummaryService.class);
    private static final int MAX_PROMPT_CHARS = 12_000;
    private static final int MAX_SUMMARY_CHARS = 420;
    private static final Pattern MD_IMAGE = Pattern.compile("!\\[[^\\]]*\\]\\([^)]+\\)");
    private static final Pattern MD_LINK = Pattern.compile("\\[([^\\]]+)\\]\\([^)]+\\)");
    private static final Pattern MD_CODE_BLOCK = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern MD_SYNTAX = Pattern.compile("(^|\\n)\\s*(#{1,6}\\s+|[-*+]\\s+|\\d+\\.\\s+|>)");
    private static final Pattern INLINE_CHARS = Pattern.compile("[`*_~]");
    private static final Pattern HTML_TAG = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Set<String> STOPWORDS = Set.of(
        "the", "and", "that", "this", "with", "for", "are", "was", "were", "have", "has", "had",
        "not", "but", "from", "they", "you", "your", "into", "about", "what", "when", "where",
        "which", "their", "there", "been", "more", "than", "then", "also", "just", "like", "will",
        "would", "could", "should", "very", "some", "most", "much", "such", "only", "over", "each"
    );

    @Value("${summary.ai.enabled:false}")
    private boolean aiEnabled;

    public boolean isAiAvailable() {
        return aiEnabled && (!geminiApiKey.isEmpty() || !openAiApiKey.isEmpty());
    }

    public record GeneratedSummary(String text, String source) {}

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String geminiApiKey;
    private final String geminiModel;
    private final String openAiApiKey;
    private final String openAiUrl;
    private final String openAiModel;

    public SummaryService(
        ObjectMapper objectMapper,
        @Value("${summary.gemini.api-key:}") String geminiApiKey,
        @Value("${summary.gemini.model:gemini-3.1-flash-lite}") String geminiModel,
        @Value("${summary.openai.api-key:}") String openAiApiKey,
        @Value("${summary.openai.url:https://api.groq.com/openai/v1/chat/completions}") String openAiUrl,
        @Value("${summary.openai.model:llama-3.1-8b-instant}") String openAiModel
    ) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(12000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.geminiApiKey = geminiApiKey != null ? geminiApiKey.trim() : "";
        this.geminiModel = geminiModel;
        this.openAiApiKey = openAiApiKey != null ? openAiApiKey.trim() : "";
        this.openAiUrl = openAiUrl;
        this.openAiModel = openAiModel;
    }

    public GeneratedSummary extract(String subtitle, String rawContent) {
        String prose = extractPlainText(rawContent);
        if (prose.length() < 120 && subtitle != null && !subtitle.isBlank()) {
            return new GeneratedSummary(clampSummary(subtitle), "extractive");
        }
        return new GeneratedSummary(clampSummary(extractiveSummarize(prose)), "extractive");
    }

    public GeneratedSummary summarize(String title, String subtitle, String rawContent) {
        if (!isAiAvailable()) return extract(subtitle, rawContent);
        String prose = extractPlainText(rawContent);
        if (prose.length() < 120) {
            return new GeneratedSummary(subtitle != null && !subtitle.isBlank() ? subtitle.trim() : prose, "extractive");
        }

        String bounded = prose.length() > MAX_PROMPT_CHARS ? prose.substring(0, MAX_PROMPT_CHARS) : prose;
        String prompt = buildPrompt(title, subtitle, bounded);

        if (!geminiApiKey.isEmpty()) {
            String llm = callGemini(prompt);
            if (llm != null && !llm.isBlank()) {
                return new GeneratedSummary(clampSummary(llm), "llm");
            }
        }

        if (!openAiApiKey.isEmpty()) {
            String llm = callOpenAiCompatible(prompt);
            if (llm != null && !llm.isBlank()) {
                return new GeneratedSummary(clampSummary(llm), "llm");
            }
        }

        return new GeneratedSummary(clampSummary(extractiveSummarize(prose)), "extractive");
    }

    /** Extracts clean prose from Markdown, HTML, or legacy Quill Delta JSON. */
    public String extractPlainText(String rawContent) {
        if (rawContent == null || rawContent.isBlank()) {
            return "";
        }
        String text = rawContent.trim();
        if (text.startsWith("{") && text.contains("\"ops\"")) {
            try {
                JsonNode root = objectMapper.readTree(text);
                JsonNode ops = root.get("ops");
                if (ops != null && ops.isArray()) {
                    StringBuilder sb = new StringBuilder();
                    for (JsonNode op : ops) {
                        JsonNode ins = op.get("insert");
                        if (ins != null && ins.isTextual()) {
                            sb.append(ins.asText());
                        }
                    }
                    text = sb.toString();
                }
            } catch (Exception ignored) {}
        }

        text = MD_CODE_BLOCK.matcher(text).replaceAll(" ");
        text = MD_IMAGE.matcher(text).replaceAll(" ");
        text = MD_LINK.matcher(text).replaceAll("$1");
        text = HTML_TAG.matcher(text).replaceAll(" ");
        text = MD_SYNTAX.matcher(text).replaceAll("$1");
        text = INLINE_CHARS.matcher(text).replaceAll("");
        return WHITESPACE.matcher(text).replaceAll(" ").trim();
    }

    private String buildPrompt(String title, String subtitle, String prose) {
        StringBuilder sb = new StringBuilder();
        sb.append("Write a concise, objective 2-sentence summary (under 55 words) for this essay. ");
        sb.append("Use plain prose without bullet points, quotes, preamble, or hype.\n\n");
        if (title != null && !title.isBlank()) sb.append("Title: ").append(title.trim()).append('\n');
        if (subtitle != null && !subtitle.isBlank()) sb.append("Subtitle: ").append(subtitle.trim()).append('\n');
        sb.append("\nEssay:\n").append(prose);
        return sb.toString();
    }

    private String callGemini(String prompt) {
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                + geminiModel + ":generateContent";
            Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", 140)
            );
            JsonNode response = restClient.post()
                .uri(url)
                .header("x-goog-api-key", geminiApiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
            if (response != null) {
                JsonNode textNode = response.at("/candidates/0/content/parts/0/text");
                if (textNode.isTextual()) {
                    return textNode.asText();
                }
            }
        } catch (Exception e) {
            logger.warn("Gemini summary request failed, falling back: {}", e.getClass().getSimpleName());
        }
        return null;
    }

    private String callOpenAiCompatible(String prompt) {
        try {
            Map<String, Object> body = Map.of(
                "model", openAiModel,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0.2,
                "max_tokens", 140
            );
            JsonNode response = restClient.post()
                .uri(openAiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + openAiApiKey)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
            if (response != null) {
                JsonNode textNode = response.at("/choices/0/message/content");
                if (textNode.isTextual()) {
                    return textNode.asText();
                }
            }
        } catch (Exception e) {
            logger.warn("OpenAI-compatible summary request failed, falling back: {}", e.getClass().getSimpleName());
        }
        return null;
    }

    private String extractiveSummarize(String prose) {
        List<String> sentences = splitSentences(prose);
        if (sentences.size() <= 2) {
            return String.join(" ", sentences);
        }

        Map<String, Integer> freq = new HashMap<>();
        for (String sentence : sentences) {
            for (String token : tokenize(sentence)) {
                freq.merge(token, 1, Integer::sum);
            }
        }
        int maxFreq = freq.values().stream().mapToInt(Integer::intValue).max().orElse(1);

        record ScoredSentence(int index, String text, double score) {}
        List<ScoredSentence> scored = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) {
            String s = sentences.get(i);
            List<String> words = tokenize(s);
            if (words.size() < 6 || words.size() > 55) continue;

            double sum = 0.0;
            for (String w : words) {
                sum += freq.getOrDefault(w, 0) / (double) maxFreq;
            }
            double density = sum / Math.sqrt(words.size());
            double leadBoost = (i == 0) ? 0.35 : (i == 1 ? 0.15 : 0.0);
            scored.add(new ScoredSentence(i, s, density + leadBoost));
        }

        if (scored.isEmpty()) {
            return sentences.get(0) + " " + sentences.get(1);
        }

        List<ScoredSentence> top = scored.stream()
            .sorted(Comparator.comparingDouble(ScoredSentence::score).reversed())
            .limit(2)
            .sorted(Comparator.comparingInt(ScoredSentence::index))
            .toList();

        StringBuilder result = new StringBuilder();
        for (ScoredSentence s : top) {
            if (!result.isEmpty()) result.append(' ');
            result.append(s.text());
        }
        return result.toString();
    }

    private List<String> splitSentences(String text) {
        List<String> list = new ArrayList<>();
        BreakIterator bi = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        bi.setText(text);
        int start = bi.first();
        for (int end = bi.next(); end != BreakIterator.DONE; start = end, end = bi.next()) {
            String s = text.substring(start, end).trim();
            if (!s.isEmpty()) list.add(s);
        }
        return list;
    }

    private List<String> tokenize(String text) {
        String[] raw = text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String w : raw) {
            if (w.length() >= 3 && !STOPWORDS.contains(w)) {
                tokens.add(w);
            }
        }
        return tokens;
    }

    private String clampSummary(String raw) {
        String clean = WHITESPACE.matcher(raw).replaceAll(" ").trim();
        if (clean.length() <= MAX_SUMMARY_CHARS) {
            return clean;
        }
        int cutoff = clean.lastIndexOf('.', MAX_SUMMARY_CHARS);
        if (cutoff > 100) {
            return clean.substring(0, cutoff + 1);
        }
        return clean.substring(0, MAX_SUMMARY_CHARS - 1).trim() + "…";
    }
}
