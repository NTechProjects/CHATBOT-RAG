package com.example.ragchatbot.model;

import java.util.List;

/**
 * Represents a chunk of text from a document with its associated embedding.
 * This class is used to store document segments in the in-memory vector store.
 */
public class DocumentChunk {
    private String id;
    private String content;
    private List<Float> embedding;
    private String sourceDocument;
    private int chunkIndex;
    private Double similarityScore; // For storing similarity score during retrieval

    public DocumentChunk() {}

    public DocumentChunk(String id, String content, List<Float> embedding, String sourceDocument, int chunkIndex) {
        this.id = id;
        this.content = content;
        this.embedding = embedding;
        this.sourceDocument = sourceDocument;
        this.chunkIndex = chunkIndex;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<Float> getEmbedding() {
        return embedding;
    }

    public void setEmbedding(List<Float> embedding) {
        this.embedding = embedding;
    }

    public String getSourceDocument() {
        return sourceDocument;
    }

    public void setSourceDocument(String sourceDocument) {
        this.sourceDocument = sourceDocument;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    public void setChunkIndex(int chunkIndex) {
        this.chunkIndex = chunkIndex;
    }

    public Double getSimilarityScore() {
        return similarityScore;
    }

    public void setSimilarityScore(Double similarityScore) {
        this.similarityScore = similarityScore;
    }

    @Override
    public String toString() {
        return "DocumentChunk{" +
                "id='" + id + '\'' +
                ", content='" + content.substring(0, Math.min(content.length(), 100)) + "...'" +
                ", embeddingSize=" + (embedding != null ? embedding.size() : 0) +
                ", sourceDocument='" + sourceDocument + '\'' +
                ", chunkIndex=" + chunkIndex +
                '}';
    }
} 