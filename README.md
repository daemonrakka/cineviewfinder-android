# CineViewfinder — Storyboard Cinéma & Viseur de Champ Android

![CineViewfinder — Director's Viewfinder & Storyboard Android](https://lynxhub.cloud/wp-content/uploads/2026/12/cineviewfinder-android-cover.webp)

Application Android native (**Kotlin · Jetpack Compose · Material 3**) destinée aux réalisateurs, chefs opérateurs et photographes pour le **repérage photo**, la création de **storyboards** et l'utilisation d'un **viseur de champ technique (Director's Viewfinder)** directement sur le terrain.

## Fonctionnalités clés

### 1. Gestion de Projets & Sécurité
- **Tableau de bord responsive** : grille de projets avec titre, date de modification, compteur de plans et miniature.
- **Verrouillage par mot de passe** : protection individuelle d'un projet lors de sa création ou depuis ses options, avec dérivation lente **PBKDF2-HMAC-SHA256** (120 000 itérations + sel aléatoire 128 bits), stockage chiffré dans `EncryptedSharedPreferences` / **Android Keystore (`AES256_GCM`)** et déverrouillage **biométrique** optionnel (`BiometricPrompt`).
- **Opérations CRUD complètes** : créer, renommer, dupliquer (avec copie isolée des photos) et supprimer un projet.

### 2. Module Caméra & Viseur de Champ (Director's Viewfinder)
- **Optimisation Paysage (et 100 % fonctionnel en Portrait)** : affichage immersif plein écran avec rails de commandes latéraux accessibles au pouce.
- **Grille des tiers** : activée par défaut dès l'ouverture du viseur, désactivable d'un seul tap.
- **Télémétrie temps réel (HUD discret)** :
  - **Inclinaison (Tilt / Pitch)**, **niveau à bulle horizontal (Roll)** et **cap boussole (Azimut)** via `SensorManager` (`TYPE_ROTATION_VECTOR` + fallback accéléromètre/magnétomètre).
  - **Posemètre Lux + EV100** : valeur en Lux (`Sensor.TYPE_LIGHT` si présent) + calcul **EV100** temps réel depuis l'exposition **CameraX / Camera2Interop** (`ISO`, vitesse d'obturation, ouverture) — avec bascule automatique sans interruption si le capteur de lumière matériel est absent ou masqué.
  - **Optique & Focales simulées** : détection de la focale réelle et équivalente 35mm (`CameraCharacteristics`) + cadres *framelines* simulés (`24mm`, `35mm`, `50mm`, `85mm`, `135mm`).
  - **Localisation GPS** : coordonnées en format **DMS** ou **Décimal** via `FusedLocationProviderClient`.
- **Capture figée à l'instant T** : les photos sont enregistrées dans le stockage interne privé de l'application (`filesDir/shots/`) avec sauvegarde instantanée de toute la télémétrie dans **Room**.

### 3. Storyboard Drag & Drop & Éditeur de Plan
- **Vue Grille / Timeline responsive** (`WindowSizeClass`) avec réorganisation par **glisser-déposer** (`sh.calvin.reorderable`) et **renumérotation automatique** optionnelle des plans.
- **Éditeur complet** : bascule entre **Mode Viseur (HUD superposé)** et **Photo propre**, annotations de tournage (scène, plan, valeur de plan, mouvement caméra, notes réalisation / éclairage / audio) et ajustement manuel des métadonnées techniques sur plateau.
- **Exports** : export d'un plan avec bandeau **Slate cinéma** (JPEG) ou export du **storyboard complet en PDF**.

### 4. Interface & Thèmes
- Design sobre inspiré des moniteurs de tournage, **Thème sombre par défaut** pour préserver la vision nocturne, avec sélecteur **Sombre / Clair / Système** dans les paramètres.

## Stack Technique

- **Langage & UI** : Kotlin 2.1, Jetpack Compose (BOM 2024.12.01), Material 3 + `WindowSizeClass`
- **Architecture** : MVVM / Clean Architecture, `StateFlow`, Coroutines, **Hilt** (DI)
- **Caméra** : CameraX 1.4.1 + Camera2 Interop
- **Persistance & Préférences** : Room 2.6.1 (KSP), DataStore Preferences
- **Capteurs & GPS** : `SensorManager`, Google Play Services Location (`FusedLocationProviderClient`)
- **Sécurité** : Android Keystore, `EncryptedSharedPreferences`, `androidx.biometric`
- **Drag & Drop & Images** : `sh.calvin.reorderable`, Coil Compose, `ExifInterface`

## Compilation & Installation

```bash
# Compiler l'APK Debug et exécuter les tests unitaires
gradle :app:assembleDebug :app:testDebugUnitTest

# Installer sur un appareil Android connecté via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Prérequis : JDK 17+, Android SDK `compileSdk = 35` (`minSdk = 26`).
