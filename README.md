# DevPulse

Full-control native Android GitHub client, code editor, CI/CD build log diagnostics & self-updating app built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Clean Architecture**.

## Architecture
- `:domain` — Pure Kotlin models, repository contracts, and use cases (`ParseBuildLogErrorsUseCase`, `ParseWorkflowDispatchInputsUseCase`, `CompareVersionsUseCase`)
- `:core` — Material 3 theme (Light, Dark, AMOLED, Dynamic Color), reusable state views (`Loading`, `Empty`, `Error`, `OfflineBanner`), and build log / code UI components
- `:data` — Retrofit GitHub REST API, OkHttp auth/enterprise interceptor, Room offline cache, `EncryptedSharedPreferences` token store, DataStore preferences, APK update downloader
- `:app` — Jetpack Compose navigation, Hilt DI, WorkManager CI alerts, Jetpack Glance home screen widget, `FileProvider` APK self-updater

## Key Features
- **Multi-Method GitHub Auth**: Personal Access Token (PAT), Browser Device Flow, OAuth 2.0 Web Flow (`devpulse://oauth-callback`), multi-account switcher, Biometric lock
- **Full Repo Control**: Create repos (Public/Private), toggle visibility, edit metadata/topics/default branch, archive/delete, collaborators, Actions secrets, branches, commits & diffs, releases
- **In-App Code Editor & Push**: File tree browser, create/edit/delete files, line numbers, undo/redo, find & replace, atomic commit & push (direct or new branch + PR)
- **Actions CI/CD & Build Error Parser**: Live/auto-refresh runs, dynamic `workflow_dispatch` inputs, step timeline, rerun/cancel/delete logs, artifacts, error extraction + **Fix in Code Editor**
- **Inbox**: PR diff viewer, Approve/Comment/Request Changes, Merge (Merge/Squash/Rebase), Issues & comments, Notifications
- **Self-Updater**: Checks GitHub Releases (`mdshahiid09-bit/DevPulse`), downloads signed APK with progress, and launches Android package installer
