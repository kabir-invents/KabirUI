# Home Studio developer request prototype

Home Studio in the QA APK uses a deterministic local fixture. It recognizes “bottom” for initial placement and “move” or “remove” for a selected item. The fixture uses no model. This document is a future developer smoke test with synthetic input, separate from Android and CI.

1. On a developer-controlled machine, use the official OSS Sign in with ChatGPT implementation. Let the user complete the system-browser consent for the intended ChatGPT account or workspace. Use a persisted opaque host ID, loopback callback, fresh PKCE S256, state and nonce, and the issued client ID. Validate the ID token and the granted plan scopes before selecting the connection. Follow the official scope, refresh, and revocation rules. Use an OS-backed credential store. Keep credentials out of the repository, shell history, CI, terminal arguments, and diagnostics. [Registration and sign-in](https://developers.openai.com/siwc/token-sharing-open-source/sign-in) · [Accounts and sessions](https://developers.openai.com/siwc/token-sharing-open-source/profiles-and-sessions)
2. From that authorized developer process, use its in-memory access token to list eligible models at `GET https://api.openai.com/v1/models`. Select a visible model slug from the response, then submit this synthetic request to `POST https://api.openai.com/v1/responses` with the same bearer credential. [Models and inference](https://developers.openai.com/siwc/token-sharing-open-source/models-and-inference)
3. Parse streamed text as a small proposed layout, and require `response.completed`. Treat failure, incomplete output, unknown IDs, overlap, and out-of-bounds cells as a rejected draft. The only permitted operation in this prototype is proposing a layout. Preview and explicit Apply remain Android responsibilities.

```json
{
  "model": "<visible model slug from the authorized account>",
  "input": [{
    "role": "user",
    "content": "Propose one 4-column, 6-row home layout using only sample_calendar, sample_camera, and clock. Return JSON only, an array of objects with id, x, y, w, h. Apps occupy 1 by 1, clock occupies 4 by 2. Zero-based coordinates, no overlap. These are synthetic fixture names."
  }],
  "store": false,
  "stream": true
}
```

The request omits tools and accepts layout suggestions as data only. This fixture uses no installed-app inventory, wallpaper images, filesystem access, app mutation, or hosted MCP. The future integration needs an explicit account/plan state, user-facing usage controls, scope and eligibility checks, and disconnect support before live use. [OSS plan usage overview](https://developers.openai.com/siwc/token-sharing-open-source) · [Preview limitations](https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations)
