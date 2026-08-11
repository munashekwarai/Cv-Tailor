# CV Tailor Architecture

## System overview

CV Tailor is a two-process web application backed by a locally hosted language model. The React client gathers a CV and job description. The Spring Boot service extracts and classifies the document content, applies deterministic keyword analysis, delegates constrained rewrites to Ollama, and produces both a browser preview and a downloadable Word document.

## Components

### React client

`frontend/src/App.jsx` owns the current single-page workflow:

- validates that a DOCX file has been selected;
- submits the file and job description as multipart form data;
- displays the returned HTML preview;
- exposes the generated document download link; and
- reports basic loading and server-error states.

### Spring Boot API

`CvController` exposes the tailoring and download operations. `CvService` coordinates document conversion, section recognition, keyword extraction, AI rewriting, and result generation.

### Document pipeline

`DocxUtils` uses Apache POI's XWPF API to read paragraphs, list items, and table cells. The extracted content is represented as simple HTML, which jsoup then converts into an ordered map of section titles and content nodes.

The generated DOCX is deliberately normalized. Headings, paragraphs, and bullet-like entries are recreated, but the prototype does not attempt pixel-perfect preservation of the original template.

### Relevance engine

The service normalizes the job description, removes a small stop-word set, counts token frequency, and selects up to 20 high-frequency keywords. Its behavior varies by recognized section:

| Section type | Processing rule |
| --- | --- |
| Experience, work, or employment | Rewrite each content node using the top job keywords |
| Profile, summary, or about | Rewrite the combined content as two or three concise sentences |
| Skills or technical | Move exact keyword matches before unmatched existing skills |
| Any other section | Preserve the extracted text unchanged |

The prompts tell the model to retain meaning and avoid inventing facts, dates, numbers, or experience. These instructions reduce risk but cannot guarantee factual output.

### Ollama integration

`OllamaClient` communicates with the configured Ollama base URL over HTTP using OkHttp. Jackson creates the JSON request and reads the model response. Both the server URL and model are selected through environment variables, allowing the inference layer to run locally or at another operator-controlled endpoint.

## Request lifecycle

1. The browser posts `cv` and `jdText` to `/api/tailor`.
2. The backend copies the upload to a temporary DOCX file.
3. Apache POI extracts content into a simplified HTML representation.
4. jsoup groups the content under detected headings.
5. The service calculates job-description keyword frequency.
6. Relevant sections are rewritten by Ollama; skills are reordered deterministically.
7. Apache POI creates a new temporary DOCX.
8. The service returns preview HTML and the temporary output path.
9. The browser requests `/api/download` to retrieve the document.

## Trust boundaries

CVs contain sensitive personal information. A production design should treat the browser, uploaded document, model output, and download request as separate trust boundaries. At minimum, production hardening should include:

- authenticated users and per-user authorization;
- file signatures, size limits, malware scanning, and DOCX parser safeguards;
- server-generated opaque download identifiers instead of client-provided filesystem paths;
- HTML sanitization before preview rendering;
- encrypted transport and appropriately protected temporary storage;
- automatic deletion and a documented data-retention policy;
- timeouts, concurrency limits, and rate limiting around model inference; and
- structured audit logs that exclude CV contents and prompts.

## Evolution path

The existing separation supports incremental improvements: semantic skill matching can replace frequency counting, a model adapter can support additional local models, durable object storage can replace temporary filesystem paths, and document templating can improve layout preservation without changing the browser workflow.
