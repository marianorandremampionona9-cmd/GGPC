# MadaGestion pour Windows

Version PC de MadaGestion, l'application de gestion et de comptabilité pour petites entreprises. Mêmes fonctions que la version Android, dans une interface pensée pour grand écran et clavier.

> **État : version de test (1.9.x).** L'installateur est généré automatiquement par GitHub Actions. Faites une sauvegarde avant tout usage réel.

## Nouveautés

### 1.9.4 : clé produit (licence)

- **Essai gratuit de 30 jours**, puis **lecture seule** : les données restent consultables, exportables et sauvegardables, mais plus aucune écriture sans clé produit.
- Écran **Paramètres > Licence** : code de l'ordinateur, saisie et activation de la clé. Un bandeau prévient quand l'essai ou la licence arrive à échéance.
- Clé liée au **NIF de l'entreprise** (tous les ordinateurs de l'entreprise) ou à **un ordinateur**, au choix à chaque vente ; durées mensuel, semestriel, annuel ou à vie. Vérifiée **hors ligne** (signature Ed25519) : aucune connexion Internet requise. 15 jours de tolérance après l'expiration.
- Outil du vendeur `desktop/tools/KeyGen.java` pour fabriquer les clés. Mode d'emploi : [LICENCES.md](LICENCES.md).

### 1.9.3 : clôture d'exercice

