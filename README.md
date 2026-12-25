# Art Book 2 (Java)

A simple Android app for collecting and browsing artworks. You can add, view, edit, and delete artworks with their image, artist name, and date. Data is stored locally using SQLite and images are kept as compressed BLOBs.

## Tech stack

- Language: Java (Android)
- UI: Fragments + RecyclerView, Material Components
- Navigation: Jetpack Navigation Component with Safe Args
- Binding: ViewBinding
- Storage: SQLite (hand-written SQL + SQLiteStatement)
- Media: Android Photo Picker (API 33+) and legacy gallery intent with runtime permissions

## App overview

Screens and flow:
- Show: List all artworks in a RecyclerView; tap an item to see details; FloatingActionButton to add a new artwork.
- Detail: Show the full artwork (image, name, artist, date); buttons to Edit or Delete.
- Adding: Create or edit an artwork; pick an image from the gallery/Photo Picker; compress and save to SQLite.

Navigation graph: `res/navigation/graph.xml`
- Start: `ShowFragment`
- Routes: `ShowFragment -> DetailFragment`, `ShowFragment -> AddingFragment`, `DetailFragment -> AddingFragment`, and back actions.

Data model: `model/Art.java`
- id: int
- name: String
- artistName: String
- date: String
- image: Bitmap (stored as PNG-compressed BLOB in DB)

## Requirements

- A recent Android Studio version that supports Android Gradle Plugin 9.5
- Android SDK
- Minimum SDK: 24
- Compile/Target SDK: 37
- JDK 17 or newer to build (the app code targets Java 11)

Permissions (handled at runtime as needed):
- `READ_EXTERNAL_STORAGE` (maxSdkVersion 32)

Package name: `com.receparslan.artbook2`

## Getting started

Clone and open with Android Studio, or build from the terminal.

### Android Studio

1. File > Open… and select the project root.
2. Let Gradle sync, then run the `app` configuration on a device/emulator.

### Terminal (Windows PowerShell)

```powershell
# From the project root
# Build debug APK
.\gradlew.bat assembleDebug

# Install on a connected device/emulator
.\gradlew.bat installDebug
```

If PowerShell execution policy blocks the script, you can run `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` in the same terminal session.

## Project layout

- `app/src/main/java/com/receparslan/artbook2`
  - `view/`
    - `ShowFragment.java` – lists artworks from SQLite and navigates to add/detail
    - `DetailFragment.java` – shows a single artwork and allows edit/delete
    - `AddingFragment.java` – adds/edits an artwork and saves to DB
    - `MainActivity.java` – hosts the navigation graph
  - `adapter/RecyclerAdapter.java` – RecyclerView adapter for artworks
  - `model/Art.java` – data model
- `app/src/main/res`
  - `layout/fragment_show.xml`, `fragment_detail.xml`, `fragment_adding.xml`, `activity_main.xml`
  - `navigation/graph.xml` – Navigation Component graph
- `app/build.gradle` – module config and dependencies
- `build.gradle`, `settings.gradle`, `gradle/` – Gradle wrapper and workspace config

## Notable implementation details

- Uses AndroidX Activity Result APIs.
- On API 33+, uses the system Photo Picker (no storage permission required).
- On API <= 32, requests `READ_EXTERNAL_STORAGE` and launches the legacy gallery intent.
- Large photos are opened in a smaller size, then resized to at most 300px and compressed to PNG before saving.
- The art name and image are required. A short message is shown if something is missing or a database operation fails.
- The selected image is kept when the screen rotates, and the screens scroll in landscape.
- Supports light and dark themes.

## Dependencies (key)

Managed via `gradle/libs.versions.toml` and `app/build.gradle`:
- AndroidX AppCompat, Activity, Fragment, Material, ConstraintLayout, GridLayout
- Navigation Component (fragment, ui) with Safe Args

## Screenshots

| List                                                                  | Detail                                                                    | Add/Edit                                                                 |
|-----------------------------------------------------------------------|---------------------------------------------------------------------------|--------------------------------------------------------------------------|
| <img src="screenshots/list_screen.jpg" width="300" alt="List Screen"> | <img src="screenshots/detail_screen.jpg" width="300" alt="Detail Screen"> | <img src="screenshots/add_screen.jpg" width="300" alt="Add/Edit Screen"> |

## Roadmap / ideas

- Migrate raw SQLite to Room (type-safety, migrations, DAO)
- Use Glide/Coil/Picasso for image handling and caching
- Introduce ViewModel + LiveData/Flow for lifecycle-aware state
- Add unit/UI tests and CI workflow
- Export/Import or share artworks

## License

This project is licensed under the MIT License. See the `LICENSE` file for details.

---

Made with Android Jetpack components and a sprinkle of Material Design.