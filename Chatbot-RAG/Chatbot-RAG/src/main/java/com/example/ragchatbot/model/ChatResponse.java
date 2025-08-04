package com.example.ragchatbot.model;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Response model for chat interactions.
 * Contains the AI's response and metadata about the RAG process.
 */
@Schema(description = "AI chat response with metadata")
public class ChatResponse {
    @Schema(description = "The AI's answer to the question", example = "Based on the document content, the main topic is...")
    private String answer;
    
    @Schema(description = "The AI model used for generation", example = "gpt-3.5-turbo")
    private String modelUsed;
    
    @Schema(description = "Response time in milliseconds", example = "1250")
    private long responseTimeMs;

    public ChatResponse() {}

    public ChatResponse(String answer, String modelUsed, long responseTimeMs) {
        this.answer = answer;
        this.modelUsed = modelUsed;
        this.responseTimeMs = responseTimeMs;
    }

    // Getters and Setters
    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }



    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public long getResponseTimeMs() {
        return responseTimeMs;
    }

    public void setResponseTimeMs(long responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    @Override
    public String toString() {
        return "ChatResponse{" +
                "answer='" + answer + '\'' +
                ", modelUsed='" + modelUsed + '\'' +
                ", responseTimeMs=" + responseTimeMs +
                '}';
    }
} 