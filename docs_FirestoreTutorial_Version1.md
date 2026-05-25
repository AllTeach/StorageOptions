# Firestore Tutorial
## How to store businesses and uploaded manicure works in Firestore

This tutorial explains how to design Firestore for the manicure app.

The app has two main data types:

1. **Business profiles**
2. **Uploaded nail work images**

The goal is to store them in a way that supports:

- easy uploads
- easy reading
- easy search
- easy scaling
- clean Java model classes

---

# 1. Why use Firestore?

Firestore is a cloud NoSQL document database provided by Firebase.

It is suitable for Android apps because:

- it integrates well with Firebase Authentication
- it is easy to read/write from Android
- it works well with document-style app data
- it is flexible for small and medium projects
- it supports real-time updates if needed

For this project, Firestore is a good choice because we need to store:

- business information
- image metadata
- Gemini analysis results
- searchable manicure attributes

---

# 2. Firestore data model basics

Firestore stores data in:

- **collections**
- **documents**

A collection contains many documents.

Example:

```text
businesses/{businessId}
works/{workId}
```

Here:
- `businesses` is a collection
- `businessId` is a document ID
- `works` is another collection
- `workId` is a document ID

Each document contains fields.

---

# 3. Recommended collections for this app

The recommended Firestore structure is:

```text
users/{userId}
businesses/{businessId}
works/{workId}
```

---

# 4. What each collection means

## `users`
Stores account-level information.

Example:
- email
- name
- role

## `businesses`
Stores business/manicurist profile information.

Example:
- business name
- city
- phone
- description
- owner user ID

## `works`
Stores one uploaded manicure image per document.

Example:
- business ID
- Cloudinary image URL
- Gemini analysis fields

---

# 5. Why use a separate `works` collection?

This is a very important design decision.

Each uploaded manicure image should be stored as a separate document in a top-level `works` collection.

Example:

```text
works/{workId}
```

### Why this is good:
- each work is easy to update
- each work is easy to delete
- clients can search across all businesses
- easy to filter by fields like `style`, `shape`, `tags`

### Why not store works inside the business document?
Avoid this:

```json
{
  "name": "Nails by Dana",
  "works": [
    {...},
    {...}
  ]
}
```

This is bad because:
- documents grow too large
- harder to query globally
- harder to update one work item
- poor long-term design

So the correct approach is:

- one business = one business document
- one uploaded nail image = one work document

---

# 6. Recommended document structure

## `users/{userId}`

Example:

```json
{
  "id": "user123",
  "email": "student@example.com",
  "fullName": "Dana Levi",
  "role": "business_owner"
}
```

---

## `businesses/{businessId}`

Example:

```json
{
  "id": "biz123",
  "ownerUserId": "user123",
  "name": "Dana Nails Studio",
  "city": "Tel Aviv",
  "phone": "050-1234567",
  "description": "Specialized in bridal, floral and gel nail designs",
  "profileImageUrl": "https://..."
}
```

---

## `works/{workId}`

Example:

```json
{
  "id": "work456",
  "businessId": "biz123",
  "imageUrl": "https://res.cloudinary.com/...",
  "cloudinaryPublicId": "work_456",
  "primaryColor": "pink",
  "secondaryColor": "white",
  "shape": "almond",
  "style": "floral",
  "finish": "glossy",
  "complexity": "medium",
  "tags": ["bridal", "soft", "elegant"],
  "createdAt": "timestamp",
  "active": true
}
```

---

# 7. Why store Gemini analysis fields directly in `works`?

Because these fields will be used for search.

For example:
- style
- shape
- colors
- tags

Keeping them directly in the document makes them easy to:
- query
- read
- compare
- display

This is better for MVP than storing one huge raw JSON string.

---

# 8. Why use Java model classes?

Instead of only using `Map<String, Object>`, it is better to create Java classes such as:

- `User`
- `Business`
- `NailAnalysis`
- `WorkItem`

### Benefits:
- cleaner code
- easier reading/writing
- better structure
- easier Firestore object mapping
- easier for maintenance and presentation

---

# 9. Suggested Java model relationships

## User
Represents the account.

## Business
Represents the business profile.

## WorkItem
Represents one uploaded manicure image.

## NailAnalysis
Represents Gemini’s output.

Important design note:

A business should usually **not inherit from User**.  
Instead, the business should contain:

```java
private String ownerUserId;
```

This is better than inheritance because:
- a user account and a business profile are different concepts
- one user may own a business
- search works better with separate entities

---

# 10. Firestore write flow

After image upload and Gemini analysis, the app should:

