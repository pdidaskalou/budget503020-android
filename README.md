# Προϋπολογισμός 50/30/20 — Android

Ανεξάρτητη εφαρμογή Android, γραμμένη από την αρχή σε Kotlin + Jetpack Compose.
Τα δεδομένα μένουν **μόνο στη συσκευή** (χωρίς άδεια internet). Εξαγωγή/εισαγωγή JSON
στην ίδια μορφή με τη web εφαρμογή.

- `app/src/main/java/gr/budget5030/core` — δεδομένα, υπολογισμοί, JSON, Excel, PIN (καθαρό Kotlin, με τεστ)
- `app/src/main/java/gr/budget5030/app` — οθόνες
- Η κατασκευή του APK γίνεται αυτόματα από το GitHub Actions (`.github/workflows/android.yml`).
