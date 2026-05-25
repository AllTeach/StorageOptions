# Gemini Manager Tutorial for Android
## How to analyze uploaded manicure images with Gemini after Cloudinary upload

This tutorial explains how to connect your Android app to the **Gemini API** after an image is uploaded to **Cloudinary**.

The goal is:

1. The manicurist selects an image
2. The app uploads it to Cloudinary
3. The app sends the image to Gemini
4. Gemini returns a structured JSON analysis
5. The app parses the JSON into Java objects
6. The app stores the result in Firestore and/or uses it for search

---

# 1. Why use Gemini here?

In this project, Cloudinary is responsible for:

- storing the image
- giving us a hosted URL
- managing image delivery

Gemini is responsible for:

- **understanding what is inside the image**
- generating structured information such as:
  - primary color
  - secondary color
  - nail shape
  - style
  - finish
  - complexity
  - tags

So the responsibilities are separated:

- **Cloudinary** = storage
- **Gemini** = AI analysis
- **Firestore** = database storage of structured results

This is a clean and practical architecture for a student project.

---

# 2. Why not use Gemini for upload?

Gemini is **not** an image hosting service.

Even if Gemini can receive an image as input, that is only for **analysis**.  
It does not replace Cloudinary.

That is why the correct flow is:

```text
Select image → Upload to Cloudinary → Analyze with Gemini → Save result
```

---

# 3. General architecture

```text
Android Activity
   ↓
Cloudinary Upload
   ↓
Cloudinary secure_url received
   ↓
GeminiManager sends image + prompt to Gemini API
   ↓
Gemini returns JSON analysis
   ↓
App parses JSON into NailAnalysis object
   ↓
Save WorkItem to Firestore
```

---

# 4. What is GeminiManager?

`GeminiManager` is a helper Java class that hides the networking logic.

Instead of writing HTTP code directly inside `MainActivity`, we create a dedicated class that:

- builds the JSON request
- converts the image to Base64
- sends the HTTP request
- receives the Gemini response
- returns the result through a callback

This is better software design because:

- code is cleaner
- activity stays simpler
- network logic is reusable
- easier to debug and maintain

---

# 5. Why use a separate thread?

In Android, **network operations must not run on the main UI thread**.

If we make an HTTP request on the main thread, Android can throw an exception like:

- `NetworkOnMainThreadException`

and even if it does not crash immediately, it can freeze the UI.

So networking should run on:

- a separate thread
- or another async mechanism

For this project, using:

```java
new Thread(() -> {
    ...
}).start();
```

is a simple and valid solution.

---

# 6. Why do we need `runOnUiThread()`?

Even though the network call must run in the background, UI updates must happen on the **main thread**.

For example, these actions should happen on the UI thread:

- setting `TextView` text
- showing results
- updating status messages
- displaying errors in views

That is why after receiving a response, we often do:

```java
runOnUiThread(() -> {
    txtStatus.setText("Analysis complete");
});
```

So the rule is:

- **networking** → background thread
- **UI updates** → main thread

---

# 7. Why use a callback interface?

The Gemini request is asynchronous.

That means the response does not arrive immediately.

So instead of returning a value directly like:

```java
String response = classifyImage(...);
```

we use a callback interface.

Example:

```java
public interface GeminiCallback {
    void onResponse(String response);
}
```

This means:

- the request starts
- the app continues running
- when the response is ready, `onResponse(...)` is called

This is a common Android pattern.

---

# 8. HTTP theory: what happens when we call Gemini?

The app sends an HTTP POST request to the Gemini API endpoint.

Example endpoint:

```text
https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=YOUR_API_KEY
```

### Important parts:
- `https://` → secure HTTP
- `generativelanguage.googleapis.com` → Google API server
- `v1beta` → API version
- `models/gemini-2.5-flash` → which Gemini model we use
- `:generateContent` → endpoint for generating a response
- `?key=...` → API key used for authentication

---

# 9. Why POST and not GET?

We use **POST** because we are sending a request body.

The request body includes:
- the text prompt
- the image data
- generation settings

