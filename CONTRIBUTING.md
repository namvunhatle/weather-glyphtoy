# Contributing

## Commits

[Conventional Commits](https://www.conventionalcommits.org/): `type(scope): imperative summary`

- `type`: `feat`, `fix`, `ci`, `build`, `docs`, `chore`, `refactor`
- `scope` (optional): `toy`, `app`, `weather`, `readme`, ...
- No trailing period, at most 72 characters. The body, if any, explains why.

Example: `fix(weather): keep the last reading when the phone is offline`

## Issues and pull requests

- Bugs, features and planned work each get an issue. Milestones group them by goal.
- One branch per change. Pull requests are squash-merged, so the title becomes the commit on `main`.
- Run `./gradlew test lint assembleDebug assembleRelease` first. The `check` workflow runs the same.

## Never commit

- Nothing's Glyph Matrix SDK (`scripts/fetch-glyph-sdk.sh` downloads it) or artwork from Nothing's apps
- Signing keys, secrets, personal information or real locations from a phone
