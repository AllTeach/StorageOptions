# Cloudinary Image Upload Setup Guide for Android Java

This tutorial explains how to set up a simple Android Java app to upload images to Cloudinary using the Cloudinary Android SDK.

It also shows how to keep your Cloudinary values out of GitHub by using `local.properties`.

---

## What this project does

The app will:

1. let the user choose an image from the device
2. display the image in an `ImageView`
3. upload the image to Cloudinary
4. return the uploaded image URL

---

## Why use this setup

Firebase Storage may require billing setup, including a credit card.  
For a student project or a simple Android app, Cloudinary is a good alternative.

This project uses:

- **Cloudinary Android SDK**
- **unsigned upload preset**
- **local.properties** for local configuration
- **BuildConfig** to access local values in Java code

---

## Important security note

Do **not** place your Cloudinary API secret inside your Android app.

This project uses an **unsigned upload preset**, which is much simpler for student/demo apps.

### Safe to use in this setup
- cloud name
- unsigned upload preset

### Never put in the app
- API secret

---

# Step 1: Create a Cloudinary account

1. Sign up for a Cloudinary account
2. Open the Cloudinary dashboard
3. Find your:
   - **Cloud name**
   - **API Key**
   - **API Secret**

For this project, you only need:

- **Cloud name**
- **Unsigned upload preset**

---

# Step 2: Create an unsigned upload preset

1. In Cloudinary, open **Settings**
2. Open the **Upload** tab
3. Scroll to **Upload presets**
4. Click **Add upload preset**
5. Give it a name, for example:

   `student_app_unsigned`

6. Set **Signing Mode** to:

   `Unsigned`

7. Save the preset

You will use this preset name inside your Android app.

---

# Step 3: Add the Cloudinary dependency

In `app/build.gradle`, add the Cloudinary Android SDK dependency:

```gradle
implementation 'com.cloudinary:cloudinary-android:2.3.1'
```

Also make sure your other Android dependencies are present.

---

# Step 4: Add internet permission

In `src/main/AndroidManifest.xml`, add:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Without this, the app cannot upload images.

---

# Step 5: Store Cloudinary values safely

Before uploading your project to GitHub, do **not** hardcode your real Cloudinary values in Java files.

Instead, use `local.properties`.

---

# Step 6: Add `local.properties` to `.gitignore`

Make sure `.gitignore` contains:

```gitignore
/local.properties
```

This prevents your local Cloudinary values from being committed to GitHub.

> In many Android projects, this is already included by default, but check to be sure.

---

# Step 7: Add your real values to `local.properties`

Open the file `local.properties` in the project root and add:

```properties
cloudName=your_real_cloud_name
uploadPreset=your_real_unsigned_upload_preset
```

Example:

```properties
cloudName=mycloud123
uploadPreset=student_app_unsigned
```

---

# Step 8: Read `local.properties` in `app/build.gradle`

Add this near the top of `app/build.gradle`:

```gradle
def localProperties = new Properties()
def localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(new FileInputStream(localPropertiesFile))
}
```

This loads your local values into Gradle.

---

# Step 9: Expose values with `buildConfigField`

Inside the `defaultConfig` block of `app/build.gradle`, add:

```gradle
buildConfigField "String", "CLOUD_NAME", "\"${localProperties.getProperty('cloudName', 'YOUR_CLOUD_NAME')}\""
buildConfigField "String", "UPLOAD_PRESET", "\"${localProperties.getProperty('uploadPreset', 'YOUR_UNSIGNED_UPLOAD_PRESET')}\""
```

This makes the values available inside Java as:

- `BuildConfig.CLOUD_NAME`
- `BuildConfig.UPLOAD_PRESET`

If `local.properties` is missing, the app will use the placeholder defaults.

---

# Step 10: Use `BuildConfig` in `MainActivity.java`

Instead of hardcoding your values like this:

```java
private static final String CLOUD_NAME = "YOUR_CLOUD_NAME";
private static final String UPLOAD_PRESET = "YOUR_UNSIGNED_UPLOAD_PRESET";
```

Use this:

```java
private static final String CLOUD_NAME = BuildConfig.CLOUD_NAME;
private static final String UPLOAD_PRESET = BuildConfig.UPLOAD_PRESET;
```

This keeps real values out of your source code.

---

# Step 11: Initialize Cloudinary

In `MainActivity.java`, initialize Cloudinary like this:

```java
Map<String, String> config = new HashMap<>();
config.put("cloud_name", CLOUD_NAME);
MediaManager.init(this, config);
```