1. create a `WorkItem`
2. generate a Firestore document ID
3. save the work into `works/{workId}`

Example code concept:

```java
FirebaseFirestore db = FirebaseFirestore.getInstance();
String workId = db.collection("works").document().getId();
```

Then create the object and save it.

---

# 11. Example save method

```java
private void saveWorkToFirestore(String businessId,
                                 String imageUrl,
                                 String cloudinaryPublicId,
                                 NailAnalysis analysis) {

    FirebaseFirestore db = FirebaseFirestore.getInstance();
    String workId = db.collection("works").document().getId();

    WorkItem workItem = WorkItem.fromAnalysis(
            workId,
            businessId,
            imageUrl,
            cloudinaryPublicId,
            analysis,
            com.google.firebase.Timestamp.now()
    );

    db.collection("works")
            .document(workId)
            .set(workItem)
            .addOnSuccessListener(unused -> {
                txtStatus.setText("Firestore save complete");
            })
            .addOnFailureListener(e -> {
                txtStatus.setText("Firestore save failed: " + e.getMessage());
            });
}
```

---

# 12. Why use generated document IDs?

Firestore document IDs should usually be unique.

Using:

```java
db.collection("works").document().getId()
```

lets Firestore generate a unique ID without writing the document yet.

This is useful because:
- no collisions
- easy to use
- common best practice

---

# 13. Recommended fields in `WorkItem`

A good `WorkItem` should contain:

- `id`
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
- `createdAt`
- `active`

This supports:
- display
- filtering
- ranking
- future deletion/archive logic

---

# 14. Why include `active`?

Sometimes you do not want to permanently delete an item immediately.

Instead, you can mark it:

```json
"active": false
```

Then search only shows active works.

This is useful for:
- hiding removed content
- soft delete
- admin moderation later

---

# 15. Reading works from Firestore

To load all works:

```java
FirebaseFirestore db = FirebaseFirestore.getInstance();

db.collection("works")
        .whereEqualTo("active", true)
        .get()
        .addOnSuccessListener(queryDocumentSnapshots -> {
            List<WorkItem> works = new ArrayList<>();
            for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                WorkItem workItem = doc.toObject(WorkItem.class);
                if (workItem != null) {
                    works.add(workItem);
                }
            }
        });
```

This is how Firestore maps documents into Java model objects.

---

# 16. Reading works for a specific business

To show only one business’s gallery:

```java
db.collection("works")
        .whereEqualTo("businessId", businessId)
        .whereEqualTo("active", true)
        .get()
```

This is useful for:
- business profile pages
- dashboard galleries
- edit/delete screens

---

# 17. Reading business documents

To load a business profile:

```java
db.collection("businesses")
        .document(businessId)
        .get()
        .addOnSuccessListener(documentSnapshot -> {
            Business business = documentSnapshot.toObject(Business.class);
        });
```

---

# 18. Firestore query limitations and practical advice

Firestore is powerful, but not all complex ranking should happen in Firestore.

For this project:

## Good in Firestore:
- filtering by `businessId`
- filtering by `active`
- filtering by `style`
- simple field matching

## Better in Java code:
- weighted similarity score
- grouping by business
- top 3 business average score
- sorting by custom AI score

So use Firestore for:
- storage
- retrieval
- basic filtering

and use Java for:
- custom search ranking

---

# 19. Security and ownership idea

Later, if using Firebase Authentication, each business profile can be linked to a user by:

```json
"ownerUserId": "firebase_uid_here"
```

Then your security rules can ensure:
- users can edit only their own business
- users can add works only to their own business

For the MVP, this can be simplified first if needed.

---

# 20. Example full upload-storage flow

```text
User selects image
      ↓
Upload image to Cloudinary
      ↓
Receive secure_url and public_id
      ↓
Analyze image with Gemini
      ↓
Parse NailAnalysis
      ↓
Create WorkItem
      ↓
Save WorkItem into Firestore works collection
```

---

# 21. Why this Firestore design is good

This design is good because it is:

- normalized enough for an app
- easy to understand
- easy to search
- compatible with Gemini-based ranking
- flexible for future features

It also clearly separates responsibilities:

- `users` = accounts
- `businesses` = business profiles
- `works` = uploaded manicure images

---

# 22. Final summary

## Use these collections:
- `users`
- `businesses`
- `works`

## Store each uploaded image as:
- one separate `WorkItem` document

## Do not store:
- all works inside one business document
- only raw JSON strings without fields
- business as inheritance from user

## Best model approach:
- separate Java classes
- Firestore documents mapped to those classes

This is the cleanest and most practical structure for your project.