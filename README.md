# AI RAG Docs/Codebase Q&A Assistant

Ingests this portfolio's own project READMEs and Javadoc comments, embeds them
with Voyage AI, and answers questions like *"why does the autocomplete
coordinator shard by prefix instead of hashing?"* grounded in the actual
project docs — via Claude, with prompt caching on the retrieved-context block.

Built with Java 21, Spring Boot 3, the official
[`anthropic-java`](https://github.com/anthropics/anthropic-sdk-java) SDK for
generation, and raw HTTP for embeddings (Voyage AI has no official Java SDK).

## Why this project exists

Claude has no native embeddings model — that's a real, non-obvious fact
worth knowing before reaching for an LLM to build search. Anthropic's own
recommendation is to pair a dedicated embeddings provider (Voyage AI) with
Claude for generation. This project is built around that split deliberately,
not around a single all-in-one API: **Voyage embeds, a hand-rolled index
retrieves, Claude answers.**

It also continues the portfolio's "build it yourself first" pattern from
[distributed-cache](https://github.com/Sanamuni123/distributed-cache) (LRU/LFU),
[distributed-autocomplete](https://github.com/Sanamuni123/distributed-autocomplete)
(Trie + heap), and
[distributed-task-scheduler](https://github.com/Sanamuni123/distributed-task-scheduler)
(array-backed min-heap): instead of reaching for a vector database, the k-NN
similarity search is hand-rolled — cosine similarity plus the *exact same*
array-backed bounded min-heap technique as the task scheduler's job queue,
repurposed for top-k ranking instead of due-time ordering.

## Architecture

```
                 ┌────────────────────────┐
   HTTP  ──────▶ │    RagController        │
                 └───────────┬────────────┘
                             │
              ┌──────────────┼───────────────┐
              ▼                              ▼
   ┌─────────────────────┐        ┌─────────────────────┐
   │  IngestionService     │        │   RagQaService        │
   │  (chunk → embed →     │        │  (embed query →       │
   │   persist index)      │        │   top-k → generate)   │
   └──────────┬───────────┘        └──────────┬────────────┘
              │                                │
              ▼                                ▼
   ┌──────────────────────┐          ┌──────────────────────┐
   │   VectorIndex          │◀────────│  EmbeddingGateway      │
   │  (hand-rolled cosine   │         │  (Voyage AI, raw HTTP) │
   │   + bounded top-k heap)│         └──────────────────────┘
   └──────────────────────┘                    │
                                                ▼
                                     ┌──────────────────────┐
                                     │   ClaudeGateway         │
                                     │  (claude-sonnet-5,      │
                                     │   cache_control on the  │
                                     │   retrieved-context     │
                                     │   block)                │
                                     └──────────────────────┘
```

## Design decisions & trade-offs

### 1. Two providers, on purpose: Voyage for embeddings, Claude for generation

`EmbeddingGateway`/`VoyageEmbeddingGateway` and `ClaudeGateway`/`AnthropicClaudeGateway`
are separate ports — each with exactly one adapter, so the service layer
never imports `com.anthropic.*` or knows Voyage's wire format. Voyage AI has
no official Java SDK, so [`VoyageEmbeddingGateway`](src/main/java/com/sanamuni/ragqa/gateway/VoyageEmbeddingGateway.java)
calls `POST /v1/embeddings` directly via `java.net.http.HttpClient` — no
extra dependency, and no guessing at a Java binding that doesn't exist.
The model is `voyage-code-3`, chosen deliberately over the general-purpose
`voyage-3.5` because the corpus being embedded is source code and technical
READMEs, and code-specialized embeddings retrieve more relevantly for that
content than a general-purpose model would.

### 2. Hand-rolled k-NN instead of a vector database

[`VectorIndex`](src/main/java/com/sanamuni/ragqa/core/VectorIndex.java) is a
brute-force scan: cosine similarity against every stored vector, kept to the
top-k via [`BoundedTopKHeap`](src/main/java/com/sanamuni/ragqa/core/BoundedTopKHeap.java) —
an array-backed min-heap with explicit sift-up/sift-down, capped at size k,
where the *lowest*-scoring candidate sits at the root and gets evicted the
moment something better arrives. This is the same technique as `MinHeap` in
distributed-task-scheduler, repurposed from job due-time ordering to
similarity ranking.

**Why brute-force is fine here:** at a few hundred to a few thousand chunks
(this portfolio's entire doc corpus), an O(n) scan per query is
single-digit milliseconds — there's no latency problem to solve yet.

**What we'd do at scale:** past roughly 100K–1M vectors, brute-force scanning
becomes the bottleneck and an approximate-nearest-neighbor (ANN) index is the
right call — HNSW (a hierarchical proximity graph — very fast queries, no
false negatives among close-by points it can reach, at the cost of index
build time and memory) or IVF (cluster vectors into buckets at index time,
then only scan the nearest few buckets per query — cheaper to build than
HNSW, needs tuning `nlist`/`nprobe` for the recall/latency trade-off). Both
trade exactness for speed; brute-force is exact and, at this scale, already
fast enough that the trade isn't worth making yet.

### 3. Prompt caching on the retrieved-context block

[`AnthropicClaudeGateway.generateAnswer`](src/main/java/com/sanamuni/ragqa/gateway/AnthropicClaudeGateway.java)
sends the system prompt as two blocks: stable instructions, then the
retrieved context with `cache_control: {type: "ephemeral"}`. Cache reads run
at roughly 0.1× the cost of a fresh read.

**Being precise about when this actually pays off:** caching is a prefix
match — a hit requires the *same* retrieved-context bytes twice, which
happens for repeated or follow-up questions that pull the same top-k chunks
(a genuinely common pattern — someone asking three related questions about
the same project in one sitting), not for every unique query across the
whole corpus. This project doesn't overclaim a flat 90% saving on all
traffic; it uses the feature correctly for the access pattern where it
actually helps, and `response.usage.cache_read_input_tokens` is exactly how
you'd verify that in production instead of assuming it.

### 4. Model choice: `claude-sonnet-5`

Q&A grounded in retrieved context benefits from strong reading
comprehension and synthesis without needing the largest model available —
`claude-sonnet-5` is the stated balance of quality and cost for this job.

### 5. Chunking: heading-based for READMEs, Javadoc-paired for code

[`ReadmeChunker`](src/main/java/com/sanamuni/ragqa/chunk/ReadmeChunker.java)
splits on `##` headings — READMEs in this portfolio are already organized
into "Design decisions & trade-offs" subsections per topic, so this
naturally produces one chunk per self-contained design rationale, which is
exactly the unit a question like "why X instead of Y" wants to retrieve.
[`JavadocChunker`](src/main/java/com/sanamuni/ragqa/chunk/JavadocChunker.java)
extracts `/** ... */` blocks paired with the signature line they document, so
code-level "why" comments are retrievable too.

### 6. What's simplified here

- Ingestion reads from local disk paths (this portfolio's own repo clones),
  not live GitHub URLs — the simplest thing that actually works for
  "ingest your own projects" without adding a GitHub API client. Fetching
  raw READMEs by URL is a natural next step, listed below.
- The persisted index (`data/vector-index.json`) is a flat JSON file, not a
  database — fine at this corpus size; re-embedding the same corpus is
  avoided by loading it at startup, but there's no incremental re-index
  (a changed repo requires a full re-ingest).
- No re-ranking step after retrieval — the top-k by cosine similarity is
  sent to Claude as-is.

## Running locally

Requires your own `ANTHROPIC_API_KEY` and `VOYAGE_API_KEY` (get one at
[voyageai.com](https://www.voyageai.com/) — new accounts get free credits).

```bash
export ANTHROPIC_API_KEY=sk-ant-...
export VOYAGE_API_KEY=pa-...
mvn spring-boot:run
```

Or via Docker Compose:
```bash
ANTHROPIC_API_KEY=sk-ant-... VOYAGE_API_KEY=pa-... docker compose up --build
```

## API

**Ingest local repo clones**
```bash
curl -X POST http://localhost:8080/api/v1/ingest \
  -H "Content-Type: application/json" \
  -d '{"repoPaths": [
        "/path/to/distributed-cache",
        "/path/to/distributed-autocomplete",
        "/path/to/distributed-task-scheduler",
        "/path/to/distributed-url-shortener"
      ]}'
# => {"reposScanned":4,"chunksIndexed":37}
```

**Ask a question**
```bash
curl -X POST http://localhost:8080/api/v1/query \
  -H "Content-Type: application/json" \
  -d '{"question": "Why does the autocomplete coordinator shard by prefix instead of consistent hashing?"}'
```
```json
{
  "answer": "The autocomplete project shards by first-letter prefix range rather than consistent hashing because...",
  "sources": [
    {"repo": "distributed-autocomplete", "file": "README.md", "heading": "Sharding strategy: prefix-range, not consistent hashing", "score": 0.83}
  ]
}
```

## Testing

```bash
mvn clean test   # 22 tests, no network calls, no API keys required
```
- `CosineSimilarityTest` / `BoundedTopKHeapTest` / `VectorIndexTest`: the
  hand-rolled math and top-k selection, including eviction under a full heap
  and behavior when k exceeds the corpus size.
- `ReadmeChunkerTest` / `JavadocChunkerTest`: heading-boundary splitting and
  Javadoc-to-signature pairing on small fixtures.
- `RagQaServiceTest`: mocks `EmbeddingGateway` and `ClaudeGateway` (both
  interfaces this project owns) to verify retrieval and context assembly —
  including proving the empty-index guard fires before any embedding call.
- `RagControllerTest`: `@WebMvcTest` with mocked services, covering
  validation and the empty-index → 409 mapping.

Neither gateway implementation is unit tested directly — `VoyageEmbeddingGateway`
and `AnthropicClaudeGateway` are thin adapters verified by compiling against
the real SDK/HTTP contract during development, per the same boundary used in
[ai-support-ticket-triage](https://github.com/Sanamuni123/ai-support-ticket-triage):
business logic is unit-tested, adapters are integration-verified.

## Roadmap / possible extensions
- [ ] Ingest via GitHub raw URLs instead of requiring local clones
- [ ] Incremental re-indexing (only re-embed changed files)
- [ ] Swap brute-force `VectorIndex` for an HNSW index once corpus size justifies it
- [ ] Re-ranking step (e.g. Voyage's rerank endpoint) after initial retrieval
