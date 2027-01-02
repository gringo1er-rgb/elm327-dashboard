<p align="center">
  <img src="docs/logo.svg" alt="ELM327 Dash Logo" width="112" />
</p>

<h1 align="center">ELM327 Dash</h1>

<p align="center">
  <strong>Tableau de bord automobile moderne pour Android connecté en Bluetooth à un boîtier OBD-II ELM327</strong><br/>
  Compteurs analogiques à aiguilles animées · Interface responsive portrait &amp; paysage · Diagnostic DTC · Mode Démo intégré
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/OBD--II-ELM327%20Bluetooth-00E5FF?style=flat-square&logo=bluetooth&logoColor=white" alt="ELM327 Bluetooth" />
  <a href="https://github.com/gringo1er-rgb/elm327-dashboard/releases/latest">
    <img src="https://img.shields.io/github/v/release/gringo1er-rgb/elm327-dashboard?style=flat-square&color=00E676&label=T%C3%A9l%C3%A9charger%20APK" alt="Télécharger APK" />
  </a>
</p>

<p align="center">
  <img src="docs/banner.png" alt="ELM327 Dash — Tableau de bord OBD-II Bluetooth pour Android" width="100%" />
</p>

## Téléchargement

Téléchargez la dernière version de l'APK directement depuis les [**Releases GitHub**](https://github.com/gringo1er-rgb/elm327-dashboard/releases/latest) (`ELM327Dash-1.3.0.apk`).

---

## Fonctionnalités

- **Compteurs analogiques à aiguilles animées** (`Canvas` Jetpack Compose) :
  - **Compte-tours (RPM)** avec zone d'alerte, zone rouge, valeur numérique intégrée, pic `MAX` et **barre de Shift-Lights 12 LEDs**.
  - **Compteur de vitesse** (`km/h` ou `mph`) avec arc lumineux dynamique et vitesse maximale atteinte.
  - **Petits compteurs analogiques au choix** : bascule en un appui (**Cartes / Compteurs**) pour afficher les valeurs secondaires sous forme de cadrans à aiguilles — **montants depuis la gauche** (température moteur, charge, papillon, carburant, consommation, huile, MAF) ou **bidirectionnels autour d'un zéro vertical à 12 h** selon la grandeur mesurée (Turbo/MAP `−1 ← 0 → +1,5 bar`, air d'admission `−30 ← 0° → +60 °C`, batterie `10,5 ← 13 V → 15,5 V`).
  - Animation fluide par ressort (spring) pour absorber les intervalles de lecture OBD-II sans saccades.
- **Interface responsive (Portrait & Paysage)** :
  - **Mode Paysage / Tablette / Support voiture** : combiné 3 colonnes (Compte-tours à gauche, hub central rapport engagé + shift-lights + trajet + télémétrie, Vitesse à droite).
  - **Mode Portrait** : double cadran côte à côte, barre de statistiques de trajet et grille complète des capteurs moteur.
  - Maintien de l'écran allumé (`FLAG_KEEP_SCREEN_ON`) et rotation fluide sans coupure de la connexion Bluetooth.
- **Connexion Bluetooth ELM327 robuste** :
  - Compatible avec les adaptateurs **ELM327 v1.5 / v2.1** Bluetooth Classic (profil SPP RFCOMM sécurisé avec repli automatique en RFCOMM non sécurisé).
  - Mise en avant automatique des boîtiers OBD/ELM327 dans la liste des appareils appairés et reconnexion automatique optionnelle au dernier boîtier.
  - Polling OBD-II hiérarchisé : lecture prioritaire à haute fréquence pour le régime et la vitesse, fréquence adaptée pour les capteurs secondaires, et désactivation automatique des PIDs non supportés par le véhicule.
- **Informations moteur & trajet en temps réel** :
  - Température liquide de refroidissement (°C / °F) avec alerte surchauffe
  - Tension batterie (`ATRV`) avec alerte sous-tension / surtension
  - Charge moteur (%), position papillon (%), pression d'admission / turbo (bar)
  - Niveau de carburant (%), consommation instantanée estimée (L/100 km), température d'air d'admission, température d'huile et débitmètre d'air (MAF)
  - Rapport de boîte estimé, distance parcourue, vitesse max, régime max et durée du trajet
