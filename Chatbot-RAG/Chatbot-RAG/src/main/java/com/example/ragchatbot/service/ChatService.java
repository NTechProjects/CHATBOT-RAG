package com.example.ragchatbot.service;

import com.example.ragchatbot.model.ChatResponse;
import com.example.ragchatbot.model.DocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service responsible for handling chat interactions using Spring AI's ChatClient.
 * This service implements Retrieval-Augmented Generation (RAG) by combining
 * document context with user queries.
 */
@Service
public class ChatService {
    
    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);
    
    private final ChatClient chatClient;
    private final EmbeddingService embeddingService;
    private final VectorStoreService vectorStoreService;
    
    @Value("${spring.ai.openai.chat.options.model:gpt-3.5-turbo}")
    private String modelName;

    @Autowired
    public ChatService(ChatClient chatClient, 
                      EmbeddingService embeddingService, 
                      VectorStoreService vectorStoreService) {
        this.chatClient = chatClient;
        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
    }

    /**
     * Processes a chat request using RAG (Retrieval-Augmented Generation).
     * 
     * @param question The user's question
     * @return ChatResponse containing the AI's answer and metadata
     */
    public ChatResponse processChatRequest(String question) {
        long startTime = System.currentTimeMillis();
        logger.info("Processing chat request: {}", question);
        
        try {
            // Step 1: Generate embedding for the question
            List<Float> questionEmbedding = embeddingService.generateEmbedding(question);
            logger.debug("Generated question embedding with {} dimensions", questionEmbedding.size());
            
            // Step 2: Find similar document chunks
            List<DocumentChunk> similarChunks = vectorStoreService.findSimilarChunks(questionEmbedding);
            logger.info("Found {} similar chunks", similarChunks.size());
            
            // Log detailed information about retrieved chunks
            logRetrievedChunks(similarChunks);
            
            // Step 3: Construct context from similar chunks
            String context = buildContextFromChunks(similarChunks);
            
            // Step 4: Generate response using RAG
            String answer = generateRagResponse(question, context);
            
            long responseTime = System.currentTimeMillis() - startTime;
            
            ChatResponse response = new ChatResponse(
                    answer,
                    modelName,
                    responseTime
            );
            
            logger.info("Generated response in {}ms", responseTime);
            return response;
            
        } catch (Exception e) {
            logger.error("Error processing chat request", e);
            throw new RuntimeException("Failed to process chat request: " + e.getMessage(), e);
        }
    }

    /**
     * Generates a response using RAG by combining document context with the user's question.
     * 
     * @param question The user's question
     * @param context The relevant document context
     * @return The AI's response
     */
    private String generateRagResponse(String question, String context) {
        // Create system message with strict instructions
        SystemMessage systemMessage = new SystemMessage(
                "You are a helpful AI assistant that answers questions based ONLY on the provided context. " +
                "IMPORTANT RULES:\n" +
                "1. Answer ONLY if the question is directly related to the provided context\n" +
                "2. If the question is NOT related to the context, respond with: 'I cannot assist with this question as it is not related to the provided context.'\n" +
                "3. Do not use any external knowledge - only use information from the provided context\n" +
                "4. Be concise and accurate in your responses\n" +
                "5. If the context is empty or insufficient, say: 'I cannot assist with this question as it is not related to the provided context.'"
        );
        
        // Create user message with context and question
        String userPrompt = String.format(
                "Context:\n%s\n\nQuestion: %s\n\nPlease answer the question based ONLY on the context provided. If the question is not related to the context, say 'I cannot assist with this question as it is not related to the provided context.'",
                context.isEmpty() ? "No relevant context available." : context,
                question
        );
        
        UserMessage userMessage = new UserMessage(userPrompt);
        
        // Create prompt with both messages
        Prompt prompt = new Prompt(List.of(systemMessage, userMessage));
        
        // Generate response using Spring AI 1.0.0 API
        String answer = chatClient.call(prompt).getResult().getOutput().getContent();
        
        logger.debug("Generated RAG response: {}", answer.substring(0, Math.min(answer.length(), 200)));
        return answer;
    }

    /**
     * Builds context string from a list of document chunks.
     * 
     * @param chunks List of document chunks
     * @return Formatted context string
     */
    private String buildContextFromChunks(List<DocumentChunk> chunks) {
        if (chunks.isEmpty()) {
            return "";
        }
        
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = chunks.get(i);
            context.append("Document chunk ").append(i + 1).append(":\n");
            context.append(chunk.getContent()).append("\n\n");
        }
        
        return context.toString().trim();
    }

    /**
     * Generates a simple response without RAG (fallback when no documents are available).
     * 
     * @param question The user's question
     * @return The AI's response
     */
    public ChatResponse processSimpleChatRequest(String question) {
        long startTime = System.currentTimeMillis();
        logger.info("Processing simple chat request: {}", question);
        
        try {
            SystemMessage systemMessage = new SystemMessage(
                    "You are a helpful AI assistant. However, no documents have been uploaded yet. " +
                    "Please inform the user that they need to upload documents first to get context-aware responses. " +
                    "Respond with: 'I cannot assist with this question. Please upload a document first to enable context-aware responses.'"
            );
            
            UserMessage userMessage = new UserMessage(question);
            Prompt prompt = new Prompt(List.of(systemMessage, userMessage));
            
            String answer = chatClient.call(prompt).getResult().getOutput().getContent();
            
            long responseTime = System.currentTimeMillis() - startTime;
            
            ChatResponse chatResponse = new ChatResponse(
                    answer,
                    modelName,
                    responseTime
            );
            
            logger.info("Generated simple response in {}ms", responseTime);
            return chatResponse;
            
        } catch (Exception e) {
            logger.error("Error processing simple chat request", e);
            throw new RuntimeException("Failed to process chat request: " + e.getMessage(), e);
        }
    }

    /**
     * Logs detailed information about retrieved chunks for debugging and monitoring.
     * 
     * @param chunks List of retrieved document chunks
     */
    private void logRetrievedChunks(List<DocumentChunk> chunks) {
        if (chunks.isEmpty()) {
            logger.warn("No chunks retrieved for the query");
            return;
        }
        
        logger.info("=== RETRIEVED CONTEXT DETAILS ===");
        logger.info("Total chunks retrieved: {}", chunks.size());
        
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = chunks.get(i);
            logger.info("--- Chunk {} ---", i + 1);
            logger.info("Source: {}", chunk.getSourceDocument());
            logger.info("Index: {}", chunk.getChunkIndex());
            logger.info("Similarity Score: {}", chunk.getSimilarityScore());
            logger.info("Content Length: {} characters", chunk.getContent().length());
            logger.info("Content Preview: {}", 
                chunk.getContent().substring(0, Math.min(chunk.getContent().length(), 200)) + 
                (chunk.getContent().length() > 200 ? "..." : ""));
            logger.info("Full Content: {}", chunk.getContent());
            logger.info("--- End Chunk {} ---", i + 1);
        }
        
        logger.info("=== END RETRIEVED CONTEXT ===");
    }

    /**
     * Checks if the vector store has any documents loaded.
     * 
     * @return true if documents are available, false otherwise
     */
    public boolean hasDocuments() {
        return vectorStoreService.getChunkCount() > 0;
    }
} 