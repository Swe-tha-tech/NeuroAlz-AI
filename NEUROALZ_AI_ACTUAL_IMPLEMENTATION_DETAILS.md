# NEUROALZ AI – ACTUAL IMPLEMENTATION DETAILS & REVERSE ENGINEERING REPORT

**Project Title:** NEUROALZ AI – AI-Powered Memory Assistance and Caregiver Support System for Alzheimer’s Patients  
**Investigation Date:** November 2026  
**Document Purpose:** Definitive, code-verified technical documentation of the actual implemented architecture, components, database structures, AI integrations, and limitations for an academic Reverse Engineering Project Report.

---

## Executive Summary & System Overview

NeuroAlz AI is a specialized assistive healthcare web application built using **Java 21**, **Spring Boot 4.1.0**, **Spring Data JPA**, **Thymeleaf**, and **MySQL 8.0**. It is engineered to assist Alzheimer's patients with memory retention, daily routines, acquaintance recognition, and safety, while enabling caregivers to monitor patients, review activity timelines, manage prescriptions, configure geofences, and receive alerts.

### High-Level Architectural Pattern
- **Server Architecture:** Classical Model-View-Controller (MVC) and RESTful API hybrid architecture.
- **Presentation Layer:** Server-Side Rendered (SSR) HTML5 views using Spring Boot Thymeleaf, styled with custom Vanilla CSS3, with client-side JavaScript executing in-browser Web Audio, Geolocation, and Computer Vision (TensorFlow.js / Face-API.js).
- **Security & Session Architecture:** Spring Security filter chain configured to permit all requests; custom `AuthInterceptor` and controller-level session inspections enforce role boundaries (`PATIENT` vs. `CAREGIVER`) via `jakarta.servlet.http.HttpSession`.
- **Edge Artificial Intelligence:** 
  1. *Speech Recognition:* Offline CPU inference via native `whisper.cpp` (`whisper-bin/main.exe`) using OpenAI's Whisper Base English model (`ggml-base.en.bin`), with audio resampled by FFmpeg (`tools/ffmpeg/ffmpeg.exe`).
  2. *Dialogue Summarisation:* Offline LLM inference using a local Ollama daemon (`http://localhost:11434`) hosting Meta's `llama3.2:1b`.
  3. *Facial Recognition:* Client-side in-browser convolutional neural networks (`face-api.js` utilizing SSD MobileNet v1, 68-point facial landmarks, and ResNet-34 embeddings).
- **Persistence Layer:** MySQL relational database accessed via Spring Data JPA with Hibernate DDL auto-update (`spring.jpa.hibernate.ddl-auto=update`).

---

## Module 1: Authentication and Registration

### 1. Purpose
Provides secure registration, credential storage, role classification (`PATIENT` or `CAREGIVER`), password hashing, and session management for users accessing NeuroAlz AI.

### 2. Actual Implementation
- **Registration:** Users provide full name, email, optional phone, account role (`PATIENT` or `CAREGIVER`), and password. Passwords must match a confirmation field.
- **Password Security:** Raw passwords are encrypted using `org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder` before database persistence.
- **Patient Code Generation:** When registering as a `PATIENT`, the system randomly generates a unique 7-character code in the format `PAT` + 4-digit number (e.g., `PAT4821`). This code is stored in `users.patient_code` and serves as the pairing key for caregivers.
- **Login:** Users submit email and password via a standard HTML form. `UserService.authenticateUser()` verifies credentials using `passwordEncoder.matches(rawPassword, user.getPassword())`.
- **Session Lifecycle:** Upon successful login, user details are written to the `HttpSession`:
  - `session.setAttribute("userId", user.getId())`
  - `session.setAttribute("role", user.getRole())`
  - `session.setAttribute("fullName", user.getFullName())`
- **Activity Auditing:** Patient logins and logouts trigger audit entries into `activity_logs` (`ActivityType.LOGIN` and `ActivityType.LOGOUT`).
- **Access Control Enforcement:**
  - `SecurityConfig.java` disables CSRF (`csrf.disable()`) and permits all HTTP traffic (`anyRequest().permitAll()`).
  - `AuthInterceptor.java` intercepts URIs matching `/patient/**` and `/caregiver/**`:
    - If `userId` is absent in `HttpSession`, redirects to `/login`.
    - If a non-patient accesses `/patient/**`, redirects to `/caregiver/dashboard`.
    - If a non-caregiver accesses `/caregiver/**`, redirects to `/patient/dashboard`.

### 3. Technologies Used
- Spring MVC (`@Controller`, `@GetMapping`, `@PostMapping`)
- Spring Security (`BCryptPasswordEncoder`, `PasswordEncoder`)
- Jakarta Servlet API (`HttpSession`, `HttpServletRequest`, `HttpServletResponse`)
- Spring Data JPA (`UserRepository`)
- Thymeleaf (`register.html`, `login.html`)

### 4. Important Source Files
- `backend/src/main/java/com/neuroalz/controller/AuthController.java`
- `backend/src/main/java/com/neuroalz/config/SecurityConfig.java`
- `backend/src/main/java/com/neuroalz/config/AuthInterceptor.java`
- `backend/src/main/java/com/neuroalz/config/WebConfig.java`
- `backend/src/main/java/com/neuroalz/service/UserService.java`
- `backend/src/main/java/com/neuroalz/entity/User.java`
- `backend/src/main/java/com/neuroalz/repository/UserRepository.java`
- `backend/src/main/resources/templates/register.html`
- `backend/src/main/resources/templates/login.html`

### 5. Working Process (Step by Step)
1. User accesses `GET /register`. `AuthController.showRegistrationForm()` binds an empty `User` entity to `register.html`.
2. User selects role `PATIENT` or `CAREGIVER`, fills details, and submits `POST /register`.
3. `AuthController.registerUser()` confirms password matching and checks `userRepository.findByEmail(email)`.
4. `UserService.registerUser()` encodes the password with BCrypt. If `role.equals("PATIENT")`, `generateUniquePatientCode()` loops until an unused `PATxxxx` code is found. The entity is saved to MySQL.
5. User accesses `GET /login` and posts credentials to `POST /login`.
6. `UserService.authenticateUser()` loads the user by email, tests the BCrypt hash, and returns the entity.
7. `AuthController` initializes session variables. If `role` is `PATIENT`, it logs a login event and redirects to `/patient/dashboard`; otherwise, it redirects to `/caregiver/dashboard`.
8. User accesses `GET /logout`. The controller logs `ActivityType.LOGOUT`, invokes `session.invalidate()`, and redirects to root `/`.

### 6. Database Interaction
- **Table:** `users`
- **Columns Accessed:** `id`, `full_name`, `email`, `phone`, `password`, `role`, `patient_code`, `created_at`.
- **Queries:** `findByEmail(email)`, `findByPatientCode(code)`, `findById(id)`.

### 7. API / Web Endpoints
- `GET /register` – Displays registration page.
- `POST /register` – Processes registration form.
- `GET /login` – Displays login page.
- `POST /login` – Authenticates user credentials.
- `GET /logout` – Invalidates session.

### 8. Current Implementation Status
- **Status:** **Fully Implemented**.
- Core registration, authentication, BCrypt encryption, patient code generation, session-based routing, and audit logging function as intended.

### 9. Limitations or Issues
- CSRF protection is explicitly disabled (`csrf.disable()`) in `SecurityConfig.java`.
- No account recovery, email verification, or password-reset mechanisms are implemented.
- Password complexity requirements (e.g., symbols, numbers) are enforced only minimally on the client side without regex validation in `UserService.java`.

---

## Module 2: Patient Dashboard & Navigation Hub