- **Diagnostic OBD-II (Codes défauts DTC)** :
  - Lecture des codes défauts enregistrés (`Mode 03`) avec descriptions en français (`P0171`, `P0300`, `P0420`, etc.) et effacement sécurisé avec confirmation (`Mode 04`).
- **Multi-véhicules 100 % hors-ligne par VIN (`0902`)** :
  - Lecture automatique du numéro de série (VIN) en Bluetooth (CAN ISO-TP et KWP2000/ISO 9141), décodage hors-ligne de la marque et bascule automatique sur le profil sauvegardé du véhicule (nom personnalisé, motorisation Essence/Diesel/E85, cylindrée, zone rouge, capacité réservoir et jauge virtuelle indépendante).
  - Masquage automatique des capteurs non supportés par le véhicule scanné.
- **Mode Démo intégré** :
  - Simulateur de conduite réaliste (accélérations, passages de rapports, croisière, freinage) permettant de tester et présenter l'application sans véhicule.

---

## Captures d'écran

| Vue Portrait (Cartes) | Vue Portrait (Petits compteurs) | Cockpit Paysage | Diagnostic OBD (DTC) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/portrait.png" alt="Vue Portrait Cartes" width="180" /> | <img src="docs/screenshots/portrait-mini-gauges.png" alt="Vue Portrait Petits compteurs" width="180" /> | <img src="docs/screenshots/landscape.png" alt="Cockpit Paysage" width="360" /> | <img src="docs/screenshots/dtc.png" alt="Diagnostic DTC" width="180" /> |

---

## PIDs OBD-II & commandes ELM327 supportés

| Donnée | Commande / PID | Unité |
| :--- | :---: | :--- |
| Régime moteur (Compte-tours) | `010C` | `tr/min` |
| Vitesse du véhicule | `010D` | `km/h` ou `mph` |
| Température liquide de refroidissement | `0105` | `°C` ou `°F` |
| Charge moteur calculée | `0104` | `%` |
| Position du papillon / accélérateur | `0111` (repli `0145`, `0147`, `0149`, `014A`, `015A`) | `%` |
| Pression absolue admission (MAP / Turbo) | `010B` | `bar` (relatif) |
| Niveau de carburant | `012F` (ou jauge virtuelle persistée) | `%` |
| Consommation instantanée & moyenne | `015E`, `0110` (MAF) ou calcul Speed-Density (`MAP`+`IAT`+`RPM`) | `L/100 km` / `L/h` |
| Température air d'admission (IAT) | `010F` | `°C` ou `°F` |
| Température d'huile moteur | `015C` | `°C` ou `°F` |
| Tension batterie | `ATRV` (repli `0142`) | `V` |
| Statut voyant moteur (MIL) & nombre DTC | `0101` | Compteur |
| Identification véhicule (VIN) | `0902` | 17 caractères (hors-ligne) |
| Lecture / Effacement codes défauts | `03` / `04` | Codes `P`/`C`/`B`/`U` |

---

## Utilisation avec un boîtier ELM327

1. Branchez votre adaptateur **ELM327 Bluetooth** sur la prise OBD-II du véhicule et mettez le contact (ou démarrez le moteur).
2. Appairez le boîtier dans les réglages Bluetooth d'Android (code PIN habituel : `1234` ou `0000`).
3. Ouvrez **ELM327 Dash**, touchez **Connecter ELM327** et sélectionnez votre boîtier.
4. Sans boîtier à portée de main, appuyez simplement sur **Démo** en haut à droite pour lancer la simulation.

---

## Compilation & Tests

Prérequis : **JDK 17** et **Android SDK (API 36)**.

```bash
# Exécuter les tests unitaires (parseur OBD-II / DTC)
./gradlew testDebugUnitTest

# Compiler l'APK debug
./gradlew assembleDebug

# Installer sur un appareil Android connecté en USB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Licence

MIT
