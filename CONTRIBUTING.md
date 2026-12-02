# Contributing to KabirUI

Thanks for helping improve **KabirUI**!

## Branch Workflow

- **`next`** (default branch) — All new features, bug fixes, and improvements land here first.
- **`main`** — Production release branch (live website & Play Store release).

Please **always target `next`** when opening a Pull Request.

## How to Contribute

1. **Fork** `kabir-invents/KabirUI` on GitHub.
2. Create a branch from `next` (e.g. `fix/widget-crash` or `feat/new-clock`).
3. Test your changes:
   - **Android unit tests:** `cd android && ./gradlew :app:testDebugUnitTest`
   - **Android debug build:** `cd android && ./gradlew :app:assembleDebug`
   - **API tests:** `node --test tests/feedback-api.test.js`
4. Open a **Pull Request** into **`next`** with a clear description of what changed and why.
