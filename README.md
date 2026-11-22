# AI Delegation Layer

One agent runtime. A playbook for each job.

The orchestrator loads a YAML or JSON playbook and runs that single runtime against it. Research, coding, and support triage are not separate agents. They are playbooks: a goal, the tools that job may call, ordered steps, and the stop conditions that end the run. Every decision is written to an audit log.

The runtime is deterministic. It does not call a hosted model, and it does not read an API key.

## Architecture

```mermaid
flowchart TD
  client[Client] --> api[HTTP API]
  api --> orchestrator[Orchestrator]
  orchestrator --> catalog[Playbook catalog]
  orchestrator --> runtime[Agent runtime]
  runtime --> selector[Tool selector]
  runtime --> guard[Allowlist guard]
  guard --> registry[Tool registry]
  runtime --> tools[Local tools]
  runtime --> stops[Stop evaluator]
  orchestrator --> audit[Audit log]
```

1. The catalog loads every playbook under `src/main/resources/playbooks` at startup. A playbook that names an unknown tool, a step tool outside its allowlist, a forward reference, or a malformed stop condition prevents the process from starting.
2. `POST /api/runs` asks the orchestrator for one playbook and one run.
3. The runtime enters each step in order. Before a step starts, it evaluates stop conditions.
4. The selector names a tool. Explicit steps use the tool written on the step. A step with `tool: auto` ranks only the allowlisted tools against the step instruction.
5. The guard rejects a blank name, a tool outside the playbook allowlist, or a tool that is not registered. The tool method is not called.
6. Arguments are bound from the run input and earlier step output. A whole `{{steps.retrieve.passages}}` template keeps the object. Other values stay literals.
7. The tool runs. Its output and signals are stored for later steps.
8. When the loop ends, the runtime checks goal signals and writes one stop entry. `max_steps` only blocks another step from starting, so a run that uses its full budget can still complete on a goal signal.

A required step that does not succeed stops the run even if the playbook forgot a `tool_denied` or `tool_error` condition. Optional steps do not.

## Playbook contract

| Field | Meaning |
| --- | --- |
| `id`, `taskType` | Lowercase slugs. `id` is what the API runs. |
| `goal` | What the run is for. Recorded on the first audit entry. |
| `toolsAllowed` | The only tools this job may invoke. |
| `inputs` | Named inputs. Required ones must be non-blank text, at most 10,000 characters. |
| `steps` | Ordered work. Each step has an instruction, a tool, arguments, and `required`. |
| `stopConditions` | When the runtime must halt or complete. |

Argument templates:

- `{{input.question}}` reads a run input.
- `{{steps.retrieve.passages}}` reads one output field from an earlier step.
- A bare value such as `limit: 3` is passed through as a literal.

`tool: auto` is allowed. The selector may only return a name from `toolsAllowed`.

### Stop conditions

| `type` | Required fields | Effect |
| --- | --- | --- |
| `max_steps` | `maxSteps`, `action: halt` | Do not start another step once this many steps have been entered. |
| `signal` | `signal`, `action` | `complete` ends the run successfully. `halt` ends it early. `goal_satisfied` is accepted as an alias of `signal`. |
| `empty_result` | `path`, `action: halt` | Halt when that path has been written and is blank or empty. |
| `tool_error` | `action: halt` | Halt after a tool returns a failure or throws. |
| `tool_denied` | `action: halt` | Halt after the guard refuses a tool. |

Conditions are checked in the order they are written, after any denial, tool error, or required-step failure. The first match wins. A run that finishes its steps without the `complete` signal halts with `finished steps without a goal signal`.

### Audit log

Each run keeps an ordered log and writes the same document to `${AUDIT_DIR}/{runId}.json`.

| Kind | When |
| --- | --- |
| `PLAYBOOK_LOADED` | The playbook, version, goal, and allowlist. |
| `DECISION` | The tool selected for a step, and whether it was allowlisted. |
| `TOOL_DENIED` | The guard refused the tool. It was not invoked. |
| `TOOL_ERROR` | Binding failed, the tool failed, or the tool threw. |
| `TOOL_RESULT` | Arguments, output, and signals from a successful call. |
| `STOP` | The status and the reason the run ended. |

## Example playbook

This is the research job shipped in `src/main/resources/playbooks/research.yaml`.

