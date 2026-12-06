# Storage Explorer Ultimate — GitHub workflows

This bundle adds automated AI code review, Android CI, Android release builds,
CodeQL scanning, and Dependabot updates.

## Repository status when this bundle was prepared

The target repository `AzrilBagus0/Storage-Explorer-Ultimate` was reachable, but
GitHub reported that its Git repository was empty. This ZIP therefore contains
workflow/configuration files only; it does not contain the Android app source,
Gradle wrapper, or an APK. Add the application project before expecting CI or
release builds to succeed.

## 1. Add the files

Extract this ZIP. Upload/merge the contents into the root of:

`https://github.com/AzrilBagus0/Storage-Explorer-Ultimate`

Keep the `.github` directory and its `workflows` subdirectory. On GitHub mobile,
use **Add file → Upload files**, select the extracted files, and commit them to
`main`.

## 2. Configure ChatGPT Code Review

1. Create an OpenAI API key at https://platform.openai.com/api-keys.
2. In the repository, open **Settings → Secrets and variables → Actions**.
3. Add a repository secret:
   - Name: `OPENAI_API_KEY`
   - Value: your OpenAI API key
4. Do not put the key in source code, workflow YAML, or `.genai-review.yml`.

The ChatGPT review runs on non-draft pull requests when opened or updated.
It posts up to 8 actionable inline findings and uploads a run-log artifact.
The GitHub-provided `GITHUB_TOKEN` is used; no personal GitHub token is needed.

**Billing:** ChatGPT subscriptions do not include API usage. OpenAI API usage
is billed separately. Review sends the changed code diff to the configured
provider. Do not use it for confidential code unless that data transfer is
acceptable.

## 3. Add the Android project

The CI and release workflows expect a standard Android Gradle project at the
repository root, including:
- `gradlew` and `gradle/wrapper/`
- `settings.gradle` or `settings.gradle.kts`
- root `build.gradle` or `build.gradle.kts`
- one or more Android application modules

The workflows use JDK 17 and run `./gradlew test` and `./gradlew assembleDebug`.
If your project needs a different JDK or custom Gradle tasks, adjust the YAML.

## 4. Build an APK

- **Android CI** runs on pushes and pull requests to `main`, `master`, or
  `develop`. Its debug APK appears under the workflow run's **Artifacts**.
- **Android Release** runs when you push a tag such as `v1.0.0`, or manually
  from the Actions tab. It builds `assembleRelease`, uploads the APK artifact,
  and creates a GitHub Release for version tags.

The release APK is unsigned unless your Android project signs it itself.
For Play Store distribution, configure secure signing with repository secrets
and a signing step; never commit a keystore or passwords.

## 5. CodeQL and Dependabot

CodeQL scans Java/Kotlin source. Dependabot checks Gradle and GitHub Actions
dependencies weekly. Review and test dependency update pull requests before
merging.

## 6. Suggested first test

1. Add the Android source and Gradle wrapper.
2. Add `OPENAI_API_KEY`.
3. Push a small feature branch.
4. Open a Pull Request into `main`.
5. Check **Actions → ChatGPT Code Review** and the PR's **Files changed** tab.
6. Check the **Android CI** run for compilation and unit-test results.

## Workflows included

| File | Purpose |
|---|---|
| `.github/workflows/chatgpt-code-review.yml` | OpenAI-powered PR review |
| `.github/workflows/android-ci.yml` | Unit tests and debug APK |
| `.github/workflows/android-release.yml` | Release APK and GitHub Release |
| `.github/workflows/codeql.yml` | Java/Kotlin security analysis |
| `.github/dependabot.yml` | Dependency update PRs |
| `.genai-review.yml` | AI reviewer defaults |
