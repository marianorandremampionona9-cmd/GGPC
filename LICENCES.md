# Clés produit MadaGestion (version Windows)

Ce document est destiné au vendeur. Les clients n'ont rien d'autre à faire que coller leur clé dans **Paramètres > Licence**.

## Comment ça marche

- **Essai gratuit de 30 jours** dès la première ouverture : toutes les fonctions sont disponibles.
- **Ensuite : lecture seule.** Plus aucune écriture (factures, règlements, écritures, stock, clôture) sans clé produit. Les données restent consultables, exportables et sauvegardables : un client n'est jamais privé de sa comptabilité.
- **Deux types de liaison, au choix à chaque vente** :
  - **Liée au NIF de l'entreprise** (recommandé) : aucun échange de code, vous avez déjà le NIF pour la facture. La clé fonctionne sur **tous les ordinateurs** de l'entreprise et survit à un changement de PC ou à une réinstallation de Windows. Elle ne fonctionne que si le NIF saisi dans Paramètres > Entreprise est le même : une autre entreprise qui la copierait devrait mettre le NIF d'un tiers sur ses propres factures.
  - **Liée à un ordinateur** : le client communique le « code de cet ordinateur » (Paramètres > Licence). Elle ne fonctionne pas sur un autre PC : pour les clients que vous voulez limiter à un poste.
- **Durée au choix** : à vie, ou avec une date d'expiration. Après l'expiration, **15 jours de tolérance** (le temps de payer par Mobile Money) avant la lecture seule.
- **Entièrement hors ligne** : la clé est signée (Ed25519). L'application vérifie la signature avec une clé publique intégrée ; aucune connexion Internet, aucun serveur à maintenir.

## Préparation (une seule fois)

Il faut Java 17 ou plus (celui que vous avez déjà installé suffit). Depuis le dossier du projet :

```
java desktop/tools/KeyGen.java init
```

La commande crée le dossier `MadaGestion-licences` dans votre dossier personnel, avec :

- `private.key` : **la clé privée, à garder secrète**. Faites-en une copie de sauvegarde (clé USB). Ne la mettez **jamais** sur GitHub : quiconque la possède peut fabriquer des clés. Si vous la perdez, vous ne pourrez plus émettre de clés pour les logiciels déjà distribués.
- `public.key` : la clé publique, qui n'est pas secrète.

La commande affiche aussi la **clé publique**. Collez-la entre les guillemets de `LICENSE_PUBLIC_KEY_B64` dans `desktop/src/main/kotlin/mg/madagestion/domain/license/LicensePublicKey.kt`, puis publiez ce fichier sur GitHub. Tant que ce n'est pas fait, le test `LicenseConfigTest` fait échouer la compilation : c'est voulu, pour qu'aucune version sans clé de vérification ne soit publiée.

Relancer `init` ne remplace jamais une clé existante.

Renseignez aussi `LICENSE_CONTACT` dans `AppInfo.kt` (téléphone, WhatsApp ou e-mail), pour que l'écran Licence dise au client où demander sa clé.

## Vendre une licence

1. Le client installe MadaGestion. Selon la liaison choisie :
   - **NIF** : il renseigne son NIF dans **Paramètres > Entreprise** (comme sur ses factures) et vous le communique. Vérifiez que le NIF que vous saisissez est identique à celui de son logiciel (espaces, points et tirets sont ignorés).
   - **Ordinateur** : il ouvre **Paramètres > Licence** et vous envoie le **code de l'ordinateur** (bouton « Copier le code de l'ordinateur »), de la forme `XXXX-XXXX-XXXX-XXXX`.
2. Après paiement, vous fabriquez la clé :

   ```
   java desktop/tools/KeyGen.java issue --nif 1234567890 --plan annuel --name "Nom du client"
   java desktop/tools/KeyGen.java issue --machine XXXX-XXXX-XXXX-XXXX --plan annuel --name "Nom du client"
   ```

   Utilisez `--nif` **ou** `--machine`, jamais les deux.

   Choisissez **une** formule : `--plan mensuel` (1 mois), `--plan semestriel` (6 mois), `--plan annuel` (1 an) ou `--plan vie` (à vie).
   Pour une durée sur mesure : `--days 45` ou `--until 2027-12-31`.
   **Renouvellement avant l'échéance** : ajoutez `--from AAAA-MM-JJ` avec l'ancienne date d'échéance (visible dans `licences-emises.csv`), pour que le client ne perde pas les jours restants. Le NIF ou le code ordinateur doit être le même que pour la clé précédente.
3. Envoyez au client la clé affichée (WhatsApp, e-mail, SMS). Elle est aussi ajoutée au journal `licences-emises.csv`, dans votre dossier `MadaGestion-licences`.
4. Le client la colle dans **Paramètres > Licence** et clique sur **Activer**. La saisie tolère les majuscules, les espaces et les sauts de ligne.

Pour vérifier une clé reçue d'un client : `java desktop/tools/KeyGen.java check CLE`.

Une clé libre (`--any-pc` à la place de `--machine` ou `--nif`) fonctionne sur n'importe quel PC et pour n'importe quelle entreprise : réservez-la aux démonstrations, elle peut être partagée.

## Renouvellement, changement d'ordinateur

- **Renouvellement** : émettez une nouvelle clé pour le même code d'ordinateur. Le client la colle par-dessus l'ancienne. Une clé plus courte ne remplace jamais une clé plus longue, et une clé à vie n'est jamais remplacée.
- **Changement d'ordinateur** : avec une clé liée au **NIF**, rien à faire (le client installe, restaure sa sauvegarde et colle sa clé). Avec une clé liée à l'**ordinateur** (ou après une réinstallation de Windows, qui peut changer le code), il envoie le nouveau code et vous émettez une nouvelle clé.
- **Changement de NIF ou de raison sociale** : la clé liée au NIF ne suffit plus, émettez-en une nouvelle avec le nouveau NIF. Tant que le NIF enregistré ne correspond pas, le logiciel repasse en essai ou en lecture seule ; remettre le bon NIF rétablit la licence.

## Ce que cela n'empêche pas

La protection vise le client honnête et le partage involontaire de clés, pas un pirate déterminé : le logiciel est ouvert et son code est public. Les limites connues :

- Supprimer `trial.dat` dans `%APPDATA%\MadaGestion` relance l'essai (les données ne sont pas touchées). En revanche, modifier ce fichier à la main met fin à l'essai, et reculer l'horloge ne rend aucun jour d'essai.
- Une clé liée à un ordinateur ne s'active pas sur un autre ; une clé liée au NIF peut être copiée vers une autre entreprise qui accepterait d'utiliser ce NIF ; une clé libre peut être copiée sans limite. Le NIF n'empêche pas non plus l'utilisation sur plusieurs ordinateurs d'une même entreprise : c'est voulu pour cette formule.
- Quiconque modifie lui-même le logiciel peut en retirer le contrôle : c'est le cas de tout logiciel dont le code est public.

## Si la clé privée est volée ou perdue

Générez une nouvelle paire (`init` dans un autre dossier avec `--dir`), publiez une nouvelle version avec la nouvelle clé publique, puis réémettez les clés de vos clients. Les anciennes clés ne fonctionneront plus qu'avec les anciennes versions.
