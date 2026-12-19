# AGENTS.md

Working notes for coding agents on this repository. They add to the user's
global instructions; where the two disagree, the user's win.

## Building and running

- The desktop app builds with JDK 25 (`/usr/lib/jvm/java-25-openjdk`; set
  `JAVA_HOME` if yours lives elsewhere).
- `scripts/run-dev.sh` runs this worktree's desktop build in a profile of its
  own (`OCTO_PROFILE_DIR`, lock included), safely beside the installed stable
  app. Sign in against the real server there; keep scrobbling off in that
  profile so test listening does not scrobble.

## Testing & CI Guardrails

### Local Testing (Opt-In Only)
- **Do not run test suites by default.** Skip `:desktop:test`, UI test suites, and full Android/Desktop test sweeps after normal changes. Rely on fast, targeted compile checks (such as `./gradlew --no-daemon :desktop:compileKotlin` or `:app:compileDebugKotlin`) and leave runtime verification to manual testing unless explicitly asked.
- **When tests are explicitly requested:** Run only the specific test class needed—never the full 342-class / 2,400+ suite (a full `:desktop:test` run takes ~25 minutes; never start it in the foreground).
- **Desktop test wrapper:** Always wrap requested local desktop tests with `env -u WAYLAND_DISPLAY xvfb-run -a` (e.g., `env -u WAYLAND_DISPLAY xvfb-run -a ./gradlew --no-daemon :desktop:test --tests ...`) so Compose Desktop UI windows render off-screen instead of popping up over KDE Wayland.
- Helpful targeted tests when explicitly requested:
  - Source-scanning tests (fast): `SizesTest`, `ColorLiteralsTest`, `CrispIconSourceTest`, `FetchHandoffTest`, `NotInLibraryMarkTest`.
  - Scene tests: `PlayerRhythmTest`, `TitleRowTest`, `A11yTest` (save screenshots with `OCTO_SHOTS=1` to `build/shots` or `OCTO_SHOTS_DIR`).
  - Diff any failure list against pre-existing baseline failures in `FOLLOW-UPS.md` before investigating.
- Shared components have many consumers. Before changing `RatingStars`, `PlayButton`, `IconAction`, or the bottom bar, list every call site carefully.

### CI & Release Workflows
- **Keep tests out of release pipelines:** Never add `:desktop:test` or heavy test suites to `.github/workflows/desktop-installers.yml` or `.github/workflows/android-release.yml`. Full Linux tests belong strictly in `.github/workflows/desktop-tests.yml` (`workflow_dispatch` only—never on push, PR, or tag).
- **Linux-only Desktop CI:** Keep `desktop-installers.yml` on `ubuntu-24.04` only, building `ter0music-<version>-linux-x64.tar.gz` (plus `.AppImage` only when explicitly requested). Never re-add `windows-latest`, `macos-15`, `crash-test-mac`, or unused formats (DEB, RPM, Flatpak, Pacman, portable zip).
- **Preserve build caching:** Keep `gradle/actions/setup-gradle` (`cache-provider: basic`, `cache-read-only: false`, with `cache: gradle` omitted from `actions/setup-java`) and `Swatinem/rust-cache` intact, along with `--build-cache --parallel`.
- **Avoid extra dry runs:** Do not trigger `workflow_dispatch` runs unless a workflow file itself changed. Note that `workflow_dispatch` on `android-release.yml` is a dry run only—publishing requires a `v*` tag (Android → `Ter0zak/zer0play-releases`) or a `ter0-v*` tag (Desktop → `Ter0zak/zer0play`).
- **No GitHub Actions monitoring unless explicitly asked:** Do not watch, poll, schedule follow-up timers, or run `gh run` / `gh release` verification checks after pushing commits or release tags unless the user explicitly asks you to check or monitor a GitHub Actions run. Push the branch/tags, provide the Manual Test Checklist, and finish immediately.
- **Transient runner network & cold tag-cache failures:** Because GitHub Actions scopes caches by ref, new tag builds (`refs/tags/ter0-v*` and `refs/tags/v*`) can only restore caches saved on the same tag or on `refs/heads/main` (from a `workflow_dispatch` run on `main`). `cache-read-only: false` lets tag runs save caches for reruns on the same tag, but a fresh tag with no `main` cache still resolves Gradle plugins and dependencies over the runner's network. If a release run fails early with `Plugin [id: 'org.jetbrains.kotlin.plugin.compose', ...] was not found` or `Couldn't connect to server` when `build.gradle.kts` / `settings.gradle.kts` / `gradle/libs.versions.toml` did not change (or when the sibling Android/Desktop workflow succeeded on the same commit), treat it as a transient GitHub runner network hiccup and rerun failed jobs (`gh run rerun <run-id> --failed --repo Ter0zak/zer0play`) instead of churning tags or build files.

## Working habits

- Do not write a new file and `chmod` it in the same batch of parallel tool
  calls; sequence them.
- Prefer one consolidated `rg` pass over repeated broad greps when locating
  symbols and paths.
- **Always include a Manual Test Checklist:** Whenever finishing a batch of
  changes or preparing a new version, always remind the user of every
  user-facing update included and provide a short bulleted checklist of what to
  manually test (for both Desktop and Android, as applicable) so nothing gets
  overlooked.

## Shipping & Release Automation

- When asked to ship/merge: commit on the worktree branch, fast-forward merge
  into `main`, update `work` (`git branch -f work main`), push `origin main`,
  and remove the temporary worktree.
- When explicitly asked to release: verify `main` is clean, follow the repo
  version/release-notes conventions, create and push the release tag so GitHub
  Actions builds and publishes it. Never force-push or rewrite history.
  - **Desktop (`ter0-v<version>`)**: `.github/workflows/desktop-installers.yml`
    is **Linux-only** (`ubuntu-24.04`) and skips the full `:desktop:test` suite
    by default so tagging goes straight to building `:desktop:createDistributable`,
    packaging only the Linux installer tarball
    (`ter0music-<version>-linux-x64.tar.gz`), and publishing it directly to
    `Ter0zak/zer0play`. The manual full Linux test suite lives in
    `.github/workflows/desktop-tests.yml` (`workflow_dispatch` only).
  - **Android (`v<version>`)**: bump `versionCode` and `versionName` in
    `app/build.gradle.kts` and push an annotated `v<version>` tag (e.g.
    `v1.0.1`). `.github/workflows/android-release.yml` builds and verifies the
    signed APK (`zer0play-android-<version>.apk`) in `Ter0zak/zer0play` and
    publishes it to `Ter0zak/zer0play-releases` for Obtainium. Running
    `android-release.yml` via `workflow_dispatch` is a dry-run build/verify
    check only and does not publish a release.
