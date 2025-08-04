package com.example.ragchatbot.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Request model for chat interactions.
 * Contains the user's question to be processed by the RAG system.
 */
@Schema(description = "Chat request containing the user's question")
public class ChatRequest {
    
    @Schema(description = "The question to ask the AI", example = "What is the main topic of the document?")
    @NotBlank(message = "Question cannot be empty")
    private String question;

    public ChatRequest() {}

    public ChatRequest(String question) {
        this.question = question;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    @Override
    public String toString() {
        return "ChatRequest{" +
                "question='" + question + '\'' +
                '}';
    }
} 