### 2.1 Purpose
Serves as the primary assistive hub for Alzheimer's patients, presenting high-contrast, simplified navigation to cognitive tools, daily reminders, acquainted people, memory games, and personal progress.

### 2.2 Actual Implementation
- **Dashboard View:** Rendered via `DashboardController.patientDashboard()`. Injects `userId`, `patientCode`, and `fullName` into the Thymeleaf template.
- **Navigation Shortcuts:** Links to:
  - People / Face Recognition (`/patient/people`)
  - Voice Conversation Memory (`/patient/family-album` or individual person profiles)
  - Memory Mind Games (`/patient/mind-games`)
  - Daily Medications & Reminders (`/patient/reminders` or `/patient/medications`)
  - Personal Progress & Clinical Adherence (`/patient/progress`)
  - In-App Notifications (`/patient/notifications`)
  - Profile Management (`/patient/profile`)
- **Patient Profile Editing:** `GET /patient/profile` and `POST /patient/profile` allow the patient to modify their `fullName` and `phone`. Sensitive fields (`email`, `role`, `patientCode`, `password`) are strictly unmodifiable.
- **Progress Tracking View (`/patient/progress`):** Calculates real-time clinical metrics:
  - Queries `MedicationLogRepository` to compute doses taken, skipped, and missed, deriving an adherence percentage:
    $$\text{Adherence \%} = \frac{\text{Taken}}{\text{Taken} + \text{Skipped} + \text{Missed}} \times 100$$
  - Queries `ActivityLogRepository` for the patient's top 50 activities to calculate `gamesPlayedCount` (`ActivityType.MEMORY_GAME_PLAYED`).

### 2.3 Technologies Used
- Spring MVC (`DashboardController`)
- Thymeleaf Templating (`templates/patient/dashboard.html`, `templates/patient/progress.html`, `templates/patient/profile.html`)
- CSS3 Design System (`dashboard.css`, `style.css`)

### 2.4 Important Source Files
- `backend/src/main/java/com/neuroalz/controller/DashboardController.java`
- `backend/src/main/resources/templates/patient/dashboard.html`
- `backend/src/main/resources/templates/patient/progress.html`
- `backend/src/main/resources/templates/patient/profile.html`

### 2.5 Working Process (Step by Step)
1. Patient logs in and is redirected to `/patient/dashboard`.
2. `DashboardController.patientDashboard()` reads `userId` from `HttpSession`, retrieves the `User` entity, and passes `patientCode` and `fullName` to the view.
3. The patient clicks on any module card (e.g., Mind Games, Reminders, or Progress).
4. If `/patient/progress` is requested, the controller executes derived JPA queries across `medication_logs` and `activity_logs`, computes adherence percentages in memory, and renders the progress metrics.

### 2.6 Database Interaction
- **Tables:** `users`, `medication_logs`, `activity_logs`.
- **Methods:** `medicationLogRepository.findByPatientOrderByScheduledDateDescScheduledTimeDesc()`, `activityLogRepository.findTop50ByPatientOrderByCreatedAtDesc()`.

### 2.7 API / Web Endpoints
- `GET /patient/dashboard` – Renders patient home dashboard.
- `GET /patient/progress` – Renders adherence and game statistics.
- `GET /patient/profile` – Renders profile view.
- `POST /patient/profile` – Updates permitted profile fields (`fullName`, `phone`).

### 2.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 2.9 Limitations or Issues
- The patient dashboard itself does not make background AJAX polling requests for live updates; it relies on standard page navigation or explicit page refreshes.

---

## Module 3: Caregiver Dashboard & Oversight Hub

### 3.1 Purpose
Provides caregivers with a centralized command center to monitor all linked patients, check real-time safety statuses, view pending acquaintance approvals, inspect adherence metrics, and generate clinical reports.

### 3.2 Actual Implementation
- **Dashboard View:** Rendered via `DashboardController.caregiverDashboard()`.
- **Multi-Patient Aggregation:** Retrieves all linked patients via `PatientCaregiverService.getPatientsForCaregiver(caregiver)`.
- **Real-Time Badge Counts:**
  - `patientCount`: Total patients linked to this caregiver.
  - `pendingPeopleCount`: Pending acquaintance approvals awaiting caregiver review via `PersonService.countPendingPeopleForPatients(patients)`.
  - `unreadNotificationCount`: Unread alerts via `NotificationService.getUnreadCount(caregiver)`.
- **Linked Patients Directory (`/caregiver/patients` & `/api/caregiver/patients`):**
  - Serves an overview of all linked patients with their unique patient code and latest recorded activity timestamp from `activity_logs`.
- **Comprehensive Patient Clinical Report (`/caregiver/reports` & `/api/caregiver/reports`):**
  - `CaregiverReportController` and `ReportService.generateReport()` produce a detailed report for 7-day, 30-day, or custom date ranges covering:
    1. Overall medication adherence percentage, count of doses taken/skipped/missed.
    2. Total cognitive memory games played.
    3. Total voice conversation memories processed.
    4. Geofence safety status and total boundary breach alerts.
    5. Chronological audit log of clinical activities.

### 3.3 Technologies Used
- Spring MVC & REST Controllers (`DashboardController`, `CaregiverApiController`, `CaregiverReportController`)
- Spring Data JPA (`PatientCaregiverRepository`, `ActivityLogRepository`, `NotificationRepository`)
- Thymeleaf SSR (`caregiver/dashboard.html`, `caregiver/patients.html`, `caregiver/reports.html`)

### 3.4 Important Source Files
- `backend/src/main/java/com/neuroalz/controller/DashboardController.java`
- `backend/src/main/java/com/neuroalz/controller/CaregiverApiController.java`
- `backend/src/main/java/com/neuroalz/controller/CaregiverReportController.java`
- `backend/src/main/java/com/neuroalz/service/ReportService.java`
- `backend/src/main/java/com/neuroalz/dto/PatientReportDto.java`
- `backend/src/main/java/com/neuroalz/dto/CaregiverPatientDto.java`
- `backend/src/main/resources/templates/caregiver/dashboard.html`
- `backend/src/main/resources/templates/caregiver/patients.html`
- `backend/src/main/resources/templates/caregiver/reports.html`

### 3.5 Working Process (Step by Step)
1. Caregiver logs in and navigates to `/caregiver/dashboard`.
2. `DashboardController` retrieves the caregiver's `userId` from session.
3. Controller queries `patient_caregiver` junction table to find all associated patients.
4. It counts pending acquaintance requests (`people.status = 'PENDING'`) and unread notifications, passing these counts to the dashboard counters.
5. In `/caregiver/patients`, the frontend fetches `/api/caregiver/patients`, displaying patient name, patient code, and last active timestamp.
6. In `/caregiver/reports`, `ReportService` queries `medication_logs`, `safety_alerts`, `conversation_memories`, and `activity_logs` filtered by the selected date window, compiling them into a `PatientReportDto`.

### 3.6 Database Interaction
- **Tables:** `users`, `patient_caregiver`, `people`, `notifications`, `medication_logs`, `activity_logs`, `safety_alerts`, `conversation_memories`.

### 3.7 API / Web Endpoints
- `GET /caregiver/dashboard` – Renders caregiver dashboard view.
- `GET /caregiver/patients` – Renders linked patient directory page.
- `GET /api/caregiver/patients` – Returns JSON list of linked patients with last activity metadata.
- `GET /caregiver/reports` – Renders clinical report generation view.
- `GET /api/caregiver/reports` – Returns JSON formatted `PatientReportDto`.

### 3.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 3.9 Limitations or Issues
- The dashboard metrics update upon page load; there is no WebSocket or Server-Sent Events (SSE) connection pushing instantaneous updates without a page refresh or manual interval fetch.