Toutes les écritures sont passées dans le journal des opérations diverses (OD), sauf le report à nouveau (journal d'à-nouveaux). Elles sont identiques à celles de la version Android.

| Fonction | Où la trouver | Écriture générée |
|---|---|---|
| Inventaire physique : on saisit la quantité comptée, seuls les écarts sont passés en ajustements de stock (coût moyen pondéré) | Comptabilité > Clôture > Inventaire | Écart positif : D 311 / C 6037 · Écart négatif : D 6037 / C 311 |
| Charge à payer (facture non parvenue) | Clôture > Régularisations | D compte de charge (classe 6) / C 408 |
| Produit à recevoir (non encore facturé) | Clôture > Régularisations | D 418 / C compte de produit (classe 7) |
| Charge constatée d'avance | Clôture > Régularisations | D 486 / C compte de charge (classe 6) |
| Produit constaté d'avance | Clôture > Régularisations | D compte de produit (classe 7) / C 487 |
| Dotation aux amortissements (montant saisi à la main) | Clôture > Régularisations | D 681 / C compte 28… |
| Extourne automatique des quatre premières régularisations, au 01/01 suivant (case cochée par défaut) | Clôture > Régularisations | Écriture inverse au 01/01 |
| Clôture de l'exercice : solde des classes 6 et 7, puis verrouillage des périodes de l'année | Comptabilité > Clôture | Chaque produit débité, chaque charge créditée ; bénéfice : C 120 · perte : D 129 |
| Report à nouveau, au 01/01 suivant | Clôture > Reporter le résultat | Bénéfice : D 120 / C 110 · Perte : D 119 / C 129 |
| Annulation de la clôture : contrepassation des écritures de clôture et de report, réouverture des périodes | Clôture > Annuler la clôture | Écritures inverses |

- **Contrôles avant la clôture** : écritures en brouillon, compte d'attente 471 non soldé, balance équilibrée. Un contrôle en erreur bloque la clôture.
- **Compte de résultat** : l'écriture de clôture en est exclue, il affiche toujours les produits et les charges de l'année et repart à zéro chaque année.
- **Bilan** : les comptes de classe 1 sont toujours au passif, une perte (119 ou 129 débiteur) y apparaît en négatif.
- **Comptes créés au besoin** : 408, 418, 486, 487, 120, 129, 110 et 119.
- **Montants saisis à la main** : l'application ne détecte pas les factures manquantes ni les charges qui couvrent deux exercices.
- La base de données ne change pas : une sauvegarde de la version précédente ou d'Android se restaure telle quelle.

### 1.9.2 : vérification des mises à jour

Au lancement (au plus une fois toutes les 12 heures) et dans *Paramètres*, l'application consulte la dernière version publiée sur GitHub. Si une version plus récente existe, une carte l'annonce et ouvre le téléchargement de l'installateur. L'installation reste manuelle.

## Fonctions

- **Tableau de bord** : chiffre d'affaires et résultat mis en avant, trésorerie, stock, alertes.
- **Ventes et achats** : factures, avoirs, brouillons, validation, règlement au comptant, suivi des échéances et des retards.
- **Règlements** : encaissements et décaissements, avances, imputations, annulation par contrepassation.
- **Stocks** : articles, quantités, coût moyen pondéré, valeur du stock, mouvements, ajustements, inventaire physique.
- **Tiers** : clients et fournisseurs avec solde exact, factures ouvertes, frais, ristournes, relevé de compte.
- **Comptabilité** : écritures, plan comptable, périodes et exercices, situation initiale, contrôles d'intégrité.
- **Clôture d'exercice** : inventaire, régularisations, clôture, report à nouveau, annulation.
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

1. Ouvrez l'onglet **Releases** du dépôt et téléchargez l'installateur `.exe` (ou le `.msi`) de la dernière version. Pour une version de test, ouvrez l'onglet **Actions**, choisissez la dernière exécution réussie, puis téléchargez l'artefact `MadaGestion-Windows-<version>`.
2. Dézippez si nécessaire, puis lancez l'installateur.
3. Windows peut afficher « SmartScreen » : l'installateur n'est pas signé. Cliquez sur « Informations complémentaires », puis « Exécuter quand même ».
4. Une version portable (`.zip`) est aussi fournie : dézippez et lancez `MadaGestion.exe`.

**Mise à jour** : l'application signale elle-même une nouvelle version (voir 1.9.2). Téléchargez et lancez le nouvel installateur : il remplace l'ancienne version et conserve vos données. Faites une sauvegarde avant.

**Disque** : installez de préférence sur `C:`. Sur un autre disque, lancez l'installateur en administrateur.

## Vos données

- Fichier : `%APPDATA%\MadaGestion\madagestion.db`. Sauvegardes dans le sous-dossier `Sauvegardes`.
- Vos données comptables restent sur votre ordinateur : elles ne sont jamais envoyées sur Internet.
- **Connexions à Internet** : la vérification des mises à jour interroge GitHub (aucune donnée de l'utilisateur n'est envoyée), et les statistiques d'usage ci-dessous.
- **Statistiques d'usage anonymes** (Google Analytics) : le logiciel signale uniquement son ouverture, sa version et la plateforme. Aucune donnée comptable n'est transmise. Désactivable dans *Paramètres, Statistiques d'usage*.
- Le PC et le téléphone ne se synchronisent pas en direct : on transfère une sauvegarde de l'un vers l'autre (*Paramètres, Restauration*). Les règles comptables sont celles de l'application Android.

## Configuration requise

Windows 10 ou 11, 64 bits. Java est inclus dans l'installateur. Une connexion Internet n'est nécessaire que pour la vérification des mises à jour.

## Compilation

Le projet est dans le dossier `desktop/` (Kotlin, Compose Multiplatform, Room, JDK 17, Gradle). Le workflow `.github/workflows/` lance les tests, construit l'installateur (WiX Toolset) et publie l'artefact.

- **Tests** : `gradle test` dans `desktop/`. Les tests couvrent notamment le calcul de clôture, la comparaison des versions et les licences. Le test `LicenseConfigTest` échoue tant que la clé publique de licence n'est pas renseignée dans `LicensePublicKey.kt` (voir [LICENCES.md](LICENCES.md)).
- **Pour une release** : créez un tag `desktop-v<version>` (par exemple `desktop-v1.9.4`). La Release contient l'installateur `.exe` ou `.msi` : c'est elle que la vérification des mises à jour interroge.
- **À chaque version** : augmentez `appVersion` dans `desktop/build.gradle.kts` et `VERSION` dans `AppInfo.kt` (mêmes valeurs), et ne changez jamais l'`upgradeUuid`, afin que l'installateur remplace l'ancienne version.
- **Statistiques** : ajoutez le secret GitHub `GA_API_SECRET` (clé d'API Measurement Protocol). Sans ce secret, le build réussit et les statistiques sont simplement désactivées.
- **Code partagé avec Android** : les règles comptables (`domain/`) sont identiques. Seul l'accès aux transactions diffère (`mg.madagestion.data.withTransaction` à la place de celui de Room). Une règle modifiée d'un côté doit l'être de l'autre.

## Limites connues

- Licence : la protection vise le client honnête, pas un pirate déterminé (voir LICENCES.md). Une clé liée à un ordinateur demande une nouvelle clé en cas de changement de PC ; une clé liée au NIF demande que le NIF de l'entreprise reste le même.
- Version en test : des erreurs d'affichage restent possibles.
- Pas encore de remise à zéro dans l'application : pour repartir de zéro, fermez le logiciel et supprimez `%APPDATA%\MadaGestion\madagestion.db`.
- Installateur non signé.
- La mise à jour se fait par téléchargement et installation manuels.
- Clôture : les montants des charges à payer, produits à recevoir et charges ou produits constatés d'avance sont saisis à la main. Les amortissements ne sont pas calculés automatiquement. Il n'y a ni provisions, ni calcul de l'impôt sur les bénéfices, ni affectation du résultat en réserves ou dividendes (seul le report à nouveau est prévu).
- Les données de la base ne sont pas chiffrées sur le disque.

Faites valider le paramétrage comptable et les écritures de clôture par un expert-comptable avant une tenue réelle. Faites une sauvegarde avant chaque clôture.
