package com.neuroalz.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ConversationSummaryService {

    private final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private final String MODEL_NAME = "llama3.2:1b";
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static class SummaryResult {
        private String conversationSummary;
        private List<String> importantFacts = new ArrayList<>();
        private String mainSummary;

        public String getConversationSummary() { return conversationSummary; }
        public void setConversationSummary(String conversationSummary) { this.conversationSummary = conversationSummary; }
        public List<String> getImportantFacts() { return importantFacts; }
        public void setImportantFacts(List<String> importantFacts) { this.importantFacts = importantFacts; }
        public String getMainSummary() { return mainSummary; }
        public void setMainSummary(String mainSummary) { this.mainSummary = mainSummary; }
    }

    public String summarizeConversation(String transcription) {
        if (transcription == null || transcription.trim().isEmpty() || transcription.equalsIgnoreCase("No speech was detected.") || transcription.contains("could not detect understandable speech")) {
            return "No understandable speech to summarize.";
        }
        
        String prompt = "You are an AI assistant tasked with summarizing a conversation between a patient with memory issues and someone else.\n" +
                "Read the following transcription and summarize the main facts in 1-3 sentences. Ignore filler words like um, hi, okay.\n" +
                "Transcription: " + transcription + "\n" +
                "Output ONLY a JSON object with this format:\n" +
                "{\n" +
                "  \"conversationSummary\": \"short summary\",\n" +
                "  \"importantFacts\": [\"fact 1\"],\n" +
                "  \"mainSummary\": \"concise summary\"\n" +
                "}\n" +
                "Do not include markdown or explanations.";

        try {
            SummaryResult result = callOllama(prompt, true);
            return (result != null && result.getConversationSummary() != null) ? result.getConversationSummary() : transcription.trim();
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    public SummaryResult extractFactsAndSummarize(String transcription) {
        if (transcription == null || transcription.trim().isEmpty() || transcription.equalsIgnoreCase("No speech was detected.") || transcription.toLowerCase().contains("could not detect understandable speech")) {
            SummaryResult empty = new SummaryResult();
            empty.setConversationSummary("No understandable speech to summarize.");
            empty.setImportantFacts(new ArrayList<>());
            return empty;
        }

        String prompt = "You are an AI assistant. Extract only important factual memory items from the following new conversation transcription.\n" +
                "Transcription: " + transcription + "\n" +
                "Ignore greetings, filler, ordinary meals, random comments, and irrelevant details.\n" +
                "Output ONLY a JSON object with this format:\n" +
                "{\n" +
                "  \"conversationSummary\": \"Short 1-3 sentence summary of the current conversation\",\n" +
                "  \"importantFacts\": [\"fact 1\", \"fact 2\"]\n" +
                "}\n" +
                "Do not include markdown or explanations.";

        try {
            return callOllama(prompt, true);
        } catch (Exception e) {
            SummaryResult res = new SummaryResult();
            res.setConversationSummary(transcription.trim());
            return res;
        }
    }

    public String combineFactsWithMainSummary(List<String> newFacts, String currentMainSummary, String personName) {
        if (newFacts == null || newFacts.isEmpty()) {
            return currentMainSummary != null ? currentMainSummary : "No important memories recorded yet.";
        }
        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append("You are an AI memory assistant tasked with updating the memory about a person named ").append(personName != null ? personName : "Unknown").append(".\n");
        promptBuilder.append("Current Main Summary:\n").append(currentMainSummary != null && !currentMainSummary.isEmpty() ? currentMainSummary : "None").append("\n\n");
        promptBuilder.append("New Facts:\n");
        for (String fact : newFacts) {
            promptBuilder.append("- ").append(fact).append("\n");
        }
        promptBuilder.append("\nInstructions:\n");
        promptBuilder.append("1. Combine the New Facts with the information in the Current Main Summary.\n");
        promptBuilder.append("2. Deduplicate and merge related facts.\n");
        promptBuilder.append("3. Keep important information and remove trivial information.\n");
        promptBuilder.append("4. Preserve all older important facts from the Current Main Summary.\n");
        promptBuilder.append("5. Never invent information.\n");
        promptBuilder.append("6. Generate a concise 2-4 sentence updated Main Summary.\n");
        promptBuilder.append("CRITICAL RULE: Do not remove an important fact merely because it was not mentioned in the newest conversation. Every important fact supported by the supplied conversation history must remain represented in the final Main Summary unless it conflicts with another fact.\n");
        
        promptBuilder.append("\nOutput ONLY a JSON object with this format:\n");
        promptBuilder.append("{\n");
        promptBuilder.append("  \"mainSummary\": \"updated concise summary\"\n");
        promptBuilder.append("}\n");
        promptBuilder.append("Do not include markdown or explanations.");

        try {
            SummaryResult res = callOllama(promptBuilder.toString(), true);
            return res != null && res.getMainSummary() != null ? res.getMainSummary() : currentMainSummary;
        } catch (Exception e) {
            return currentMainSummary;
        }
    }

    public String consolidateFacts(List<String> allFacts, String personName) {
        if (allFacts == null || allFacts.isEmpty()) {
            return "No important memories recorded yet.";
        }
        
        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append("You are an AI memory assistant tasked with consolidating facts about a person named ").append(personName != null ? personName : "Unknown").append(".\n");
        promptBuilder.append("Here is the complete list of facts extracted from all past conversations:\n");
        for (String fact : allFacts) {
            promptBuilder.append("- ").append(fact).append("\n");
        }
        promptBuilder.append("\nInstructions:\n");
        promptBuilder.append("1. Remove duplicates.\n");
        promptBuilder.append("2. Merge related facts.\n");
        promptBuilder.append("3. Keep important information and remove trivial information.\n");
        promptBuilder.append("4. Preserve older important facts.\n");
        promptBuilder.append("5. Never invent information.\n");
        promptBuilder.append("6. Generate a concise 2-4 sentence Main Summary.\n");
        promptBuilder.append("CRITICAL RULE: Do not remove an important fact merely because it was not mentioned in the newest conversation. Every important fact supported by the supplied conversation history must remain represented in the final Main Summary unless it conflicts with another fact.\n");
        
        promptBuilder.append("\nOutput ONLY a JSON object with this format:\n");
        promptBuilder.append("{\n");
        promptBuilder.append("  \"mainSummary\": \"concise summary\"\n");
        promptBuilder.append("}\n");
        promptBuilder.append("Do not include markdown or explanations.");
        
        SummaryResult result = callOllama(promptBuilder.toString(), true);
        if (result == null || result.getMainSummary() == null) {
            throw new RuntimeException("Local AI summarization is unavailable. Please make sure Ollama is running and the configured model is installed.");
        }
        return result.getMainSummary();
    }

    private SummaryResult callOllama(String prompt, boolean retry) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(
                Map.of(
                    "model", MODEL_NAME,
                    "prompt", prompt,
                    "stream", false,
                    "format", "json"
                )
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .timeout(Duration.ofSeconds(120))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode rootNode = objectMapper.readTree(response.body());
                String responseText = rootNode.path("response").asText();
                try {
                    return objectMapper.readValue(responseText, SummaryResult.class);
                } catch (Exception e) {
                    if (retry) {
                        return callOllama(prompt + "\n\nWARNING: Your previous response was invalid JSON. You must return ONLY a raw JSON object without markdown formatting.", false);
                    } else {
                        throw new RuntimeException("AI processing error: Model returned invalid JSON format.");
                    }
                }
            } else {
                if (response.body() != null && response.body().contains("not found")) {
                     throw new RuntimeException("Local AI summarization is unavailable. Please make sure Ollama is running and the configured model is installed.");
                }
                throw new RuntimeException("Failed to call local LLM. Status: " + response.statusCode());
            }
        } catch (java.net.ConnectException e) {
            throw new RuntimeException("Local AI summarization is unavailable. Please make sure Ollama is running and the configured model is installed.");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Local AI summarization is unavailable")) {
                throw new RuntimeException(e.getMessage());
            }
            throw new RuntimeException("Local AI summarization is unavailable. Please make sure Ollama is running and the configured model is installed.");
        }
    }
}