---

## Module 4: Patient-Caregiver Linking & Isolation Guard

### 4.1 Purpose
Enables a caregiver to bind their account to one or more patients using a secure patient code, while strictly enforcing cross-tenant authorization so caregivers cannot inspect or tamper with unrelated patients.

### 4.2 Actual Implementation
- **Linking Mechanism:** Implemented in `CaregiverController.java` and `PatientCaregiverService.java`.
- **Verification Logic:**
  1. Caregiver navigates to `/caregiver/link-patient` and submits the patient's unique code (`PATxxxx`).
  2. `CaregiverController.linkPatient()` looks up the patient in `users` via `userService.findByPatientCode(cleanPatientCode)`.
  3. Verifies that the resolved user possesses the role `PATIENT`.
  4. Checks `patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)`. If already linked, rejects the request.
  5. Instantiates a `PatientCaregiver` entity and persists it.
- **Tenant Isolation Enforcement:**
  - Every controller endpoint accessing patient data (medications, locations, photos, conversations, reports) validates that either:
    - The requesting session user is the patient themselves (`userId.equals(patientId)`), OR
    - The requesting session user is a caregiver linked via `patientCaregiverRepository.existsByPatientAndCaregiver(patient, caregiver)`.
  - If neither condition holds, the endpoint immediately aborts with `HTTP 403 FORBIDDEN`.

### 4.3 Technologies Used
- Spring Data JPA (`PatientCaregiverRepository`)
- Spring MVC (`CaregiverController`)
- Jakarta Persistence (`@Entity`, `@Table(name = "patient_caregiver")`)

### 4.4 Important Source Files
- `backend/src/main/java/com/neuroalz/controller/CaregiverController.java`
- `backend/src/main/java/com/neuroalz/service/PatientCaregiverService.java`
- `backend/src/main/java/com/neuroalz/entity/PatientCaregiver.java`
- `backend/src/main/java/com/neuroalz/repository/PatientCaregiverRepository.java`
- `backend/src/main/resources/templates/caregiver/link-patient.html`

### 4.5 Working Process (Step by Step)
1. Patient views their patient code on their dashboard (e.g. `PAT8921`) and shares it with their caregiver.
2. Caregiver opens `GET /caregiver/link-patient`.
3. Caregiver enters `PAT8921` and submits `POST /caregiver/link-patient`.
4. `CaregiverController` sanitizes input, calls `userService.findByPatientCode("PAT8921")`, verifies the user exists and has `role == "PATIENT"`.
5. `PatientCaregiverService.linkPatientToCaregiver()` checks for duplicate links and inserts a new row into `patient_caregiver`.
6. Success flash message is displayed, and the patient now appears in the caregiver's patient directory and selector dropdowns.

### 4.6 Database Interaction
- **Table:** `patient_caregiver`
- **Schema:**
  - `id` (BIGINT, PK, AUTO_INCREMENT)
  - `patient_id` (BIGINT, FK -> `users.id`, ON DELETE CASCADE)
  - `caregiver_id` (BIGINT, FK -> `users.id`, ON DELETE CASCADE)
  - `created_at` (DATETIME)
  - Unique Constraint: `(patient_id, caregiver_id)`

### 4.7 API / Web Endpoints
- `GET /caregiver/link-patient` – Renders linking form.
- `POST /caregiver/link-patient` – Processes patient code submission.

### 4.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 4.9 Limitations or Issues
- Linking is one-way: once the caregiver enters the code, the link is created immediately without requiring an interactive approval click from the patient.
- There is currently no web UI button allowing a patient or caregiver to unlink an existing relationship without manual database intervention.

---

## Module 5: Family Album & Acquaintance Directory

### 5.1 Purpose
Enables patients and caregivers to curate reference photos, family memories, relationships, and acquaintance profiles to reinforce facial and contextual recognition.

### 5.2 Actual Implementation
The codebase implements two distinct but complementary directory systems:
1. **Curated Family Album (`FamilyMember` & `FamilyAlbumController`):**
   - Focuses on cherished family photos, relationship descriptions, and long-form memories (`memories`).
2. **Acquaintance & Face Recognition Directory (`Person` & `PersonApiController`):**
   - Focuses on acquaintances, date of birth, contact details, notes, cumulative AI memory summaries (`main_summary`), and facial recognition descriptors (`FaceReference`).
