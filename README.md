# ReMart AI — React + Java Spring Boot Edition

This is a **completely separate project** built with **React (Vite + TypeScript)** on the frontend and **Java 17 + Spring Boot 3 (Maven)** on the backend.

## Project Structure
- `backend/` — Spring Boot 3 REST API, JPA/Hibernate, H2 file-backed database (`./data/remart`), Gemini AI integration.
- `frontend/` — React 18 + TypeScript + Vite SPA with Vite proxy to `http://localhost:8080`.

## Screenshots

### Screenshot 1

![Screenshot 2026-11-26 190010](images/Screenshot%202026-11-26%20190010.png)

### Screenshot 2

![Screenshot 2026-11-26 190030](images/Screenshot%202026-11-26%20190030.png)

### Screenshot 3

![Screenshot 2026-11-26 190126](images/Screenshot%202026-11-26%20190126.png)

### Screenshot 4

![Screenshot 2026-11-26 190513](images/Screenshot%202026-11-26%20190513.png)

### Screenshot 5

![Screenshot 2026-11-26 190642](images/Screenshot%202026-11-26%20190642.png)

### Screenshot 6

![Screenshot 2026-11-26 193214](images/Screenshot%202026-11-26%20193214.png)

### Screenshot 7

![Screenshot 2026-11-26 193225](images/Screenshot%202026-11-26%20193225.png)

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
