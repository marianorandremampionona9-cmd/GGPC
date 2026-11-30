# MadaGestion pour Windows — version 1.6.0 (étape B : tableau de bord)

Version bureau (Windows) de MadaGestion, portée **étape par étape** depuis l'application Android.
Le code métier (comptabilité, factures, stock, rapports) et la base de données (Room/SQLite) sont les **mêmes** que sur Android.

## Fonctions disponibles (toutes celles de la version Android 0.4.0)

- Accueil : chiffres clés et contrôles
- Ventes et achats : factures, avoirs, frais annexes, paiement au comptant, retour de marchandises
- Règlements, imputations, avances clients et fournisseurs
- Tiers : fiche, compte du tiers, frais, ristournes
- Stocks (coût moyen pondéré)
- Comptabilité : écritures, plan comptable, périodes, contrepassation, situation initiale
- Rapports : balance, grand livre, résultat, situation ; export **Excel** et **CSV** (boîte « Enregistrer sous »)
- Contrôles d'intégrité, journal d'audit, correspondance des comptes
- Sauvegarde de la base **et restauration** (Paramètres > Restauration)
- Premier lancement : écran de bienvenue « Restaurer une sauvegarde » ou « Nouvelle entreprise »

## Comment obtenir l'installateur

1. Dans votre dépôt GitHub (`apkgest`), envoyez **les deux éléments de ce dossier** à la racine :
   - le dossier `.github` (il contient `workflows/desktop.yml`) ;
   - le dossier `desktop`.
   Votre application Android n'est pas modifiée.
2. Onglet **Actions** > « Installateur Windows MadaGestion » : la compilation démarre toute seule (ou bouton *Run workflow*). Comptez 10 à 15 minutes la première fois.
3. Quand c'est vert, ouvrez l'exécution et téléchargez l'artefact **MadaGestion-Windows-1.6.0**. Il contient :
   - `MadaGestion-Installateur-1.6.0.exe` : l'installateur (à utiliser en priorité) ;
   - `MadaGestion-Installateur-1.6.0.msi` : même chose, format MSI (déploiement en entreprise) ;
   - `MadaGestion-Portable-1.6.0.zip` : version sans installation, à décompresser puis lancer `MadaGestion.exe`.
4. Lancez l'installateur. Il est installé pour votre session (pas de droits administrateur), avec raccourci dans le menu Démarrer. Windows peut afficher « éditeur inconnu » : c'est normal tant que l'installateur n'est pas signé avec un certificat payant.

## Où sont vos données

`%APPDATA%\MadaGestion\madagestion.db` (dossier de votre profil Windows). Désinstaller ou mettre à jour le logiciel ne l'efface pas.
Réglages > « Sauvegarder la base de données » en fait une copie où vous voulez.

## Si la compilation échoue

Ouvrez l'étape en rouge dans Actions et copiez-moi les dernières lignes du journal : je corrige.

## Affichage et raccourcis (étape A)

- Menu latéral complet : Accueil, Ventes, Achats, Règlements, Stocks, Tiers, Comptabilité, Rapports, Contrôles, Paramètres. Bouton en haut pour le replier en icônes.
- Fenêtre ouverte en plein écran ; le contenu utilise toute la largeur (les formulaires restent limités en largeur pour rester lisibles).
- Taille de l'interface : automatique selon l'écran, réglable avec **Ctrl et +**, **Ctrl et −**, **Ctrl et 0** (retour à l'automatique) ou dans Paramètres > Affichage. Ce réglage est mémorisé à part de la base de données.
- Raccourcis : **Ctrl+1 à Ctrl+9** ouvrent les volets du menu, **Ctrl+,** les paramètres, **Alt+←** revient en arrière.
- Barres de défilement visibles dans les listes et formulaires.

Aucune règle comptable ni la base de données n'est modifiée : seul l'affichage change.

## Tableau de bord (étape B)

- **CA et résultat en grand** pour la période choisie (ce mois, ce trimestre, cette année), avec la variation par rapport à la période précédente et la marge.
- **Situation** en cinq cartes cliquables : trésorerie, créances clients, dettes fournisseurs, valeur du stock, TVA.
- **Graphique** du CA mois par mois de l'année, période choisie en surbrillance.
- **Volet Stock** : valeur, articles à zéro ou négatifs, plus fortes valeurs ; un clic ouvre les stocks.
- **Factures clients en retard / fournisseurs échues** : les plus anciennes en premier, un clic ouvre la facture.
- Les chiffres viennent des mêmes calculs que les rapports (CA = comptes 70, comme avant) ; l'écran ne fait que les afficher.

## Stock et tiers (étape C)
- **Stocks** : tableau des articles (quantité, CUMP, valeur, prix, état) avec recherche, filtres (en stock, à zéro, services, inactifs) et tri par clic sur les en-têtes. Un clic sur une ligne ouvre un volet à droite avec le détail et les derniers mouvements. Onglet **Mouvements** également filtrable.
- **Tiers** : tableau des clients / fournisseurs avec solde, montant en retard et état. Le volet de droite affiche le compte (facturé, frais, avoirs, réglé, solde), les factures à régler et les derniers mouvements, avec les boutons Encaisser/Payer, + Frais, + Ristourne.
- Affichage seulement : aucune règle comptable ni la base ne changent.

## Factures, règlements, écritures (étape D)
- **Ventes, Achats, Règlements, Écritures** : tableaux triables (clic sur l'en-tête) avec recherche et filtres ; un clic sur une ligne ouvre le document.
- **Ctrl+N** : crée un nouvel élément selon l'écran (facture, achat, encaissement, article, tiers, écriture). **Ctrl+Maj+N** : décaissement sur l'écran Règlements.
- **Formulaire de facture** : client, dates et référence sur une seule ligne ; formulaires plus larges.
- **Imprimer / PDF** : sur une facture ou un avoir, et sur les listes. Le document s'ouvre dans votre navigateur ; faites Ctrl+P puis « Enregistrer au format PDF » ou imprimez.
- Affichage seulement : aucune règle comptable ni la base ne changent.

## Changer d'appareil

1. Sur l'ancien appareil (PC ou Android) : Paramètres > Sauvegarder la base de données.
2. Déplacez le fichier `.db` (clé USB, Drive, e-mail…).
3. Sur le PC : au premier lancement, « Restaurer une sauvegarde » ; plus tard, Paramètres > Restauration.
   Une copie de sécurité des données actuelles est enregistrée dans `%APPDATA%\MadaGestion\Sauvegardes` avant tout remplacement.
4. Un seul appareil actif à la fois : sauvegardez avant de changer, sinon les saisies faites ailleurs seront perdues.

La restauration accepte les sauvegardes de MadaGestion Android 0.4.0 ou plus récent (même base). Côté Android, la restauration n'existe pas encore (prochaine étape).

## À savoir

- Une sauvegarde faite sur Android 0.4.0 peut être restaurée sur le PC (et inversement dès que la restauration sera ajoutée à Android).
- Raccourci : **Alt + flèche gauche** revient à l'écran précédent.
- Numéro de version : `desktop/build.gradle.kts` (`appVersion`) et `AppInfo.kt` doivent rester identiques.