```yaml
id: research
name: Research Brief
taskType: research
version: "1.0"
goal: Answer the question from the local knowledge base and cite every passage used.
toolsAllowed:
  - knowledge.search
  - knowledge.cite
  - brief.compose
inputs:
  - name: question
    required: true
    description: Question the brief should answer.
steps:
  - id: retrieve
    instruction: Search the knowledge base for passages that answer the question.
    tool: knowledge.search
    required: true
    args:
      query: "{{input.question}}"
      limit: 3
  - id: cite
    instruction: Turn the retrieved passages into source citations.
    tool: knowledge.cite
    required: true
    args:
      passages: "{{steps.retrieve.passages}}"
  - id: compose
    instruction: Write a short brief that answers the question using only those citations.
    tool: brief.compose
    required: true
    args:
      question: "{{input.question}}"
      citations: "{{steps.cite.citations}}"
stopConditions:
  - type: max_steps
    maxSteps: 5
    action: halt
  - type: empty_result
    path: steps.retrieve.passages
    action: halt
  - type: signal
    signal: brief.composed
    action: complete
  - type: tool_error
    action: halt
  - type: tool_denied
    action: halt
```

The same document can be JSON. The loader chooses the parser from the file extension (`.json`, `.yaml`, or `.yml`).

## Shipped jobs and tools

| Playbook | Steps | What a run does |
| --- | --- | --- |
| `research` | search, cite, compose | Token-overlap search over `corpus/research-articles.json`, then citations and a brief. An empty retrieval halts before cite. |
| `coding` | lookup, review | Looks up `corpus/code-snippets.json` and notes issues such as `System.out.println`. An empty lookup halts before review. |
| `support-triage` | classify, draft | Classifies a ticket. A critical outage emits `needs.escalation` and stops before a customer reply. The draft tool also refuses `priority: critical`. |

| Tool | Role |
| --- | --- |
| `knowledge.search` | Rank local articles against the question. |
| `knowledge.cite` | Turn passages into source lines. |
| `brief.compose` | Write the brief from those lines only. |
| `code.lookup` | Rank catalog snippets against the task. |
| `code.review` | Record notes for each snippet. |
| `ticket.classify` | Queue, category, priority, and escalation. |
| `ticket.draft_reply` | Draft a reply for a non-critical classification. |

To add a tool, implement `dev.hrutishaa.delegation.tool.Tool`, register it as a Spring bean, and name it in a playbook's `toolsAllowed`. The startup check rejects a playbook that allows a tool the registry does not have.

## Run

Requires JDK 21 and Maven 3.8+.

```bash
mvn test
mvn spring-boot:run
```

The service listens on `SERVER_PORT` (default `8080`). Audit files go to `AUDIT_DIR` (default `./data/audit`). Copy `.env.example` if you want a reminder of those variables. The JVM does not load a `.env` file on its own, and `.env` is gitignored. Do not put real keys in the repo. The commented `LLM_*` lines are placeholders only; this process does not read them.

```bash
curl -s http://localhost:8080/api/playbooks
curl -s http://localhost:8080/api/tools
curl -s http://localhost:8080/api/runs \
  -H 'content-type: application/json' \
  -d '{"playbookId":"research","input":{"question":"How does a playbook stop a run?"}}'
curl -s http://localhost:8080/api/runs \
  -H 'content-type: application/json' \
  -d '{"playbookId":"coding","input":{"task":"logging in a Spring service"}}'
curl -s http://localhost:8080/api/runs \
  -H 'content-type: application/json' \
  -d '{"playbookId":"support-triage","input":{"ticket":"I was charged twice on my last invoice and need a refund"}}'
```

A critical ticket halts instead of drafting:

```bash
curl -s http://localhost:8080/api/runs \
  -H 'content-type: application/json' \
  -d '{"playbookId":"support-triage","input":{"ticket":"Production is down for all customers and we have data loss"}}'
```

`GET /api/runs/{id}` returns the stored run, including the audit log. `GET /actuator/health` is the process health check.

Docker Compose builds the same jar and keeps the audit log in a volume:

```bash
docker compose up --build
```

The host port defaults to `8080`. Set `SERVER_PORT` in the shell to publish a different one.

## Tests

`mvn verify` runs the suite. GitHub Actions uses Temurin 21 (`.github/workflows/ci.yml`).

- Playbook loading covers YAML, JSON, the shipped files, unknown tools, duplicate steps, a missing goal, forward references, and bad stop conditions.
- The allowlist tests cover the guard, a selector that asks for a tool outside the playbook, an allowlisted name that is not registered, required and optional steps, and `tool: auto`.
- Stop-condition tests cover the step budget, a budget that still completes, tool errors, a goal signal, a missing goal, empty retrieval, and escalation.

## Author

Hrutishaa Nanduti
