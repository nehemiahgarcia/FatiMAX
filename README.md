# FlappyMax

FlappyMax is a playful Wear OS mini-game inspired by the classic tap-to-fly arcade formula. The project started as a fun classmate-themed experiment: the player controls "Max," a custom pixel-art character, flying through an OLFU-inspired school background while avoiding pipe obstacles.

Even though the idea is intentionally lighthearted, the project demonstrates a complete game loop built with Kotlin and Jetpack Compose: real-time rendering, tap input, gravity-based movement, obstacle spawning, collision detection, scoring, sound effects, and vibration feedback.

## Screenshots

![FlappyMax Start Screen](docs/screenshots/start-screen.png)

![FlappyMax Gameplay](docs/screenshots/gameplay.png)

## Project Overview

The goal of FlappyMax was to recreate the simple and addictive feel of Flappy Bird while personalizing the experience with school-themed visuals and a custom character. Instead of using a game engine, the game is implemented directly in Jetpack Compose using a `Canvas` and a coroutine-driven frame loop.

The app is configured as a standalone Wear OS application, making it a compact arcade-style game for smartwatch-sized screens.

## Key Features

- Tap-to-fly gameplay with gravity and flap velocity.
- Custom Max pixel-art sprite rendered as the player character.
- OLFU-themed scrolling background with a simple parallax effect.
- Randomized pipe gaps and continuous obstacle movement.
- Collision detection between the player and pipe rectangles.
- Score and high score tracking during gameplay.
- Start, playing, and game-over states.
- Sound effects for flap, score, start, and death events using `SoundPool`.
- Vibration feedback on collision using Android's `Vibrator` API.
- Wear OS-friendly UI using Wear Compose Material components.

## Tech Stack

| Area | Technologies |
| --- | --- |
| Language | Kotlin |
| UI Framework | Jetpack Compose |
| Wear UI | Wear Compose Material |
| Rendering | Compose `Canvas`, `ImageBitmap`, custom frame loop |
| Input | Compose tap gestures |
| Feedback | Android `SoundPool`, `Vibrator`, `VibrationEffect` |
| Build Tool | Gradle Kotlin DSL |
| IDE | Android Studio |

## Gameplay Logic

The core game logic is implemented in:

```text
app/src/main/java/com/example/flappymax/presentation/MainActivity.kt
```

The game loop uses `withFrameNanos` inside a `LaunchedEffect` to update movement every frame. Each frame applies gravity to the player, scrolls the background, moves pipes, spawns new obstacles, checks collisions, and updates the score.

Basic flow:

```text
Tap input
    -> update player velocity
    -> apply gravity every frame
    -> move pipes left
    -> detect score or collision
    -> render updated game state on Canvas
```

## Project Structure

```text
FlappyMax/
+-- app/src/main/java/com/example/flappymax/presentation/
|   +-- MainActivity.kt        # Screens, game loop, rendering, physics, collision logic
|   `-- theme/Theme.kt         # Compose theme setup
+-- app/src/main/res/drawable/
|   +-- max.png                # Player sprite
|   +-- olfu.png               # Game background
|   `-- fatimax.png            # Start screen logo
+-- app/src/main/res/raw/      # Game sound effects
+-- docs/screenshots/          # README screenshots
`-- app/build.gradle.kts       # Android/Wear OS build configuration
```

## Installation Guide

### Prerequisites

- Android Studio
- JDK 17 or Android Studio's bundled JBR
- Android SDK with API 36
- Wear OS emulator or physical Wear OS device

> Note: This app declares `android.hardware.type.watch` and requires the Wear OS shared library. It should be run on a Wear OS emulator/device, not a regular phone emulator.

### Run in Android Studio

1. Open the `FlappyMax` folder in Android Studio.
2. Let Gradle sync the project.
3. Select a Wear OS emulator or connected Wear OS device.
4. Click **Run**.

### Build from Terminal

If Java and Android SDK are already configured:

```bash
./gradlew assembleDebug
```

If using Android Studio's bundled JBR on macOS:

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
ANDROID_HOME="$HOME/Library/Android/sdk" \
./gradlew assembleDebug
```

The debug APK will be generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## What I Learned

FlappyMax helped me practice building game mechanics without relying on a dedicated game engine. I learned how to use Compose Canvas for frame-by-frame drawing, manage game state with Compose state APIs, tune gravity and velocity values, detect collisions with rectangles, and combine visual feedback with audio and vibration.

It also gave me experience adapting an arcade-style interaction to a small Wear OS screen, where spacing, readability, and simple controls matter a lot.

## Future Improvements

- Add persistent high score storage.
- Add difficulty scaling as the score increases.
- Improve sprite animation during flaps.
- Add a pause state.
- Add a proper Wear OS emulator screenshot workflow for release assets.
- Add unit tests for collision and scoring logic.

## Status

The project builds successfully with Gradle and is intended as a personal/portfolio mini-game project.