A GET request is not suitable for this kind of structured payload.

---

# 10. Request body structure

Gemini expects JSON in a format like this:

```json
{
  "contents": [
    {
      "parts": [
        {
          "inlineData": {
            "mimeType": "image/jpeg",
            "data": "BASE64_IMAGE_DATA"
          }
        },
        {
          "text": "Analyze this nail image and return JSON..."
        }
      ]
    }
  ],
  "generationConfig": {
    "responseMimeType": "application/json"
  }
}
```

---

# 11. Explanation of the JSON request

## `contents`
This is the main conversation input sent to Gemini.

## `parts`
A message can contain multiple parts.

In our case:
- first part = image
- second part = text instruction

## `inlineData`
This is how we send the image content directly inside the request.

It includes:
- `mimeType`
- `data` as Base64 string

## `generationConfig`
This tells Gemini how to format the response.

If we use:

```json
"responseMimeType": "application/json"
```

then Gemini is encouraged to return JSON instead of plain text.

---

# 12. Why convert the image to Base64?

HTTP JSON cannot contain raw binary image bytes directly.

So we convert the bitmap into:

1. JPEG bytes
2. Base64 string

That Base64 string is inserted into the JSON request.

Example flow:

```text
Bitmap → JPEG byte[] → Base64 string → JSON request
```

---

# 13. Why send both image and prompt?

The image alone is not enough.

We also need to tell Gemini **what kind of output we want**.

For example:

- not a story
- not a paragraph
- not a caption

Instead, we want **structured manicure analysis**

So the prompt guides the model.

---

# 14. Prompt design theory

A good prompt should be:

- clear
- specific
- strict about output format
- limited to relevant categories

For this project, a good prompt is something like:

```text
Analyze this nail design image and return ONLY valid JSON.
Do not add markdown, explanations, or extra text.
Use exactly this JSON structure:
{
  "primary_color": "string",
  "secondary_color": "string",
  "shape": "string",
  "style": "string",
  "finish": "string",
  "complexity": "low|medium|high",
  "tags": ["string"]
}
Classify the manicure only by what is visible in the image.
```

This is important because if the prompt is vague, the model may return:
- paragraphs
- explanations
- inconsistent output

---

# 15. JSON schema vs prompt-defined JSON

There are two main approaches.

## Option A — prompt-defined JSON
You describe the expected JSON structure inside the prompt.

Example:

```text
Return this structure:
{
  "style": "string",
  "shape": "string"
}
```

### Pros
- simpler
- easier for students
- enough for MVP

### Cons
- slightly less strict

## Option B — response schema
You send a formal JSON schema in `generationConfig`.

Example concept:

```json
{
  "generationConfig": {
    "responseMimeType": "application/json",
    "responseSchema": {
      "type": "object",
      "properties": {
        "style": { "type": "string" }
      }
    }
  }
}
```

### Pros
- stricter
- more structured

### Cons
- more code
- more complexity

For this project, **prompt-defined JSON + `responseMimeType=application/json`** is a very reasonable choice.

---

# 16. GeminiManager implementation

Below is a practical `GeminiManager` example.

