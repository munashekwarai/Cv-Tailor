# CV Tailor

CV Tailor is a privacy-focused, AI-assisted CV optimization application. It compares a candidate's existing Microsoft Word CVs with a job description, identifies the role's most relevant keywords, and rewrites selected CV sections to improve relevance while explicitly instructing the model not to invent experience, dates, or metrics.

The application runs its language model locally through Ollama. Uploaded documents and prompts therefore do not need to be sent to a third-party AI API.

> **Project status:** functional prototype. The current implementation accepts `.docx` files, generates an HTML preview, and creates a new downloadable `.docx`. It is not yet intended for production or untrusted public uploads.

## What the application does

1. Accepts a DOCX CV and a pasted job description in the browser.
2. Extracts paragraphs, headings, lists, and table text from the CV.
3. Groups the extracted content into logical CV sections.
4. Finds the 20 most frequent meaningful terms in the job description.
5. Uses a locally hosted language model to rewrite profile and experience content.
6. Reorders existing skills to place job-relevant skills first without adding unsupported skills.
7. Preserves unrelated sections without AI rewriting.
8. Returns an HTML preview and a newly generated DOCX file.

The model prompts include factuality constraints, but every generated CV should still receive a human review before use.

## Technology stack

| Layer | Technology | Responsibility |
| --- | --- | --- |
| Web interface | React 18.2 | File upload, job-description input, preview, and download experience |
| Frontend tooling | Vite 5 | Local development server and optimized frontend builds |
| API | Java 17 and Spring Boot 3.5.5 | Multipart upload, orchestration, CORS, and file download endpoints |
| Local AI | Ollama with `phi2` by default | Profile and experience rewriting on the user's machine |
| DOCX processing | Apache POI 5.4.1 | Reads uploaded Word documents and generates tailored DOCX output |
| HTML processing | jsoup 1.21.2 | Parses intermediate HTML and identifies document sections |
| HTTP client | OkHttp 4.11.0 | Connects the Spring service to Ollama |
| JSON | Jackson | Builds requests and parses model responses |
| Build tools | Maven and npm | Backend dependency/build management and frontend package management |
| Code quality | ESLint | JavaScript linting in the root Vite workspace |

## Architecture

```text
React client (:5173)
       |
       | multipart/form-data: CV + job description
       v
Spring Boot API (:8080)
       |
       +--> Apache POI --> DOCX extraction and generation
       |
       +--> jsoup ------> section parsing
       |
       +--> keyword ranking and prompt construction
       |
       +--> OkHttp -----> Ollama (:11434) --> local language model
       |
       +--> JSON response: HTML preview + download path
```

For the component-level design and processing sequence, see [Architecture documentation](docs/ARCHITECTURE.md).

## Prerequisites

- Java Development Kit (JDK) 17+
- Apache Maven 3.9+
- Node.js 18+ and npm
- [Ollama](https://ollama.com/) installed and running
- The default `phi2` model, or another Ollama model selected through configuration

## Local development

### 1. Start Ollama

Install the default model once, then ensure Ollama is running:

```bash
ollama pull phi2
ollama serve
```

If the Ollama desktop application is already running the service, a separate `ollama serve` process is unnecessary.

### 2. Start the backend

From the project root:

```bash
cd backend
mvn spring-boot:run
```

The API starts at `http://localhost:8080`.

### 3. Start the frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The backend currently permits browser requests from this origin.

## Configuration

The backend reads the following environment variables:

| Variable | Default | Description |
| --- | --- | --- |
| `OLLAMA_URL` | `http://localhost:11434` | Base URL of the Ollama service |
| `OLLAMA_MODEL` | `phi2` | Local model used for CV rewriting |

PowerShell example:

```powershell
$env:OLLAMA_MODEL = "phi2"
$env:OLLAMA_URL = "http://localhost:11434"
mvn spring-boot:run
```

## API reference

### Tailor a CV

`POST /api/tailor`

Content type: `multipart/form-data`

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `cv` | DOCX file | Yes | Source CV |
| `jdText` | String | Yes | Full job-description text |

Example response:

```json
{
  "previewHtml": "<html>...</html>",
  "downloadPath": "<temporary-server-file>"
}
```

### Download the generated CV

`GET /api/download?path=<temporary-server-file>`

Returns the generated file as `tailored.docx` with the Microsoft Word Open XML media type.

## Project structure

```text
cv_tailor/
├── backend/
│   ├── pom.xml
│   └── src/main/java/com/example/cv_tailor/
│       ├── CvTailorApplication.java
│       ├── controller/       # REST endpoints
│       ├── service/          # CV tailoring workflow
│       ├── ollama/           # Local model client
│       └── util/             # DOCX conversion utilities
├── frontend/
│   ├── package.json
│   └── src/
│       ├── App.jsx           # Main user workflow
│       └── main.jsx          # React entry point
├── docs/
│   └── ARCHITECTURE.md
└── README.md
```

## Build and verification

Build the backend:

```bash
cd backend
mvn clean package
```

Build the frontend:

```bash
cd frontend
npm run build
```

## Current limitations and production considerations

- Input is limited to DOCX; PDF and legacy `.doc` files are not supported.
- DOCX output reconstructs the content and does not preserve the source document's full visual formatting.
- Keyword extraction is frequency-based rather than semantic.
- Generated content can still be inaccurate and requires human review.
- Temporary files are stored on the backend host and do not yet have an automated retention policy.
- The download endpoint accepts a server-side path. It must be replaced with opaque file identifiers plus strict authorization before public deployment.
- The preview renders generated HTML in the browser. Production use requires a deliberate sanitization policy.
- There is no authentication, persistent storage, rate limiting, observability, or automated end-to-end test suite yet.
- CORS is configured specifically for the local Vite origin.

## Product principles

- **Truth over keyword stuffing:** improve phrasing and relevance without fabricating candidate history.
- **Local-first privacy:** keep sensitive career documents and AI inference on infrastructure controlled by the user.
- **Reviewable output:** show the tailored content before the final document is downloaded.
- **Separation of concerns:** isolate interface, API orchestration, document processing, and model communication so each can evolve independently.