- **Image Upload Pipeline:**
  - Handled via `MultipartFile` in `FamilyAlbumController` and `PersonApiController`.
  - Validates MIME types against `ALLOWED_IMAGE_TYPES`: `image/jpeg`, `image/jpg`, `image/png`, `image/webp`.
  - Enforces a 5 MB file size limit in code (in addition to Spring's 10 MB limit).
  - Generates a cryptographically random filename using `UUID.randomUUID().toString() + extension`.
  - Saves file to the disk path configured by `${file.upload-dir}` (`uploads/family-photos/`).
  - When an image is replaced or the profile deleted, old image files are purged using `Files.deleteIfExists()`, with path normalization preventing directory traversal attacks.
- **Caregiver Approval Workflow (`CaregiverPersonApiController`):**
  - If a patient creates an acquaintance profile via `POST /api/people`, its status is initialized as `PersonStatus.PENDING`.
  - Caregivers review pending profiles at `/caregiver/people-approval` and call `POST /api/caregiver/people/{id}/approve` or `/reject`.
  - When approved (`PersonStatus.VERIFIED`), `FaceReferenceService.prepareFaceReference()` creates a corresponding record in `face_references` so the face recognition scanner can load the portrait.

### 5.3 Technologies Used
- Spring Boot REST Controller (`FamilyAlbumController`, `PersonApiController`, `CaregiverPersonApiController`)
- Spring Data JPA (`FamilyMemberRepository`, `PersonRepository`, `FaceReferenceRepository`)
- Java NIO (`java.nio.file.Files`, `java.nio.file.Path`, `java.nio.file.Paths`)
- Thymeleaf Views (`patient/family-album.html`, `caregiver/family-album.html`, `patient/people.html`, `caregiver/people-approval.html`)

### 5.4 Important Source Files
- `backend/src/main/java/com/neuroalz/controller/FamilyAlbumController.java`
- `backend/src/main/java/com/neuroalz/controller/PersonApiController.java`
- `backend/src/main/java/com/neuroalz/controller/CaregiverPersonApiController.java`
- `backend/src/main/java/com/neuroalz/service/FamilyMemberService.java`
- `backend/src/main/java/com/neuroalz/service/PersonService.java`
- `backend/src/main/java/com/neuroalz/service/FaceReferenceService.java`
- `backend/src/main/java/com/neuroalz/entity/FamilyMember.java`
- `backend/src/main/java/com/neuroalz/entity/Person.java`
- `backend/src/main/java/com/neuroalz/entity/FaceReference.java`
- `backend/src/main/resources/templates/patient/family-album.html`
- `backend/src/main/resources/templates/caregiver/family-album.html`
- `backend/src/main/resources/templates/patient/people.html`
- `backend/src/main/resources/templates/caregiver/people-approval.html`

### 5.5 Working Process (Step by Step)
1. User submits multipart form data containing `patientId`, `name`, `relation`, `description`, `memories`, and `image` file.
2. `FamilyAlbumController.createFamilyMember()` validates MIME type, generates a UUID filename, and copies the stream to `uploads/family-photos/<uuid>.jpg`.
3. Entity is persisted in MySQL. If the uploader was a patient, `ActivityType.FAMILY_PHOTO_ADDED` is logged.
4. When viewing `/patient/family-album`, the page fetches `GET /api/family-members/patient/{id}`, mapping records to HTML cards displaying photo, relation, and stories.
5. In `PersonApiController`, adding a person sets status to `PENDING`. The caregiver navigates to `/caregiver/people-approval`, clicks "Approve", and the status transitions to `VERIFIED`, triggering notification creation and face reference extraction.

### 5.6 Database Interaction
- **Tables:** `family_members`, `people`, `face_references`.
- **Relationships:**
  - `family_members.patient_id` -> `users.id` (Many-to-One)
  - `people.patient_id` -> `users.id` (Many-to-One)
  - `face_references.person_id` -> `people.id` (One-to-One, Unique)

### 5.7 API Endpoints
- `GET /api/family-members/patient/{patientId}` – Retrieves all album entries.
- `POST /api/family-members` – Creates a new family album photo entry.
- `PUT /api/family-members/{id}` – Updates an album entry.
- `DELETE /api/family-members/{id}` – Deletes album entry and purges image file.
- `GET /api/people/patient/{patientId}` – Retrieves people directory.
- `POST /api/people` – Adds a person (creates `PENDING` status if added by patient).
- `GET /api/caregiver/people/pending` – Lists pending people for caregiver approval.
- `POST /api/caregiver/people/{id}/approve` – Approves person and creates face reference.
- `POST /api/caregiver/people/{id}/reject` – Rejects person.

### 5.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 5.9 Limitations or Issues
- Images are stored directly on the local server filesystem under `uploads/family-photos/`. In a multi-instance cloud cluster, this would require shared network storage or S3-compatible object storage.

---

## Module 6: Speech-to-Text Module (Whisper & FFmpeg)

### 6.1 Purpose
Enables an Alzheimer's patient to record spoken conversations locally and transcribes the speech into text without relying on external cloud speech recognition APIs, ensuring patient privacy.

### 6.2 Actual Implementation
- **Frontend Recording:**
  - Handled in `conversation-memory.html` using the browser's HTML5 `MediaRecorder` API.
  - Negotiates audio MIME types in order of browser preference:
    `audio/webm;codecs=opus`, `audio/webm`, `audio/mp4`, `audio/ogg;codecs=opus`.
  - Captures audio chunks in memory and sends them as a `Blob` via `multipart/form-data` to `POST /patient/conversation/{familyMemberId}/audio` or `POST /patient/person-conversation/{personId}/audio`.
- **Backend Audio Staging:**
  - `PatientConversationController` saves the uploaded stream into `uploads/conversations/<uuid>.webm`.
  - Creates a `ConversationMemory` record linking patient and acquaintance.
- **Audio Preprocessing via FFmpeg:**
  - Whisper models require raw 16,000 Hz, 1-channel (mono), 16-bit little-endian PCM WAV audio.
  - `SpeechToTextService.java` checks for FFmpeg at:
    1. System environment variable `FFMPEG_PATH`.
    2. Local project directory: `tools/ffmpeg/ffmpeg.exe`.
  - Executes FFmpeg via Java `ProcessBuilder`:
    ```bash
    ffmpeg.exe -y -i uploads/conversations/<uuid>.webm -ar 16000 -ac 1 -c:a pcm_s16le uploads/conversations/<uuid>.webm.wav
    ```
- **Speech-to-Text Inference via Whisper.cpp:**
  - Checks for Whisper CLI executable at `whisper-bin/main.exe`.
  - Checks for model binary at `ggml-base.en.bin` (OpenAI Whisper Base English model, ~148 MB).
  - Executes Whisper inference via Java `ProcessBuilder`:
    ```bash
    whisper-bin/main.exe -m ggml-base.en.bin -f uploads/conversations/<uuid>.webm.wav -otxt
    ```
  - Reads output text file `uploads/conversations/<uuid>.webm.wav.txt`.
  - Strips timestamp tokens `[00:00:00.000 --> 00:00:05.000]` using regex `.replaceAll("\\[.*?\\]", "").replaceAll("\\(.*?\\)", "").trim()`.
  - Deletes transient `.wav` and `.wav.txt` files, retaining the original `.webm` audio and saving the transcript into `conversation_memories.transcription`.

### 6.3 Technologies Used
- HTML5 Media Streams & `MediaRecorder` API
- FFmpeg (Windows x64 command-line multimedia processor)
- Whisper.cpp (`main.exe`, C/C++ port of OpenAI Whisper)
- OpenAI Whisper Base English model (`ggml-base.en.bin`)
- Java `ProcessBuilder` & Spring Boot Service (`SpeechToTextService`)

### 6.4 Important Source Files
- `backend/src/main/java/com/neuroalz/service/SpeechToTextService.java`
- `backend/src/main/java/com/neuroalz/controller/PatientConversationController.java`
- `backend/src/main/java/com/neuroalz/entity/ConversationMemory.java`
- `backend/src/main/resources/templates/patient/conversation-memory.html`
- External binaries: `backend/tools/ffmpeg/ffmpeg.exe`, `backend/whisper-bin/main.exe`, `backend/ggml-base.en.bin`.

### 6.5 Working Process (Step by Step)
```
[Patient Microphone]
        |  (WebM / Opus via MediaRecorder)
        v
[POST /patient/person-conversation/{id}/audio]
        |  (Saves uploads/conversations/<uuid>.webm)
        v
[POST /patient/conversation/{id}/process]
        |
        +---> [FFmpeg Executable]
        |        Command: ffmpeg -y -i input.webm -ar 16000 -ac 1 -c:a pcm_s16le temp.wav
        |        Produces: 16kHz Mono 16-bit PCM WAV
        |
        +---> [Whisper.cpp Executable (main.exe)]
        |        Command: main.exe -m ggml-base.en.bin -f temp.wav -otxt
        |        Produces: temp.wav.txt with raw transcription
        |
        +---> [Cleanup & Persistence]
                 Removes temp.wav and temp.wav.txt
                 Saves transcript to conversation_memories.transcription
```

### 6.6 Database Interaction
- **Table:** `conversation_memories`
- **Columns Written:** `transcription`, `audio_filename`, `patient_id`, `person_id` / `family_member_id`, `created_at`.

### 6.7 API Endpoints
- `POST /patient/conversation/{familyMemberId}/audio` – Uploads audio for family member.
- `POST /patient/person-conversation/{personId}/audio` – Uploads audio for acquaintance.
- `POST /patient/conversation/{memoryId}/process` – Executes FFmpeg transcoding, Whisper transcription, and Ollama summarization.

### 6.8 Current Implementation Status
- **Status:** **Fully Implemented**.
- Works in live production when `ffmpeg.exe`, `whisper-bin/main.exe`, and `ggml-base.en.bin` are installed.
- In environments where speech binaries are omitted, the controller provides a functional **Demo Mode** (`POST /patient/person-conversation/{personId}/demo`), allowing simulated transcripts to test downstream LLM summarization.

### 6.9 Limitations or Issues
- Microphone recording requires a secure browser context (HTTPS or localhost). Modern mobile browsers block microphone access over plain HTTP.
- Transcoding and transcription run synchronously on the HTTP request thread (`Process.waitFor()`). For long audio recordings (> 2 minutes), this can cause HTTP request timeouts; an asynchronous worker queue (e.g. Spring `@Async` or message queue) would be preferred in large-scale deployments.

---

## Module 7: AI Conversation Summarisation (Ollama & Llama 3.2)

### 7.1 Purpose
Distills transcribed conversation text into concise, factual memory bullets, stripping pleasantries and filler, and updates the acquaintance's cumulative profile memory.

### 7.2 Actual Implementation
- **Local LLM Engine:** Integrates with an **Ollama** service instance running on the host system at `http://localhost:11434/api/generate`.
- **Model Configuration:** Configured in `ConversationSummaryService.java` as:
  ```java
  private final String OLLAMA_URL = "http://localhost:11434/api/generate";
  private final String MODEL_NAME = "llama3.2:1b";
  ```
- **Prompt Construction:**
  - *Fact Extraction Prompt (`extractFactsAndSummarize`):*
    ```
    You are an AI assistant. Extract only important factual memory items from the following new conversation transcription.
    Transcription: [transcription text]
    Ignore greetings, filler, ordinary meals, random comments, and irrelevant details.
    Output ONLY a JSON object with this format:
    {
      "conversationSummary": "Short 1-3 sentence summary of the current conversation",
      "importantFacts": ["fact 1", "fact 2"]
    }
    Do not include markdown or explanations.
    ```
  - *Cumulative Profile Memory Update Prompt (`combineFactsWithMainSummary`):*
    Passes the existing `person.main_summary` and appends newly extracted facts, instructing the LLM to synthesize a cohesive, updated biography without duplication.
- **Robust JSON Parsing & Retry Handler:**
  - Strips markdown code blocks (e.g. ` ```json ` ... ` ``` `).
  - Uses `com.fasterxml.jackson.databind.ObjectMapper` to deserialize into `SummaryResult`.
  - If the LLM generates invalid JSON, the service automatically retries once with an explicit warning prompt:
    `"WARNING: Your previous response was invalid JSON. You must return ONLY a raw JSON object without markdown formatting."`
- **Rebuild History Feature (`rebuildPersonMainSummary`):**
  - Allows recalculating a person's entire cumulative summary from all past dialogue records (`conversationMemoryService.getConversationMemoriesForPersonAsc()`).

### 7.3 Technologies Used
- Ollama Local AI Inference Server
- Meta Llama 3.2 (1-Billion parameter lightweight language model)
- Java 11+ `java.net.http.HttpClient` & `HttpRequest`
- Jackson Databind (`ObjectMapper`, `JsonNode`)

### 7.4 Important Source Files
- `backend/src/main/java/com/neuroalz/service/ConversationSummaryService.java`
- `backend/src/main/java/com/neuroalz/controller/PatientConversationController.java`
- `backend/src/main/java/com/neuroalz/entity/Person.java`
- `backend/src/main/java/com/neuroalz/entity/ConversationMemory.java`

### 7.5 Working Process (Step by Step)
1. Following speech-to-text, `PatientConversationController` invokes `conversationSummaryService.extractFactsAndSummarize(transcription)`.
2. `ConversationSummaryService` constructs an HTTP POST request to `http://localhost:11434/api/generate` with payload:
   ```json
   {
     "model": "llama3.2:1b",
     "prompt": "<structured prompt>",
     "stream": false,
     "format": "json"
   }
   ```
3. Ollama executes local inference and returns the JSON payload.
4. The service parses `conversationSummary` and `importantFacts`.
5. `combineFactsWithMainSummary()` takes the person's existing `main_summary`, adds the new facts, prompts Llama 3.2 to produce a revised overall summary, and updates `people.main_summary`.
6. Saves the conversation-specific summary into `conversation_memories.summary`.
7. Dispatches an in-app notification to the patient: `"Your conversation has been successfully transcribed and summarized."`

### 7.6 Database Interaction
- **Tables:** `conversation_memories`, `people`.
- **Columns Written:** `conversation_memories.summary`, `people.main_summary`, `people.updated_at`.

### 7.7 API Endpoints
- Handled internally during `POST /patient/conversation/{memoryId}/process`.
- `POST /patient/person-conversation/{personId}/rebuild-summary` – Re-evaluates all historical transcripts for a person and rebuilds their main summary.
- `POST /patient/person-conversation/{personId}/demo` – Ingests raw text directly to test Ollama without requiring microphone input.

### 7.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 7.9 Limitations or Issues
- Requires the Ollama background daemon to be installed and running locally with `llama3.2:1b` pulled. If Ollama is offline, the service catches the exception and returns the raw transcript as the summary.

---

## Module 8: Memory Games (Cognitive Exercises)

### 8.1 Purpose
Provides therapeutic, non-stressful cognitive stimulation exercises designed to exercise short-term recall, visual pattern recognition, order retention, visual discrimination, and directional reaction time.

### 8.2 Actual Implementation
Five dedicated cognitive games are implemented, all accessible from `/patient/mind-games`:

1. **Memory Match (`memory-match.html`):**
   - *Mechanic:* Card-pair matching game using familiar visual emojis (animals, fruits, nature).
   - *Levels:* 5 progressive levels with grid sizes expanding from 6 cards (3 pairs) to 20 cards (10 pairs).
   - *Working:* Player flips two cards. If matching, they remain face-up (`.matched`); otherwise, they flip back after 1 second. Tracks moves and pairs.
2. **Pattern Recall (`pattern-recall.html`):**
   - *Mechanic:* Visuospatial memory game.
   - *Working:* A grid of tiles flashes an active pattern for a brief memorization period, then hides it. The patient must select the illuminated tiles from memory.
3. **Sequence Recall (`sequence-recall.html`):**
   - *Mechanic:* Simon-says style serial order memory.
   - *Working:* Displays an ordered sequence of colored tiles or numbers. The patient must reproduce the exact sequence in identical order.
4. **Find Different (`find-different.html`):**
   - *Mechanic:* Visual odd-one-out recognition.
   - *Working:* Presents a set of identical symbols with one subtle variant. Tests visual scanning and attention to detail.
5. **Arrow Clear (`arrow-clear.html`):**
   - *Mechanic:* Directional cognitive reaction agility.
   - *Working:* Displays randomized directional arrows. The patient taps matching directional controls to clear arrows before the round expires.

- **Activity & Progress Logging:**
  - Upon completing any level, the frontend JavaScript invokes:
    ```javascript
    fetch('/api/activity/log', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            type: 'MEMORY_GAME_PLAYED',
            title: 'Completed ' + gameName,
            description: details
        })
    });
    ```
  - This persists the session into `activity_logs`. The patient's progress page (`/patient/progress`) aggregates these logs to display total `gamesPlayedCount`.

### 8.3 Technologies Used
- HTML5, CSS3 Grid/Flexbox animations, Vanilla JavaScript
- Spring MVC (`DashboardController` routing)
- Spring REST API (`ActivityLogController` & `ActivityLogService`)

### 8.4 Important Source Files
- `backend/src/main/resources/templates/patient/mind-games.html`
- `backend/src/main/resources/templates/patient/memory-match.html`
- `backend/src/main/resources/templates/patient/pattern-recall.html`
- `backend/src/main/resources/templates/patient/sequence-recall.html`
- `backend/src/main/resources/templates/patient/find-different.html`
- `backend/src/main/resources/templates/patient/arrow-clear.html`
- `backend/src/main/java/com/neuroalz/controller/ActivityLogController.java`
- `backend/src/main/java/com/neuroalz/service/ActivityLogService.java`

### 8.5 Working Process (Step by Step)
1. Patient navigates to `/patient/mind-games` and selects a game.
2. The browser renders the game board with adaptive card layouts.
3. Patient plays through levels 1 to 5.
4. On level completion, the modal pops up and `logGameCompletion()` sends an asynchronous `POST /api/activity/log` with `type = "MEMORY_GAME_PLAYED"`.
5. `ActivityLogController.logClientActivity()` validates the patient session and saves an `ActivityLog` entity.

### 8.6 Database Interaction
- **Table:** `activity_logs`
- **Columns Written:** `patient_id`, `activity_type` (`'MEMORY_GAME_PLAYED'`), `title`, `description`, `created_at`.

### 8.7 API Endpoints
- `GET /patient/mind-games` – Game selection gallery.
- `GET /patient/mind-games/memory-match` – Memory Match game.
- `GET /patient/mind-games/pattern-recall` – Pattern Recall game.
- `GET /patient/mind-games/sequence-recall` – Sequence Recall game.
- `GET /patient/mind-games/find-different` – Find Different game.
- `GET /patient/mind-games/arrow-clear` – Arrow Clear game.
- `POST /api/activity/log` – Records completed game session.

### 8.8 Current Implementation Status
- **Status:** **Fully Implemented**. All 5 games are completely playable on the frontend and log completions to the backend database.

### 8.9 Limitations or Issues
- **No Dedicated `game_scores` Table:** The database does not maintain a dedicated leaderboard or high-score table storing millisecond completion times or wrong-guess tallies. Game completion is logged as a general event in `activity_logs`.

---

## Module 9: Medication Reminders & Adherence Tracking

### 9.1 Purpose
Prevents missed doses and dangerous double-dosing by managing patient medication schedules, presenting a clear daily checklist, and tracking adherence for caregiver oversight.

### 9.2 Actual Implementation
- **Prescription Configuration (`MedicationController` & `MedicationService`):**
  - Caregivers create medications with: `name`, `dosage`, `frequency` (`ONCE_DAILY`, `TWICE_DAILY`, `THREE_TIMES_DAILY`, `AS_NEEDED`), `reminderTime`, and `instructions`.
- **Scheduled Background Generation (`MedicationReminderService`):**
  - Annotated with `@Scheduled(fixedRate = 60000)` running **every 60 seconds** on the Spring Boot server.
  - Generates daily `MedicationLog` entries with status `PENDING` for all active medications according to frequency:
    - `ONCE_DAILY`: `reminderTime`
    - `TWICE_DAILY`: `reminderTime`, `reminderTime + 12 hours`
    - `THREE_TIMES_DAILY`: `reminderTime`, `reminderTime + 8 hours`, `reminderTime + 16 hours`
  - Snapshots medication name and dosage into `medication_name_snapshot` and `dosage_snapshot` so historical compliance logs remain intact even if prescriptions are updated or deleted.
- **Overdue Detection:**
  - Evaluates all `PENDING` logs. If a dose is unresolved after a **2-hour grace period** (`LocalDateTime.now().minusHours(2)`), the scheduled task automatically transitions its status to `MISSED`, logs `ActivityType.MEDICATION_MISSED`, and creates a notification for linked caregivers.
- **Patient Interaction:**
  - Patients view today's checklist at `/patient/reminders`.
  - Actions available:
    - **Take:** Calls `POST /api/medication-logs/{id}/take`. Sets status to `TAKEN`, records `respondedAt = now()`, logs activity, and notifies caregivers.
    - **Skip / Snooze:** Calls `POST /api/medication-logs/{id}/skip`. Postpones the dose by 20 minutes (`nextReminderAt = now() + 20 minutes`), maintaining `PENDING` status for re-prompting.
  - Prevents early execution: rejects responses if `scheduledTime` is in the future.

### 9.3 Technologies Used
- Spring Task Scheduling (`@EnableScheduling`, `@Scheduled`)
- Spring Data JPA (`MedicationRepository`, `MedicationLogRepository`)
- Spring REST Controllers (`MedicationController`, `MedicationLogController`)
- Thymeleaf Views (`patient/medications.html`, `caregiver/medications.html`)

### 9.4 Important Source Files
- `backend/src/main/java/com/neuroalz/NeuroalzApplication.java` (`@EnableScheduling`)
- `backend/src/main/java/com/neuroalz/service/MedicationReminderService.java`
- `backend/src/main/java/com/neuroalz/service/MedicationService.java`
- `backend/src/main/java/com/neuroalz/controller/MedicationController.java`
- `backend/src/main/java/com/neuroalz/controller/MedicationLogController.java`
- `backend/src/main/java/com/neuroalz/entity/Medication.java`
- `backend/src/main/java/com/neuroalz/entity/MedicationLog.java`
- `backend/src/main/resources/templates/patient/medications.html`
- `backend/src/main/resources/templates/caregiver/medications.html`

### 9.5 Working Process (Step by Step)
1. Caregiver defines Donepezil 10mg `ONCE_DAILY` at `08:00 AM`.
2. At runtime, `MedicationReminderService.processReminders()` creates a `medication_logs` entry for today with status `PENDING`.
3. Patient opens `/patient/reminders`. The page fetches `GET /api/medication-logs/patient/{id}/today`.
4. At 8:05 AM, the patient clicks "Mark as Taken". The client issues `POST /api/medication-logs/{id}/take`.
5. The status is updated to `TAKEN`, `respondedAt` is set, and a `Notification` is stored for the caregiver.
6. If the patient does not respond by 10:00 AM (2 hours overdue), the background cron task automatically updates status to `MISSED` and sends a `MEDICATION_MISSED` alert to the caregiver.

### 9.6 Database Interaction
- **Tables:** `medications`, `medication_logs`.
- **Columns:**
  - `medications`: `id`, `patient_id`, `name`, `dosage`, `frequency`, `reminder_time`, `instructions`, `active`.
  - `medication_logs`: `id`, `medication_id`, `patient_id`, `medication_name_snapshot`, `dosage_snapshot`, `scheduled_date`, `scheduled_time`, `status`, `responded_at`, `next_reminder_at`.

### 9.7 API Endpoints
- `GET /api/medications/patient/{patientId}` – Retrieves active prescriptions.
- `POST /api/medications` – Creates new medication.
- `PUT /api/medications/{id}` – Modifies medication.
- `DELETE /api/medications/{id}` – Deactivates medication (`active = false`).
- `GET /api/medication-logs/patient/{patientId}/today` – Returns today's dose checklist.
- `GET /api/medication-logs/patient/{patientId}/history` – Returns historical compliance.
- `POST /api/medication-logs/{id}/take` – Marks dose as TAKEN.
- `POST /api/medication-logs/{id}/skip` – Marks dose as SKIPPED / snoozed.

### 9.8 Current Implementation Status
- **Status:** **Fully Implemented**.

### 9.9 Limitations or Issues
- Notifications are internal to the application database (`notifications` table); there is no integrated SMS (e.g. Twilio) or push notification service to alert an off-screen phone.

---

## Module 10: GPS Telemetry, Geofencing & Safety Alerts

### 10.1 Purpose
Allows caregivers to set a virtual safety perimeter around the patient's home, receives live GPS coordinates from the patient's device, and triggers alerts if the patient wanders outside the boundary.

### 10.2 Actual Implementation
- **Geofence Definition (`GeofenceController` & `GeofenceService`):**
  - Caregivers configure a safety zone at `/caregiver/geofence`.
  - Specifies: `latitude`, `longitude`, and `radiusMeters` (e.g., 250 meters).
  - Stored in `geofences` table (one active geofence per patient).
- **Patient Location Acquisition (`patient/location.html`):**
  - Uses the browser's `navigator.geolocation.watchPosition` API with `enableHighAccuracy: true`.
  - Updates on-screen latitude, longitude, and timestamp.
  - Throttles server updates: sends coordinates at most once every 15 seconds.
- **Haversine Distance & Breach Detection (`SafetyZoneService`):**
  - When coordinates are ingested, `SafetyZoneService.calculateHaversineDistance()` calculates the great-circle distance between the patient's GPS coordinates $(\phi_p, \lambda_p)$ and the geofence center $(\phi_0, \lambda_0)$:
    $$d = 2 R \arcsin\left(\sqrt{\sin^2\left(\frac{\Delta \phi}{2}\right) + \cos(\phi_0)\cos(\phi_p)\sin^2\left(\frac{\Delta \lambda}{2}\right)}\right)$$
    where $R = 6,371,000\text{ meters}$.
- **Alert State Machine (`manageAlertTransitions`):**
  - If $d > \text{radius}$:
    - If no active alert exists (transition `INSIDE` $\rightarrow$ `OUTSIDE`), creates a new `SafetyAlert` (`active = true`), logs `ActivityType.SAFETY_ZONE_EXITED`, and creates a high-priority notification for caregivers.
  - If $d \le \text{radius}$:
    - If an active alert exists (transition `OUTSIDE` $\rightarrow$ `INSIDE`), marks `alert.active = false`, sets `alert.resolvedAt = now()`, logs `ActivityType.SAFETY_ZONE_ENTERED`, and notifies caregivers that the patient has returned safely.

### 10.3 Technologies Used
- HTML5 Geolocation API (`watchPosition`)
- Mathematical Haversine Great-Circle Algorithm
- Spring REST Controllers (`GeofenceController`, `PatientLocationController`, `SafetyStatusController`)
- Spring Data JPA (`GeofenceRepository`, `PatientLocationRepository`, `SafetyAlertRepository`)
- Thymeleaf Views (`caregiver/geofence.html`, `caregiver/location-alerts.html`, `patient/location.html`)

### 10.4 Important Source Files
- `backend/src/main/java/com/neuroalz/service/SafetyZoneService.java`
- `backend/src/main/java/com/neuroalz/service/PatientLocationService.java`
- `backend/src/main/java/com/neuroalz/service/GeofenceService.java`
- `backend/src/main/java/com/neuroalz/controller/GeofenceController.java`
- `backend/src/main/java/com/neuroalz/controller/PatientLocationController.java`
- `backend/src/main/java/com/neuroalz/controller/SafetyStatusController.java`
- `backend/src/main/java/com/neuroalz/entity/Geofence.java`
- `backend/src/main/java/com/neuroalz/entity/PatientLocation.java`
- `backend/src/main/java/com/neuroalz/entity/SafetyAlert.java`
- `backend/src/main/resources/templates/caregiver/geofence.html`
- `backend/src/main/resources/templates/patient/location.html`

### 10.5 Working Process (Step by Step)
1. Caregiver selects patient in `/caregiver/geofence`, enters coordinates (or taps "Use Current Location"), sets radius (e.g. 500m), and saves.
2. Patient opens `/patient/location` and clicks "Start Location Tracking".
3. Browser prompts for GPS permissions and begins watching position.
4. Position is reported to backend via HTTP POST.
5. `PatientLocationService` persists location and calls `SafetyZoneService.checkAndApplySafetyStatus(patient)`.
6. Haversine distance is calculated. If outside radius, a `SafetyAlert` is logged and caregivers receive an alert.
7. Caregiver inspects active and resolved breaches at `/caregiver/location-alerts`.

### 10.6 Database Interaction
- **Tables:** `geofences`, `patient_locations`, `safety_alerts`.
- **Columns:**
  - `geofences`: `id`, `patient_id`, `latitude`, `longitude`, `radius_meters`, `enabled`, `created_at`, `updated_at`.
  - `patient_locations`: `id`, `patient_id`, `latitude`, `longitude`, `updated_at`.
  - `safety_alerts`: `id`, `patient_id`, `status`, `distance_meters`, `radius_meters`, `active`, `created_at`, `resolved_at`.

### 10.7 API Endpoints
- `GET /api/geofence/patient/{patientId}` – Retrieves geofence configuration.
- `POST /api/geofence/patient/{patientId}` – Configures or updates geofence boundary.
- `POST /api/geofence/patient/{patientId}/enable` – Enables geofence.
- `POST /api/geofence/patient/{patientId}/disable` – Disables geofence.
- `GET /api/location/patient/{patientId}` – Retrieves latest GPS coordinates.
- `POST /api/location/patient/{patientId}` – Ingests GPS coordinates.
- `GET /api/geofence/status/{patientId}` – Evaluates real-time safety status (`INSIDE`, `OUTSIDE`, `NO_GEOFENCE`, `TRACKING_UNAVAILABLE`).
- `GET /api/geofence/alerts/{patientId}` – Retrieves breach alert history.

### 10.8 Current Implementation Status
- **Status:** **Partially Implemented (Backend Fully Functional, Minor Frontend Template URL Discrepancy)**.
  - The backend service (`SafetyZoneService`), repositories, Haversine formula, alert transitions, and database tables are 100% complete and tested.
  - The caregiver geofence interface (`caregiver/geofence.html`) correctly uses the `/api/geofence/**` endpoints.

### 10.9 Limitations or Bugs Identified
- **Frontend Template Path Mismatch in `patient/location.html`:**
  - `patient/location.html` line 336 calls `fetch('/api/patient/location', ...)` and line 361 calls `fetch('/api/patient/${patientId}/safety-status')`.
  - The backend controllers are mapped at `/api/location/patient/{patientId}` (`PatientLocationController.java`) and `/api/geofence/status/{patientId}` (`SafetyStatusController.java`).
  - Consequently, client-side GPS uploads from `location.html` return a 404 error unless the endpoint URL is updated to match the controller mapping.
- **Not Background OS Tracking:** Location tracking operates only when the patient has the web page open with tracking toggled on. It does not track location when the browser is terminated.

---

## Module 11: Facial Recognition Engine (Client-Side AI)

### 11.1 Purpose
Assists patients in identifying visiting family members, friends, or caregivers in real time using their device camera, displaying the person's name, relationship, and summarized conversation memories.

### 11.2 Actual Implementation
- **Client-Side CNN Architecture:** Operates entirely within the patient's browser using `face-api.js` (TensorFlow.js backend) and pre-trained weights stored in `backend/src/main/resources/static/models/`:
  1. `ssd_mobilenetv1`: Single Shot Multibox Detector with MobileNet backbone for real-time bounding box face localization.
  2. `face_landmark_68`: 68-point facial landmark detector for eye/nose/mouth alignment and pose normalization.
  3. `face_recognition_model`: ResNet-34 based deep convolutional network outputting a normalized 128-dimensional embedding vector.
- **Backend Reference Data Service (`FaceRecognitionApiController`):**
  - Exposes `GET /api/face-recognition/people`.
  - Returns only acquaintances with `PersonStatus.VERIFIED` belonging to the logged-in patient, including the URL to their approved portrait (`/uploads/family-photos/<uuid>.jpg`).
- **Matching Pipeline (`people.html`):**
  - When the patient opens the Recognition Scanner, the browser loads `face-api.min.js` and model weights.
  - For each verified person, the browser fetches their reference image and computes a 128D reference descriptor:
    ```javascript
    const descriptor = await faceapi.computeFaceDescriptor(imgElement);
    ```
  - The camera stream continuously scans video frames. For detected faces, it extracts live 128D descriptors and computes the Euclidean distance:
    $$d = \sqrt{\sum_{i=1}^{128} (x_{\text{live}, i} - x_{\text{ref}, i})^2}$$
  - If $d < 0.6$ (standard threshold), a match is declared.
  - The UI highlights the bounding box and renders the person's identity and memory summary card.
  - Logs `ActivityType.FACE_RECOGNIZED` via `/api/activity/log`.

### 11.3 Technologies Used
- TensorFlow.js & Face-API.js (`face-api.min.js`)
- Pre-trained models: SSD MobileNet v1, 68 Landmark Predictor, ResNet-34 Embeddings
- HTML5 `navigator.mediaDevices.getUserMedia` (Webcam stream)
- Spring Boot REST Controller (`FaceRecognitionApiController`)

### 11.4 Important Source Files
- `backend/src/main/java/com/neuroalz/controller/FaceRecognitionApiController.java`
- `backend/src/main/java/com/neuroalz/service/FaceReferenceService.java`
- `backend/src/main/java/com/neuroalz/entity/FaceReference.java`
- `backend/src/main/resources/templates/patient/people.html`
- Static model files: `backend/src/main/resources/static/models/*`

### 11.5 Current Implementation Status
- **Status:** **Fully Implemented**.

### 11.6 Limitations or Issues
- Initial reference embedding calculation occurs on the client device when opening the page. If a patient has dozens of registered acquaintances on a lower-end mobile phone, loading descriptors takes a few seconds.

---

## Module 12: Database Schema & Entity Relationships

### 12.1 Purpose
Stores persistent patient medical regimens, historical dialogues, safety zones, contact directories, notifications, and audit records with strict relational integrity.

### 12.2 Actual Implementation
- **DBMS:** MySQL 8.0+
- **Database Name:** `neuroalz_db` (production), `neuroalz_test_db` (integration tests).
- **Entities & Tables:** Exactly **13 tables** managed by Spring Data JPA:

| Table Name | Entity Class | Primary Key | Foreign Keys & Target Table | Key Columns |
| :--- | :--- | :--- | :--- | :--- |
| `users` | `User` | `id` (BIGINT) | None | `email` (UNIQUE), `password` (BCrypt), `role`, `patient_code` (UNIQUE), `full_name` |
| `patient_caregiver` | `PatientCaregiver` | `id` (BIGINT) | `patient_id` -> `users(id)`, `caregiver_id` -> `users(id)` | Unique pair (`patient_id`, `caregiver_id`), `created_at` |
| `people` | `Person` | `id` (BIGINT) | `patient_id` -> `users(id)` | `name`, `relationship`, `status` (`PENDING`/`VERIFIED`), `main_summary` |
| `face_references` | `FaceReference` | `id` (BIGINT) | `person_id` -> `people(id)` (UNIQUE) | `reference_image_filename`, `created_at` |
| `family_members` | `FamilyMember` | `id` (BIGINT) | `patient_id` -> `users(id)` | `name`, `relation`, `description`, `memories`, `image_filename` |
| `conversation_memories`| `ConversationMemory` | `id` (BIGINT) | `patient_id` -> `users(id)`, `person_id` -> `people(id)`, `family_member_id` -> `family_members(id)` | `transcription` (TEXT), `summary` (TEXT), `audio_filename` |
| `medications` | `Medication` | `id` (BIGINT) | `patient_id` -> `users(id)` | `name`, `dosage`, `frequency`, `reminder_time`, `active` |
| `medication_logs` | `MedicationLog` | `id` (BIGINT) | `medication_id` -> `medications(id)`, `patient_id` -> `users(id)` | `scheduled_date`, `scheduled_time`, `status`, `medication_name_snapshot` |
| `patient_locations` | `PatientLocation` | `id` (BIGINT) | `patient_id` -> `users(id)` | `latitude`, `longitude`, `updated_at` |
| `geofences` | `Geofence` | `id` (BIGINT) | `patient_id` -> `users(id)` (UNIQUE) | `latitude`, `longitude`, `radius_meters`, `enabled` |
| `safety_alerts` | `SafetyAlert` | `id` (BIGINT) | `patient_id` -> `users(id)` | `status` (`OUTSIDE`/`INSIDE`), `distance_meters`, `radius_meters`, `active`, `resolved_at` |
| `activity_logs` | `ActivityLog` | `id` (BIGINT) | `patient_id` -> `users(id)` | `activity_type`, `title`, `description`, `created_at` |
| `notifications` | `Notification` | `id` (BIGINT) | `recipient_id` -> `users(id)` | `type`, `title`, `message`, `is_read`, `read_at` |

- **Dynamic Migration Runner (`DatabaseMigrationRunner.java`):**
  - Executes on Spring Boot startup:
    ```sql
    ALTER TABLE conversation_memories MODIFY family_member_id BIGINT NULL;
    ```
  - Ensures conversation memories can be attached to independent acquaintance `people` records without requiring a `family_members` entry.

### 12.3 Current Implementation Status
- **Status:** **Fully Implemented**.

---

## Technical Summary of Implementation Status

### 1. Fully Implemented Modules
- **Authentication, Registration & User Isolation:** Role-based dual routing, BCrypt encryption, patient code generation, session interceptor.
- **Patient Dashboard & Caregiver Hub:** Aggregation of patient counts, unread alerts, and clinical status overview.
- **Patient-Caregiver Linking:** Pairing code verification, duplicate prevention, and cross-tenant security checks.
- **Family Album & Acquaintance Directory:** Multi-format image uploads, UUID naming, filesystem storage, and caregiver approval workflow.
- **Cognitive Memory Games:** All 5 games (Memory Match, Pattern Recall, Sequence Recall, Find Different, Arrow Clear) fully playable with level escalation and completion logging to `activity_logs`.
- **Medication Scheduling & Adherence:** Scheduled cron task (every 60s), multi-dose calculation, 2-hour overdue auto-missed transitions, dose snoozing, and caregiver alerts.
- **Speech-to-Text Pipeline (Whisper & FFmpeg):** Web Audio recording, FFmpeg 16kHz PCM WAV resampling, Whisper Base English GGML inference, and timestamp cleaning.
- **AI Dialogue Summarisation (Ollama & Llama 3.2):** Structured prompt generation, local JSON parsing, retry logic, cumulative acquaintance summary merging, and history rebuilding.
- **Client-Side Face Recognition (Face-API.js):** SSD MobileNet detection, 68-landmark normalization, 128D ResNet embeddings, and real-time webcam matching.
- **Relational Database Engine:** 13 JPA entities, derived repositories, indexed foreign keys, and startup schema migration.
- **Clinical Reporting Engine:** Multi-day adherence percentages, game counts, and geofence breach analysis.

### 2. Partially Implemented Modules
- **GPS Telemetry & Safety Zone Ingestion (Template Discrepancy):**
  - The backend `SafetyZoneService`, Haversine algorithm, alert state machine, and `geofences` table are complete and functional.
  - However, `patient/location.html` targets `/api/patient/location` and `/api/patient/{id}/safety-status` instead of the controller's `/api/location/patient/{id}` and `/api/geofence/status/{id}` paths.

### 3. Not Implemented / Features That Should NOT Be Claimed in the Report
To maintain complete academic honesty in your College Project Report, **do NOT claim the following features**:
1. **Do NOT claim cloud-based speech recognition:** The system uses 100% offline local `whisper.cpp` and FFmpeg. It does NOT use Google Cloud Speech, AWS Transcribe, or Azure Cognitive Services.
2. **Do NOT claim continuous background phone tracking:** GPS coordinates are sent only while the patient has the web page open and tracking active in the browser. There is no native Android/iOS background service tracking the phone when the browser is closed.
3. **Do NOT claim SMS or automated phone call alerts:** Alerts and notifications exist strictly as in-app database records (`notifications` table); no SMS gateway (Twilio, AWS SNS) is integrated.
4. **Do NOT claim a dedicated game high-score / leaderboard database:** Game completions are stored as generic audit events in `activity_logs`; there is no `game_scores` table tracking high scores or reaction times.
5. **Do NOT claim cloud database hosting or S3 image storage:** All uploaded audio and images are stored locally on the server filesystem (`uploads/`).
6. **Do NOT claim automated unlinking or password reset emails:** No SMTP server, email verification, or password-recovery workflow is implemented.
