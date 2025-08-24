# Triage → Jira Issues (Telegram + LLM)

Kotlin app that triages incoming requests (from a Telegram file) into **Jira**: it
parses/normalizes a spec, creates a **Story** linked to an existing **Epic**, creates **Sub-tasks**
(Android / iOS / Sub-task / QA Auto), and replies in Telegram with nice Markdown links.

## Features
- Choose LLM: **Gemini** (Google GenAI SDK) or **DeepSeek** (OpenAI-compatible HTTP) via `--llm` flag
- Parses your *Final Format for Parsing* (RU) directly. If input is free-form, the Agent will normalize it to the format.
- Creates Story, sets **Epic Link**, sets **Story Points**, creates Sub-tasks, assigns **Assignee**,
  writes **developer/tester** roles into description + labels, sets **priority**.
- Replies in Telegram with links to created issues.

> ⚠️ Jira Server/Data Center: **Epic Link** and **Story Points** are custom fields.
> Configure them via env: `EPIC_LINK_FIELD_ID` (e.g. `customfield_10014`) and `STORY_POINTS_FIELD_ID`
> (e.g. `customfield_10002`). These vary per instance.

## Run

### 1) Env vars
Create `.env` or export:
```
JIRA_BASE_URL=https://your-jira.example.com
JIRA_USERNAME=you@example.com
JIRA_API_TOKEN=******

TELEGRAM_BOT_TOKEN=******

# LLM keys
GOOGLE_API_KEY=******          # for Gemini
DEEPSEEK_API_KEY=******        # for DeepSeek

# Jira custom fields
EPIC_LINK_FIELD_ID=customfield_10014
STORY_POINTS_FIELD_ID=customfield_10002

# Defaults for labeling
SOURCE_LABEL=triage-bot
SOURCE_CHANNEL_LABEL=telegram
```

### 2) Build & run (CLI)
```
./gradlew run --args="--mode=file --input=./sample/spec.txt --llm=gemini"
```

### 3) Telegram polling bot
```
./gradlew run --args="--mode=telegram --llm=deepseek"
```
Then send a **text file** with your story/subtasks in the final format.
The bot will parse, create issues, and reply with links.

## CLI flags
```
--mode=telegram|file       # polling bot or process a single file
--input=./path.txt         # required for --mode=file
--llm=gemini|deepseek      # which LLM to use for normalization
--project-key=MSWAT        # optional, if not in file; used as fallback
--dry-run                  # don't call Jira, just show the payload
```

## Final Format (RU)
Keep exactly:
```
СТОРИ: Название стори
ОПИСАНИЕ: Описание стори в формате User Story
ЭПИК: EPIC-XXX
ОЦЕНКА: X SP
ПРИОРИТЕТ: High/Medium/Low

ТИПЫ ПОДЗАДАЧ: [Android], [iOS], [Sub-task], [QA Auto]

ПОДЗАДАЧИ:
- [Тип] Название | @исполнитель | разраб: @dev | тестер: @qa | приоритет: High/Medium/Low | X SP
  Описание (опционально)
```
If a type is omitted, it's treated as `[Sub-task]`.

## Notes
- Sub-task issuetype used for all sub-items; **type** becomes a **label**: `android`, `ios`, `qa-auto` or `sub-task`.
- `developer`/`tester` are echoed in **description** and labels: `dev_<username>`, `qa_<username>`.
- **Assignee** = `@исполнитель`.
- Priorities map verbatim to Jira priorities `High|Medium|Low` (change mapping in `JiraClient.kt` if needed).
- Links to created issues are formatted as: `https://JIRA_BASE_URL/browse/KEY`.

## Dependencies
- Telegram Bot lib (JitPack): `io.github.kotlin-telegram-bot.kotlin-telegram-bot:telegram`  
- Ktor Client 3.1.x (Apache engine)  
- Google GenAI SDK `com.google.genai:google-genai` (Gemini)  
- DeepSeek via OpenAI-compatible HTTP

## Security
Never commit your keys. Use env vars or a secret store.
