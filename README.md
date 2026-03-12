# Chat

Android chat client with OpenAI-compatible API, chat groups, and memory files.

## Features
- Text, voice, image, and file inputs.
- Displays AI text and image outputs.
- OpenAI-compatible API config via `base_url`, `api_key`, and `model`.
- Optional single "main" chat or grouped conversations.
- Per-chat `mem.md` used as system context.

## Configure
Edit `app/src/main/assets/config.json` or use the in-app Settings screen.

## Build
```
./gradlew :app:assembleDebug
```

## Test
```
./gradlew test
```
