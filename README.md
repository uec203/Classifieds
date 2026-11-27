# ReMart AI — React + Java Spring Boot Edition

This is a **completely separate project** built with **React (Vite + TypeScript)** on the frontend and **Java 17 + Spring Boot 3 (Maven)** on the backend. Your original Astro/Cloudflare project in `d:\ECommerece` was not modified.

## Project Structure
- `backend/` — Spring Boot 3 REST API, JPA/Hibernate, H2 file-backed database (`./data/remart`), Gemini AI integration (`gemini-3.1-flash-lite` free tier -> `gemini-2.5-flash` paid failover), local `/cdn` image uploads.
- `frontend/` — React 18 + TypeScript + Vite SPA with Vite proxy to `http://localhost:8080`.

## How to Run

### 1. Start the Java Spring Boot Backend (Port 8080)
```powershell
cd d:\ECommerece\remart-springboot-react\backend
$env:GEMINI_API_KEY="your_gemini_key"
mvn spring-boot:run
```
*(Or open `backend/` in IntelliJ IDEA / Eclipse / VS Code and run `ReMartApplication.java`.)*

### 2. Start the React Frontend (Port 5173)
```powershell
cd d:\ECommerece\remart-springboot-react\frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser!