This sets up the Cloudinary SDK for uploads.

> If the activity is recreated, `MediaManager` may already be initialized.  
> You can wrap initialization in a `try/catch` block to avoid errors.

Example:

```java
try {
    Map<String, String> config = new HashMap<>();
    config.put("cloud_name", CLOUD_NAME);
    MediaManager.init(this, config);
} catch (IllegalStateException e) {
    // already initialized
}
```

---

# Step 12: Let the user choose an image

Use an image picker with:

```java
ActivityResultLauncher<String> imagePickerLauncher =
        registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) {
                selectedImageUri = uri;
                imageView.setImageURI(uri);
            }
        });
```

Then launch it like this:

```java
imagePickerLauncher.launch("image/*");
```

This opens the gallery and allows the user to choose an image.

---

# Step 13: Upload the selected image

Use the Cloudinary SDK upload call:

```java
MediaManager.get().upload(selectedImageUri)
        .unsigned(UPLOAD_PRESET)
        .callback(new UploadCallback() {
            @Override
            public void onStart(String requestId) {
            }

            @Override
            public void onProgress(String requestId, long bytes, long totalBytes) {
            }

            @Override
            public void onSuccess(String requestId, Map resultData) {
            }

            @Override
            public void onError(String requestId, ErrorInfo error) {
            }

            @Override
            public void onReschedule(String requestId, ErrorInfo error) {
            }
        })
        .dispatch();
```

This uploads the selected image using your unsigned preset.

---

# Step 14: Get the uploaded image URL

In `onSuccess`, Cloudinary returns upload result data.

To get the uploaded image URL:

```java
Object secureUrl = resultData.get("secure_url");
if (secureUrl != null) {
    txtUrl.setText(secureUrl.toString());
}
```

The `secure_url` is the HTTPS link for the uploaded image.

You can save this URL in a database or use it later to display the image.

---

# Step 15: GitHub-safe project setup summary

Before pushing to GitHub:

## Keep these out of source code
- real cloud name
- real upload preset
- API secret

## Safe project structure
- real values stored in `local.properties`
- `.gitignore` includes `/local.properties`
- Java uses `BuildConfig.CLOUD_NAME`
- Java uses `BuildConfig.UPLOAD_PRESET`

---

# Step 16: Example configuration summary

## `.gitignore`
```gitignore
/local.properties
```

## `local.properties`
```properties
cloudName=my_real_cloud_name
uploadPreset=my_unsigned_upload_preset
```

## `app/build.gradle`
```gradle
def localProperties = new Properties()
def localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(new FileInputStream(localPropertiesFile))
}
```

Inside `defaultConfig`:

```gradle
buildConfigField "String", "CLOUD_NAME", "\"${localProperties.getProperty('cloudName', 'YOUR_CLOUD_NAME')}\""
buildConfigField "String", "UPLOAD_PRESET", "\"${localProperties.getProperty('uploadPreset', 'YOUR_UNSIGNED_UPLOAD_PRESET')}\""
```

## `MainActivity.java`
```java
private static final String CLOUD_NAME = BuildConfig.CLOUD_NAME;
private static final String UPLOAD_PRESET = BuildConfig.UPLOAD_PRESET;
```

---

# Step 17: Common mistakes

## Mistake 1: Using API secret in Android app
Do not do this. The API secret must stay private.

## Mistake 2: Forgetting internet permission
Without internet permission, upload will fail.

## Mistake 3: Preset is not unsigned
If the upload preset is not configured as unsigned, direct upload from Android will fail.

## Mistake 4: Wrong cloud name
Make sure you use the actual **cloud name** from the Cloudinary dashboard.

## Mistake 5: Committing real values to GitHub
Always keep real values in `local.properties`, not in Java source files.

---

# Step 18: Which value is the cloud name?

The **cloud name** is visible in your Cloudinary dashboard.

It is **not**:
- your email
- your username
- your API key
- your API secret

If your image URL looks like this:

```text
https://res.cloudinary.com/mycloud123/image/upload/...
```

then the cloud name is:

```text
mycloud123
```

---

# Step 19: Signed vs unsigned uploads

## Unsigned uploads
- easier
- no backend required
- good for student/demo apps

## Signed uploads
- more secure
- requires your own backend server
- better for production apps

For this project, **unsigned uploads** are the easiest choice.

---

# Final notes

This setup is a good fit for:
- student projects
- simple Android apps
- prototypes
- apps that need image upload without Firebase Storage billing

If you later want stronger security, you can move to a signed upload architecture using your own backend.

---