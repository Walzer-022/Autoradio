# Tableau Fiesta

Appli Android pour l'autoradio : affiche en direct carburant, températures (moteur, huile,
admission, extérieur), tension batterie, régime et vitesse, via un adaptateur OBD2 Bluetooth.

## Matériel
- Un adaptateur **ELM327 Bluetooth** (OBD2), branché sur la prise OBD sous le volant
  (côté gauche, au-dessus des pédales sur la Fiesta). Préférer un modèle de marque
  (Vgate iCar, OBDLink, Veepeak) : les clones à 5 € décrochent souvent.

## Installation
1. Copier `apk/TableauFiesta.apk` sur une clé USB, l'ouvrir avec le gestionnaire de fichiers de
   l'autoradio, autoriser « sources inconnues » si demandé.
   Ou via ADB : `adb install apk/TableauFiesta.apk`
2. Contact mis, appairer l'adaptateur dans les réglages Bluetooth de l'autoradio (code 1234 ou 0000).
3. Ouvrir « Tableau Fiesta » → **Adaptateur OBD** → choisir l'adaptateur.
   La connexion est mémorisée et relancée automatiquement ensuite.
4. Bouton **Démo** : valeurs simulées, pour essayer sans adaptateur.

## Couleurs
Vert = normal, orange = à surveiller, rouge = alerte (ex. moteur > 108 °C, batterie < 11,8 V,
carburant < 8 %). Seuils modifiables dans `Capteur.kt`.

## Limites connues
- `n/d` = le calculateur de la voiture ne fournit pas cette donnée. Sur beaucoup de Fiesta,
  **la température d'huile** n'est pas disponible, et **le niveau de carburant** ne l'est que sur
  certaines versions (surtout à partir de 2013).
- La tension batterie est mesurée par l'adaptateur lui-même : elle fonctionne toujours.

## Compiler
```
cd tableau-de-bord && ./gradlew testDebugUnitTest assembleRelease
```
(nécessite le SDK Android, chemin dans `local.properties`)
