# 🏫 ACADEMIA PRO: Academic Timetable Management System

ACADEMIA PRO is a state-of-the-art academic timetable management platform designed for modern educational institutions. It features a premium, achromatic-inspired vibrant UI with robust backend logic for real-time schedule management, teacher-centric views, and comprehensive change tracking.

## ✨ Key Features

- **Premium UI/UX**: High-end dashboard with card-based grid layouts, buoyant hover animations, and a sophisticated dark-mode sidebar.
- **Teacher Portal**: Personalized timetable views aggregated across all classes for individual instructors.
- **Master Dashboard**: Role-based access control (RBAC) with secure administrator controls for global academic settings.
- **Advanced Scheduling**: One-click class swaps, real-time subject/teacher editing, and automated conflict prevention.
- **Audit Logging**: Comprehensive history tracking of every timetable modification for accountability.
- **Excel Integration**: Seamless bulk import and export capabilities via Excel (XLSX).
- **Print Optimization**: Built-in PDF generation for high-quality physical timetable distribution.

## 🚀 Tech Stack

### Backend
- **Framework**: Spring Boot 3.2.5
- **Language**: Java 17
- **Data Access**: Spring Data JPA
- **Database**: H2 (In-memory for demo, production-ready for PostgreSQL/MySQL)
- **File Handling**: Apache POI (Excel)

### Frontend
- **Framework**: React 18
- **Build Tool**: Vite
- **Styling**: Vanilla CSS (Aesthetic Premium Design System)
- **Typography**: Inter & Pretendard

## 🛠️ Getting Started

### Prerequisites
- **JDK**: Version 17 or higher
- **Node.js**: Version 18 or higher
- **Maven**: Version 3.9+

### Execution
1. **Backend**: 
   ```bash
   mvn spring-boot:run
   ```
2. **Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
3. Access the dashboard at `http://localhost:5173`.

---
© 2026 ACADEMIA PRO. All rights reserved.
