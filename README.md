# Salary Notebook (Android)

A simple monthly budget notebook. Enter your salary, list what you plan to buy, and the remaining amount is calculated automatically. Everything is saved on the phone. No account or internet is needed.

## Features
- Salary per month, with a currency you choose (EGP by default)
- Add, edit (tap an item) and delete items, with Undo after a delete
- Tick items as bought; shows Salary, Planned, Bought and Remaining
- Remaining turns red if you plan more than your salary
- Move between months; a new month can copy last month's list
- Light and dark mode follow the phone setting
- Data is stored privately on the phone. If Google backup is on, Android backs it up with your app data.

Requires Android 8.0 or newer.

## Option A: build without Android Studio (GitHub, free)
1. Create a free GitHub account and a new repository.
2. Upload all the files in this folder (keep the folder structure, including `.github/workflows/build-apk.yml`).
3. Open the **Actions** tab. The "Build APK" job runs by itself (about 5 minutes).
4. Open the finished run and download **SalaryNotebook-apk** at the bottom. Unzip it to get `app-debug.apk`.
5. Copy the APK to your phone, open it, and allow "Install unknown apps" when asked.

## Option B: Android Studio
1. Install Android Studio, then **File > Open** this folder.
2. Wait for Gradle sync to finish.
3. Connect your phone with USB debugging on and press **Run**, or use **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.

## Where the code is
- `app/src/main/java/com/ahmed/salarynotebook/MainActivity.kt`: the whole app (screen, calculations, saving)
- `app/src/main/res/`: app name, theme and icon
