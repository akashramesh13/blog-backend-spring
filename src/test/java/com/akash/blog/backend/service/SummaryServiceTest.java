package com.akash.blog.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SummaryServiceTest {

    private final SummaryService summaryService = new SummaryService(
        new ObjectMapper(),
        "",
        "gemini-3.1-flash-lite",
        "",
        "https://api.groq.com/openai/v1/chat/completions",
        "llama-3.1-8b-instant"
    );

    @Test
    void keyAloneDoesNotEnableExternalSummaries() {
        var service = new SummaryService(new ObjectMapper(), "test-key", "test-model", "", "", "");
        assertFalse(service.isAiAvailable());
        assertEquals("extractive", service.summarize("Title", "", "An article. ".repeat(20)).source());
    }

    @Test
    void extractsProseFromLegacyQuillDeltaAndIgnoresImages() {
        String delta = """
            {"ops":[
              {"insert":"First paragraph explains Linux workflows.\\n"},
              {"insert":{"image":"data:image/png;base64,iVBORw0KGgoAAAANS"}},
              {"insert":"Second sentence highlights reliability and simplicity.\\n"}
            ]}
            """;

        String plain = summaryService.extractPlainText(delta);
        assertTrue(plain.contains("First paragraph explains Linux workflows."));
        assertTrue(plain.contains("Second sentence highlights reliability and simplicity."));
        assertFalse(plain.contains("data:image"));
    }

    @Test
    void generatesExtractiveSummaryWhenNoApiKeyConfigured() {
        String markdown = """
            # Quiet Software

            ![Diagram](https://example.com/media/123)

            Fast software feels invisible because latency never interrupts human thought.
            Every extra dependency adds maintenance cost and cognitive drag for years.
            When tools respect user attention, publishing becomes calm and deliberate again.
            Minimal systems endure because every remaining piece earns its keep.
            """;

        SummaryService.GeneratedSummary summary = summaryService.summarize("Quiet Software", "Why less endures", markdown);
        assertEquals("extractive", summary.source());
        assertFalse(summary.text().isBlank());
        assertFalse(summary.text().contains("Diagram"));
        assertTrue(summary.text().length() <= 420);
    }
}
