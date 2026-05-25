# Search Algorithm Tutorial
## How the AI-assisted manicure image search works

This tutorial explains how to design and implement the **search algorithm** for the manicure app.

The purpose of the search feature is:

- a client uploads a reference nail image
- Gemini analyzes that image
- the app compares it to previously uploaded manicure works
- the app ranks the best matching works and businesses

This is an **AI-assisted search**, because Gemini performs the image understanding, while the app performs the similarity calculation.

---

# 1. Basic idea

The app does **not** search using raw image pixels.

Instead, it searches using **structured visual features** extracted by Gemini.

For example, Gemini may analyze an uploaded nail image and return:

```json
{
  "primary_color": "pink",
  "secondary_color": "white",
  "shape": "almond",
  "style": "floral",
  "finish": "glossy",
  "complexity": "medium",
  "tags": ["bridal", "soft", "elegant"]
}
```

This means each image is represented as a structured set of properties.

Then the app compares these properties.

---

# 2. Why use structured analysis instead of raw image comparison?

A full image similarity system usually requires:

- embeddings
- vector databases
- nearest-neighbor search
- model hosting or advanced APIs

That is much more complex.

For a student project with a deadline, a simpler method is:

- use Gemini to classify the image into features
- compare those features using regular Java code

This approach is:

- easier to implement
- easier to explain
- cheaper and faster for MVP
- still legitimately uses AI

---

# 3. Search flow overview

The full search process is:

```text
Client selects reference image
        ↓
Gemini analyzes client image
        ↓
App loads candidate works from Firestore
        ↓
App compares query analysis with each stored work
        ↓
App gives each work a similarity score
        ↓
App sorts results by score
        ↓
Optionally groups them by business
        ↓
Displays top matches
```

---

# 4. Data used in matching

Each stored work in Firestore contains fields such as:

- `primaryColor`
- `secondaryColor`
- `shape`
- `style`
- `finish`
- `complexity`
- `tags`

The client reference image is analyzed into the same structure.

So the comparison becomes:

- query analysis vs stored work analysis

---

# 5. Example of query image analysis

Suppose the client uploads this type of manicure:

- pink and white
- almond shape
- floral style
- glossy finish
- medium complexity
- bridal / soft tags

Gemini might return:

```json
{
  "primary_color": "pink",
  "secondary_color": "white",
  "shape": "almond",
  "style": "floral",
  "finish": "glossy",
  "complexity": "medium",
  "tags": ["bridal", "soft", "elegant"]
}
```

---

# 6. Example stored work item

A stored work in Firestore may look like:

```json
{
  "businessId": "biz123",
  "imageUrl": "https://...",
  "primaryColor": "pink",
  "secondaryColor": "white",
  "shape": "almond",
  "style": "floral",
  "finish": "matte",
  "complexity": "medium",
  "tags": ["bridal", "soft", "romantic"]
}
```

The app compares the two sets of values.

---

# 7. Weighted scoring approach

The simplest and best approach for this MVP is **weighted attribute matching**.

This means that some categories are more important than others.

For example:

- `style` matters a lot
- `shape` matters a lot
- `finish` matters somewhat
- `tags` matter somewhat
- colors matter too
- complexity matters a little

A possible scoring system:

- same `style` → +30
- same `shape` → +20
- same `finish` → +15
- same `primaryColor` → +15
- same `secondaryColor` → +10
- same `complexity` → +10
- each overlapping tag → +5

This creates a total similarity score.

---

# 8. Example score calculation

## Query image
- style = floral
- shape = almond
- finish = glossy
- primary color = pink
- secondary color = white
- complexity = medium
- tags = bridal, soft, elegant

## Stored work
- style = floral
- shape = almond
- finish = matte
- primary color = pink
- secondary color = white
- complexity = medium
- tags = bridal, soft, romantic

## Score
- style match = +30
- shape match = +20
- finish mismatch = +0
- primary color match = +15
- secondary color match = +10
- complexity match = +10
- overlapping tags (`bridal`, `soft`) = +10

## Total
```text
30 + 20 + 15 + 10 + 10 + 10 = 95
```

This is a high match.

---

# 9. Why not ask Gemini to generate the final score?

It may seem tempting to ask Gemini to calculate a score, but for this project that is not ideal.

Reasons:

- Gemini is good at classification, not stable ranking logic
- numeric scores from LLMs can be inconsistent
- it is harder to debug
- it adds complexity and token usage
- scoring is easier and more reliable in Java

So the best design is:

- Gemini extracts structured features
- Java calculates similarity score

---

# 10. Work-level results vs business-level results

There are two ways to present results.

## Option A — work-level results
The app displays:
- top matching images
- with their business name

