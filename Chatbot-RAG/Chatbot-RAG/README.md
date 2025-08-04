# RAG Chatbot with Spring Boot and Spring AI

A Retrieval-Augmented Generation (RAG) chatbot built with Spring Boot 3.2+ and Spring AI. This application allows you to upload PDF documents and chat with an AI that can answer questions based on the content of those documents.

## Features

- ✅ PDF document upload and text extraction using Apache PDFBox
- ✅ Text chunking with configurable chunk size and overlap
- ✅ OpenAI embeddings generation using Spring AI
- ✅ In-memory vector store with cosine similarity search
- ✅ RAG-powered chat using OpenAI GPT models
- ✅ RESTful API endpoints
- ✅ Comprehensive error handling and logging
- ✅ Health check and statistics endpoints

## Prerequisites

- Java 17 or higher
- Maven 3.6+
- OpenAI API key

## Setup

### 1. Build and Run

bash
# Build the project
mvn clean compile

# Run the application
mvn spring-boot:run


The application will start on http://localhost:8080/swagger-ui/index.html#/