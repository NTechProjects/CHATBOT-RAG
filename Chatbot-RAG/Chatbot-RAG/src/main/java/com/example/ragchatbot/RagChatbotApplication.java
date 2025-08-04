package com.example.ragchatbot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main Spring Boot application class for the RAG Chatbot.
 * This application provides a REST API for uploading PDF documents
 * and chatting with an AI model using Retrieval-Augmented Generation (RAG).
 */
@SpringBootApplication
public class RagChatbotApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagChatbotApplication.class, args);
    }
} 