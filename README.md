# MadaGestion pour Windows

Version PC de MadaGestion, l'application de gestion et de comptabilité pour petites entreprises. Mêmes fonctions que la version Android, dans une interface pensée pour grand écran et clavier.

> **État : version de test (1.9.x).** L'installateur est généré automatiquement par GitHub Actions. Faites une sauvegarde avant tout usage réel.

## Fonctions

- **Tableau de bord** : chiffre d'affaires et résultat mis en avant, trésorerie, stock, alertes.
- **Ventes et achats** : factures, avoirs, brouillons, validation, règlement au comptant, suivi des échéances et des retards.
- **Règlements** : encaissements et décaissements, avances, imputations, annulation par contrepassation.
- **Stocks** : articles, quantités, coût moyen pondéré, valeur du stock, mouvements, ajustements.
- **Tiers** : clients et fournisseurs avec solde exact, factures ouvertes, frais, ristournes, relevé de compte.
- **Comptabilité** : écritures, plan comptable, périodes et exercices, situation initiale, contrôles d'intégrité.
- **Rapports** : états financiers, avec export Excel et CSV.
- **Impression et PDF** : factures et listes, via le navigateur (Ctrl+P, « Enregistrer au format PDF »).
- **Sauvegarde et restauration** d'un fichier `.db`, y compris celui d'un téléphone Android. Écran de bienvenue au premier lancement pour reprendre ses données.

## Interface PC

- Menu latéral, plein écran, affichage adapté aux écrans HD (zoom réglable).
- Tableaux triables avec recherche, filtres et volet de détail (stocks, tiers, ventes, achats, règlements, écritures).
- Raccourcis :

| Raccourci | Action |
|---|---|
| `Ctrl+1` à `Ctrl+9` | Ouvrir un volet du menu |
| `Ctrl+N` | Nouveau (facture, achat, encaissement, article, tiers, écriture) |
| `Ctrl+Maj+N` | Nouveau décaissement (écran Règlements) |
| `Ctrl+,` | Paramètres |
| `Ctrl+=` / `Ctrl+-` / `Ctrl+0` | Taille de l'interface : plus grand / plus petit / automatique |
| `Alt+←` | Écran précédent |

## Installation

1. Ouvrez l'onglet **Actions**, choisissez la dernière exécution réussie, puis téléchargez l'artefact `MadaGestion-Windows-<version>`. Sur une release, téléchargez directement les fichiers.
2. Dézippez, puis lancez l'installateur `.exe` (ou le `.msi`).
3. Windows peut afficher « SmartScreen » : l'installateur n'est pas signé. Cliquez sur « Informations complémentaires », puis « Exécuter quand même ».
4. Une version portable (`.zip`) est aussi fournie : dézippez et lancez `MadaGestion.exe`.

**Mise à jour** : installez simplement la version suivante. Elle remplace l'ancienne et conserve vos données.

**Disque** : installez de préférence sur `C:`. Sur un autre disque, lancez l'installateur en administrateur.

## Vos données

- Fichier : `%APPDATA%\MadaGestion\madagestion.db`. Sauvegardes dans le sous-dossier `Sauvegardes`.
- Vos données comptables restent sur votre ordinateur : elles ne sont jamais envoyées sur Internet.
- **Statistiques d'usage anonymes** (Google Analytics) : le logiciel signale uniquement son ouverture, sa version et la plateforme. Aucune donnée comptable n'est transmise. Désactivable dans *Paramètres, Statistiques d'usage*.
- Le PC et le téléphone ne se synchronisent pas en direct : on transfère une sauvegarde de l'un vers l'autre (*Paramètres, Restauration*). Les règles comptables sont celles de l'application Android.

## Configuration requise

Windows 10 ou 11, 64 bits. Java est inclus dans l'installateur.

## Compilation

Le projet est dans le dossier `desktop/` (Kotlin, Compose Multiplatform, Room, JDK 17, Gradle). Le workflow `.github/workflows/` lance les tests, construit l'installateur (WiX Toolset) et publie l'artefact.

- Pour une release : créez un tag `desktop-v<version>`.
- Pour activer les statistiques : ajoutez le secret GitHub `GA_API_SECRET` (clé d'API Measurement Protocol). Sans ce secret, le build réussit et les statistiques sont simplement désactivées.
- À chaque version : augmentez `appVersion` dans `desktop/build.gradle.kts` et `VERSION` dans `AppInfo.kt` (mêmes valeurs), et ne changez jamais l'`upgradeUuid`, afin que l'installateur remplace l'ancienne version.

## Limites connues

- Version en test : des erreurs d'affichage restent possibles.
- Pas encore de remise à zéro dans l'application : pour repartir de zéro, fermez le logiciel et supprimez `%APPDATA%\MadaGestion\madagestion.db`.
- Installateur non signé.