```java
package com.example.cloudinaryupload;

import android.graphics.Bitmap;
import android.util.Base64;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiManager {

    public interface GeminiCallback {
        void onResponse(String response);
    }

    private final String apiKey;
    private final OkHttpClient httpClient;

    private static final String MODEL_ID = "gemini-2.5-flash";
    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/"
                    + MODEL_ID + ":generateContent";

    public GeminiManager(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient();
    }

    public void classifyNailImage(Bitmap bitmap, @NonNull GeminiCallback callback) {
        new Thread(() -> {
            try {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream);
                byte[] imageBytes = outputStream.toByteArray();
                String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);

                String prompt =
                        "Analyze this nail design image and return ONLY valid JSON. " +
                        "Do not add markdown, explanations, or extra text. " +
                        "Use exactly this JSON structure: " +
                        "{ " +
                        "\"primary_color\": \"string\", " +
                        "\"secondary_color\": \"string\", " +
                        "\"shape\": \"string\", " +
                        "\"style\": \"string\", " +
                        "\"finish\": \"string\", " +
                        "\"complexity\": \"low|medium|high\", " +
                        "\"tags\": [\"string\"] " +
                        "} " +
                        "The classification must be based only on visible nail design properties.";

                JSONObject root = new JSONObject();
                JSONArray contents = new JSONArray();
                JSONObject content = new JSONObject();
                JSONArray parts = new JSONArray();

                JSONObject imagePart = new JSONObject();
                JSONObject inlineData = new JSONObject();
                inlineData.put("mimeType", "image/jpeg");
                inlineData.put("data", base64Image);
                imagePart.put("inlineData", inlineData);
                parts.put(imagePart);

                JSONObject textPart = new JSONObject();
                textPart.put("text", prompt);
                parts.put(textPart);

                content.put("parts", parts);
                contents.put(content);
                root.put("contents", contents);

                JSONObject generationConfig = new JSONObject();
                generationConfig.put("responseMimeType", "application/json");
                root.put("generationConfig", generationConfig);

                MediaType mediaType = MediaType.parse("application/json; charset=utf-8");
                RequestBody body = RequestBody.create(root.toString(), mediaType);

                String url = BASE_URL + "?key=" + apiKey;

                Request request = new Request.Builder()
                        .url(url)
                        .post(body)
                        .addHeader("Content-Type", "application/json")
                        .build();

                try (Response response = httpClient.newCall(request).execute()) {
                    String responseBody = response.body() != null ? response.body().string() : "";

                    if (!response.isSuccessful()) {
                        callback.onResponse("Error " + response.code() + ": " + responseBody);
                        return;
                    }

                    callback.onResponse(responseBody);
                }
            } catch (Exception e) {
                callback.onResponse("Exception: " + e.getMessage());
            }
        }).start();
    }
}
```

---

# 17. Step-by-step explanation of the code

## Step 1 — callback interface
```java
public interface GeminiCallback {
    void onResponse(String response);
}
```

This lets the activity receive the Gemini result asynchronously.

---

## Step 2 — create bitmap bytes
```java
ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream);
byte[] imageBytes = outputStream.toByteArray();
```

This converts the selected image into JPEG bytes.

---

## Step 3 — convert to Base64
```java
String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);
```

This prepares the image for inclusion in JSON.

---

## Step 4 — create prompt
The prompt defines the expected analysis.

---

## Step 5 — build request JSON
We build:
- image part
- text part
- generationConfig

---

## Step 6 — create HTTP request with OkHttp
```java
Request request = new Request.Builder()
        .url(url)
        .post(body)
        .addHeader("Content-Type", "application/json")
        .build();
```

---

## Step 7 — execute request
```java
Response response = httpClient.newCall(request).execute();
```

This sends the HTTP request and waits for the response.

---

## Step 8 — return response through callback
```java
callback.onResponse(responseBody);
```

This sends the raw result back to the activity.

---

# 18. How to call GeminiManager after Cloudinary upload

After Cloudinary upload succeeds, you usually already have:
- `selectedBitmap`
- `secureUrl`
- maybe `publicId`

Then:

```java
geminiManager.classifyNailImage(selectedBitmap, response -> {
    runOnUiThread(() -> {
        handleGeminiResponse(response);
    });
});
```

This is important:
- Gemini request runs in background thread
- UI update runs in main thread

---

# 19. Why not update UI directly inside GeminiManager?

Because `GeminiManager` should not know about:
- `TextView`
- `Activity`
- layout details

It should only:
- send request
- return result

This keeps the code modular.

---

# 20. Parsing the Gemini response

Gemini usually wraps the generated content inside a larger JSON response.

So the response may look conceptually like this:

```json
{
  "candidates": [
    {
      "content": {
        "parts": [
          {
            "text": "{ \"primary_color\": \"pink\", ... }"
          }
        ]
      }
    }
  ]
}
```

So first we extract the `text`, then parse that text as JSON.

Example:

```java
private void handleGeminiResponse(String response) {
    try {
        JSONObject root = new JSONObject(response);
        JSONArray candidates = root.getJSONArray("candidates");
        JSONObject firstCandidate = candidates.getJSONObject(0);
        JSONObject content = firstCandidate.getJSONObject("content");
        JSONArray parts = content.getJSONArray("parts");
        String jsonText = parts.getJSONObject(0).getString("text");

        NailAnalysis analysis = parseNailAnalysis(jsonText);

        txtStatus.setText("Gemini analysis complete");
        txtAnalysis.setText(analysis.toString());

    } catch (Exception e) {
        txtStatus.setText("Gemini parse error");
        txtAnalysis.setText(response);
    }
}
```

---

# 21. Parsing into a Java model class

We parse the JSON text into `NailAnalysis`.

Example:

```java
private NailAnalysis parseNailAnalysis(String jsonText) throws Exception {
    JSONObject json = new JSONObject(jsonText);

    String primaryColor = json.optString("primary_color", "");
    String secondaryColor = json.optString("secondary_color", "");
    String shape = json.optString("shape", "");
    String style = json.optString("style", "");
    String finish = json.optString("finish", "");
    String complexity = json.optString("complexity", "");

    List<String> tags = new ArrayList<>();
    JSONArray tagsArray = json.optJSONArray("tags");
    if (tagsArray != null) {
        for (int i = 0; i < tagsArray.length(); i++) {
            tags.add(tagsArray.optString(i));
        }
    }

    return new NailAnalysis(
            primaryColor,
            secondaryColor,
            shape,
            style,
            finish,
            complexity,
            tags
    );
}
```

---

# 22. Full integration flow after upload

## Inside activity:
1. user chooses image
2. image is uploaded to Cloudinary
3. on upload success:
   - get `secure_url`
   - call `GeminiManager.classifyNailImage(...)`
4. on Gemini response:
   - parse JSON
   - create `NailAnalysis`
   - save Firestore `WorkItem`

---

# 23. What to store in Firestore

Each uploaded work should save:

- business ID
- Cloudinary image URL
- Cloudinary public ID
- Gemini analysis result

Example fields:
- `businessId`
- `imageUrl`
- `cloudinaryPublicId`
- `primaryColor`
- `secondaryColor`
- `shape`
- `style`
- `finish`
- `complexity`
- `tags`

This allows later search and ranking.

---

# 24. Error handling recommendations

When working with Gemini, always handle these cases:

## API error
Example:
- invalid API key
- quota exceeded
- network failure

## malformed response
Example:
- JSON not in expected format

## null or empty response
Always check before parsing.

A safe student approach is:
- show error in `TextView`
- log the raw response
- do not crash the app

---

# 25. Why this design is good for the project

This design is good because:

- it shows real AI integration
- it is modular
- it is understandable in a report/presentation
- it does not require hosting your own model
- it supports future search features

It is also easier to explain academically:

> “The mobile app uploads manicure images to Cloudinary for storage.  
> Then the image is sent to the Gemini API for multimodal analysis.  
> Gemini returns structured JSON describing visual manicure attributes.  
> These attributes are stored in Firestore and later used to rank similar businesses and works.”

---

# 26. Summary

## What Cloudinary does
- stores image
- provides URL

## What Gemini does
- analyzes the image
- returns structured manicure metadata

## What Firestore does
- stores searchable data

## Why use a manager class
- separates networking from UI

## Why use callback
- asynchronous response handling

## Why use a background thread
- avoid blocking the UI

## Why use `runOnUiThread`
- UI can only be safely updated on main thread

---

# 27. Suggested next improvements

After this works, good next steps are:

1. create a `FirestoreRepository`
2. save analysis automatically after upload
3. create search scoring logic
4. rank businesses by best matching works
5. allow manual correction of Gemini tags if needed

---

# 28. Final takeaway

For this project, the best architecture is:

```text
Android UI
   ↓
Cloudinary upload
   ↓
Gemini analysis
   ↓
Firestore save
   ↓
Search and ranking
```

This is practical, modular, and strong enough for a student AI-assisted application.