This is easiest.

## Option B — business-level results
The app displays:
- ranked businesses
- with top 2–3 matching works

This is better UX because the user ultimately wants a business, not just a photo.

A good solution is:
- first score works
- then aggregate results by business

---

# 11. Business-level ranking

Once each work gets a score, we can group works by `businessId`.

For each business:
- collect all matching works
- sort them by score
- keep the top 3
- compute a business score

---

# 12. Best business score formula for MVP

A very good MVP formula is:

```text
business score = average of top 3 work scores
```

If the business has fewer than 3 works, average the available ones.

Why this is good:
- simple
- fair
- rewards consistency
- better than using only one lucky image

---

# 13. Example business ranking

## Business A work scores
- 95
- 91
- 88
- 60

Top 3 average:

```text
(95 + 91 + 88) / 3 = 91.3
```

## Business B work scores
- 97
- 70
- 55

Top 3 average:

```text
(97 + 70 + 55) / 3 = 74
```

Even though Business B has the single highest score, Business A is a more consistent match overall.

So Business A should rank higher.

---

# 14. Match breakdown model

Instead of keeping only one total score, it is useful to keep the score of each category.

This helps:
- debugging
- explanation
- UI display
- algorithm improvement later

Example `MatchBreakdown` fields:

- `styleScore`
- `shapeScore`
- `finishScore`
- `primaryColorScore`
- `secondaryColorScore`
- `complexityScore`
- `tagScore`
- `totalScore`

This makes the algorithm transparent.

---

# 15. Example Java scoring method

```java
private int calculateTagScore(List<String> queryTags, List<String> workTags) {
    if (queryTags == null || workTags == null) return 0;

    Set<String> querySet = new HashSet<>();
    for (String tag : queryTags) {
        if (tag != null) {
            querySet.add(tag.trim().toLowerCase());
        }
    }

    int score = 0;
    for (String tag : workTags) {
        if (tag != null && querySet.contains(tag.trim().toLowerCase())) {
            score += 5;
        }
    }

    return score;
}
```

And matching helper:

```java
private boolean safeEquals(String a, String b) {
    if (a == null || b == null) return false;
    return a.trim().equalsIgnoreCase(b.trim());
}
```

---

# 16. Example full breakdown logic

```java
public MatchBreakdown calculateMatchBreakdown(NailAnalysis query, WorkItem work) {
    int styleScore = safeEquals(query.getStyle(), work.getStyle()) ? 30 : 0;
    int shapeScore = safeEquals(query.getShape(), work.getShape()) ? 20 : 0;
    int finishScore = safeEquals(query.getFinish(), work.getFinish()) ? 15 : 0;
    int primaryColorScore = safeEquals(query.getPrimaryColor(), work.getPrimaryColor()) ? 15 : 0;
    int secondaryColorScore = safeEquals(query.getSecondaryColor(), work.getSecondaryColor()) ? 10 : 0;
    int complexityScore = safeEquals(query.getComplexity(), work.getComplexity()) ? 10 : 0;
    int tagScore = calculateTagScore(query.getTags(), work.getTags());

    return new MatchBreakdown(
            styleScore,
            shapeScore,
            finishScore,
            primaryColorScore,
            secondaryColorScore,
            complexityScore,
            tagScore
    );
}
```

---

# 17. Search result model

Each result can be represented by:

- `WorkItem`
- `MatchBreakdown`

This makes it easy to:
- sort by score
- show top results
- show explanation text

---

# 18. Optional explanation text

A nice improvement is to generate a human-readable explanation using your own code.

Example:

> “Matched because both designs are floral, almond-shaped, glossy, and share bridal/pink features.”

This is better than asking Gemini for explanation every time.

---

# 19. Firestore strategy for search

For small MVP datasets, you can:

- load all active works
- score locally on device
- sort results locally

This is simplest.

For larger datasets, you can pre-filter:
- same style
- or tags overlap
- then locally rank the smaller set

For a student MVP, local ranking over a small collection is perfectly fine.

---

# 20. Why this search approach is good

This search algorithm is good because:

- it is simple
- it uses AI meaningfully
- it is explainable
- it avoids complex infrastructure
- it is realistic for an Android student project

It also gives a strong presentation statement:

> “The app uses Gemini to extract structured manicure features from images, then applies a weighted similarity algorithm to rank the most relevant works and businesses.”

---

# 21. Final summary

## Gemini does:
- image understanding
- structured classification

## Firestore stores:
- uploaded works
- analysis fields

## Java search logic does:
- score calculation
- result sorting
- business ranking

## Best business ranking:
- average of top 3 matching works

This gives you a complete AI-assisted search system that is practical, clear, and deadline-friendly.