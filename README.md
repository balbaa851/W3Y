# W3Y
Everything is in this one folder, no sub-folders.

## Upload to GitHub
1. Make a new GitHub repo. Upload ALL the files in this folder to the main page of the repo (drag them in).
2. Also upload your two files next to them: `nsfw.tflite` (the model) and `google-services.json` (from Firebase).
3. GitHub only runs builds from one special path. In the repo press Add file > Create new file, type `.github/workflows/build.yml` as the name, paste the text of `build.yml`, and commit.
4. Actions tab > latest run > Artifacts > W3Y-apk. Install it on your phone.

## Firebase setup for Google sign-in (once)
- Add an Android app with package `com.kidshield.app` and SHA-1 `2F:23:74:FE:1F:71:DA:51:E6:06:9E:71:EF:AE:4E:74:8E:89:A6:BC`.
- Turn on Google under Authentication, create a Firestore database, and use this rule:
  `match /users/{uid} { allow read, write: if request.auth != null && request.auth.uid == uid; }`
- Download `google-services.json` and put it in this folder.
