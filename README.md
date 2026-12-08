# Ascend: A Life Improvement App

A self-care RPG for Android. Work out, keep your dailies, break bad habits, and level up from Rank E to Rank S.

## Install on your phone

1. Open the **Releases** page of this repo on your phone (the "Ascend (latest build)" release).
2. Download **Ascend.apk**.
3. Open it. Android will ask you to allow installs from your browser or Files app; allow it once.
4. To update later, download the newest Ascend.apk and open it again. Your progress stays, because every build is signed with the same key.

Every push to `main` builds a new APK automatically (see the Actions tab).

## How it plays

- **Dailies**: scheduled habits. Clear them for XP and gold; streaks add up to +40% XP. Each one you miss costs HP at midnight.
- **Habits**: tap **+** for a good rep, **−** when you slip (costs HP).
- **To-dos**: one-off quests.
- **Training log**: log workouts by type, minutes and intensity. XP scales with time and intensity, and sessions heal a little HP.
- **Stats**: STR (workout XP), VIT (max HP, less damage), AGI (gold), INT (quest XP), SEN (critical chance). You get 3 points per level, and stats also grow on their own from quests tagged with them.
- **Penalty Quest**: miss 2 or more dailies in a day and the System issues one. Do a 20+ minute workout and clear every daily that day, or take 15 extra damage.
- **Falling**: hit 0 HP and you lose a level and half your gold.
- **Ranks**: E → D (LV 10) → C (20) → B (35) → A (50) → S (75). Your level is sealed at each threshold until you clear a 7-day Rank Trial.
- **Shop**: Recovery Potion, Streak Shield, Full Restore, plus your own real-life rewards.
- **Records**: XP over the last 14 days, workout minutes by week, best streaks, completion rate.
- **Reminders**: per-daily reminder times and an evening check-in if dailies are still open.
- **Backup**: Settings (gear on the Status screen) copies your whole save as text, and can restore it.

## Building it yourself

Kotlin + Jetpack Compose, min Android 8.0. `gradle :app:assembleRelease` with JDK 17 and the Android SDK.

Rajdhani font © Indian Type Foundry, SIL Open Font License (see `FONT-LICENSE-Rajdhani.txt`).
