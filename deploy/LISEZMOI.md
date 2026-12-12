# Déploiement de « Ma Zoé » sur le Synology DS220+

Version 2.12.0 (plusieurs véhicules, page de consolidation, contrat de location facultatif, suivi poursuivi après la fin du contrat, relevé hebdomadaire du kilométrage, relevé automatique du kilométrage et des recharges depuis la Zoé via MyRenault, relevé automatique des tarifs d'électricité, prix de l'essence séparé des tarifs et relevé mensuel automatique, lieux de recharge personnalisés, export Excel, consultation automatique sur le réseau local) : Spring Boot 4.2 / Java 25, Angular 22, PostgreSQL 19, connexion par identifiant / mot de passe.

Les images sont publiées sur GitHub Container Registry : `ghcr.io/samuelgru/zoe-backend` et `ghcr.io/samuelgru/zoe-frontend`.

Fichiers :
- `docker-compose.yml` et `.env.example` (à renommer en `.env`) : le projet Container Manager

## Publier une version (sur le PC)

1. Mettre à jour la version dans `backend/pom.xml` et dans `deploy/docker-compose.yml` (les trois doivent être identiques), puis commiter.
2. Poser et pousser le tag :
   ```bash
   git tag v2.12.0 && git push origin main v2.12.0
   ```
3. Le workflow GitHub Actions « Publish » construit et publie les trois images (backend, frontend et renault-sidecar, en `:2.12.0` et `:latest`). Suivi dans l'onglet Actions.

## Se connecter à GHCR (une seule fois sur le NAS)

Les images sont privées par défaut. Créer sur GitHub un *Personal access token (classic)* avec uniquement le droit `read:packages`, puis en SSH :
```bash
echo <TOKEN> | sudo docker login ghcr.io -u samuelgru --password-stdin
```
(Inutile si les images sont rendues publiques dans GitHub > Packages > Package settings.)

## Mettre à jour le NAS

Dans `/volume1/docker/zoe`, après avoir mis la nouvelle version dans `docker-compose.yml` :
```bash
sudo docker compose pull && sudo docker compose up -d
```

## Solution de repli : archives d'images

Si le NAS ne peut pas joindre GHCR, les archives se génèrent sur le PC (Docker + buildx) :
```bash
./deploy/build-images.sh                  # zoe-backend et zoe-frontend, version lue dans backend/pom.xml
./deploy/build-images.sh --avec-postgres  # + l'image postgres:19-alpine
```
Les fichiers `zoe-backend-<version>.tar.gz` et `zoe-frontend-<version>.tar.gz` (non versionnés dans git) s'importent dans Container Manager > Image
(ou `sudo docker load -i <fichier>.tar.gz`). Dans `docker-compose.yml`, utiliser alors `zoe-backend:<version>` et `zoe-frontend:<version>` à la place des images `ghcr.io/...`.

Les commandes SSH ci-dessous se lancent depuis `/volume1/docker/zoe` (`cd /volume1/docker/zoe`).

---

## Comptes de connexion

Deux comptes, définis dans `.env` :

| Compte | Variables | Accès |
|---|---|---|
| Administrateur | `ADMIN_USERNAME`, `ADMIN_PASSWORD` (obligatoire) | tout |
| Utilisateur | `USER_USERNAME`, `USER_PASSWORD` (vide = pas de compte) | Synthèse, Recharges, Kilométrage (lecture et saisie) ; ni Tarifs, ni Paramètres, ni import |

Les appareils du réseau local sont en plus connectés automatiquement en **consultation seule** (voir « Réseau local » plus bas).

- Sans `ADMIN_PASSWORD`, le projet refuse de démarrer.
- Pour changer un mot de passe : modifier `.env` puis redémarrer le projet (Arrêter / Démarrer).
- 5 mots de passe faux de suite bloquent l'identifiant pendant 15 minutes.
- La connexion de l'utilisateur reste active 30 jours sur l'appareil, même après un redémarrage du NAS.
- La session **administrateur** expire après 30 minutes d'inactivité (`ADMIN_SESSION_MINUTES`, `0` = 30 jours comme l'utilisateur).

---

## Réseau local : consultation automatique et mode admin

Avec `LOCAL_NETWORK=192.168.1.0/24` dans `.env` (plusieurs réseaux possibles, séparés par des virgules ; vide = désactivé),
tout appareil de ce réseau est connecté automatiquement en **consultation seule** : Synthèse, Recharges et Kilométrage en lecture,
sans saisie, modification ni suppression, et sans Tarifs ni Paramètres. Aucune session n'est créée pour ces appareils.

- **Mode admin** : bouton en haut à droite → connexion avec le compte administrateur. « Quitter le mode admin » (ou 30 minutes
  d'inactivité) ramène en consultation. Le compte utilisateur reste utilisable de la même façon pour saisir des recharges.
- **Hors du réseau local** (par ex. depuis Internet), rien ne change : identifiant et mot de passe obligatoires.
- Un appareil n'est considéré comme local que si **toutes** les adresses de la chaîne de connexion le sont : un visiteur venu
  d'Internet via le reverse proxy du NAS n'est jamais connecté automatiquement, même en falsifiant `X-Forwarded-For`.
- **Passerelle Docker** : sur le Synology, nginx voit tout accès au port publié (même direct depuis le PC) comme venant de la
  passerelle du réseau Docker, pas de l'appareil. Le compose fixe ce réseau (`172.30.0.0/24`, passerelle `172.30.0.1`) et il faut
  autoriser cette passerelle :
  ```
  LOCAL_NETWORK=192.168.1.0/24,172.30.0.1/32
  ```
  Un accès direct au port 8090 est alors local. Un visiteur d'Internet qui passe par le reverse proxy du NAS ne l'est pas : le proxy
  ajoute son adresse publique à la chaîne (`IP_PUBLIQUE,172.30.0.1`).
  **À vérifier avant de l'activer** : (1) la box ne redirige pas le port 8090 vers le NAS (sinon ces accès seraient pris pour locaux) ;
  (2) depuis un téléphone en 4G/5G, `sudo docker logs --tail 3 zoe-frontend` montre l'adresse publique du téléphone en fin de ligne
  (pas `"-"`), preuve que le reverse proxy transmet l'adresse du client.
  Après modification du réseau : `sudo docker compose down && sudo docker compose up -d`.
- **Accès par le nom de domaine depuis chez soi** : la box renvoie l'adresse publique, et l'appareil local est vu avec cette adresse
  publique (hairpin NAT) : il n'est donc pas reconnu. Deux solutions :
  - utiliser `http://IP-du-NAS:8090`, ou un DNS local qui renvoie l'IP du NAS pour ce nom (le plus strict) ;
  - ajouter le nom de domaine à `LOCAL_NETWORK` : ses adresses sont résolues toutes les 5 minutes (la dernière connue est
    conservée si le DNS est en panne), donc cela suit le changement d'adresse publique de la box :
    ```
    LOCAL_NETWORK=192.168.1.0/24,172.30.0.1/32,zoe.andre-gru.synology.me
    ```
    **Compromis** : tout appareil derrière la box (y compris un invité sur le Wi-Fi) apparaît alors avec l'adresse publique et est
    connecté en consultation, ce qui est déjà le cas sur le réseau local. Un visiteur d'Internet n'a jamais l'adresse publique de la box
    (sauf pendant quelques minutes si la box change d'adresse et qu'un autre abonné reprend l'ancienne avant la mise à jour du DNS).
    Si le DNS dynamique n'est plus mis à jour, l'ancienne adresse reste acceptée : surveiller que `synology.me` suit bien l'adresse.
- **Vérification** : en mode consultation, survoler « Consultation · réseau local » affiche l'adresse vue par le serveur
  (ex. `,192.168.1.42` ou `,172.30.0.1` en accès direct). En cas de doute, `sudo docker logs --tail 5 zoe-frontend` donne
  l'adresse de connexion (début de ligne) et celle transmise par le proxy (fin de ligne).
- Tous les appareils du réseau (y compris un Wi-Fi invité qui partagerait ce réseau) peuvent consulter les données.

---

## Mise à jour depuis la version 2.11.0 (ou 2.10.0, 2.9.0, 2.8.0)

1. **Sauvegarder la base** et vérifier le dump avant de continuer (la migration `V9` supprime la table `parametres` : sans dump, le retour en
   arrière est impossible) :
   ```bash
   sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.12.0.dump
   sudo docker exec -i zoe-db pg_restore -l < zoe-avant-2.12.0.dump | grep -c "TABLE DATA"   # environ 10 tables
   ```
2. Remplacer `docker-compose.yml` par celui de ce dossier (images en `2.12.0`), puis
   `sudo docker compose pull && sudo docker compose up -d`. Aucune variable à ajouter au `.env`.
3. Les migrations s'appliquent seules au démarrage (`sudo docker logs zoe-backend --since 60s`, chercher « Successfully applied ») :
   - `V9` : la table `parametres` devient `vehicule` (votre véhicule actuel devient « Zoé », avec son contrat), et les recharges et relevés
     lui sont rattachés. Aucune donnée n'est perdue.
   - `V10` : la dernière mise à jour des relevés automatiques est suivie par véhicule.
   - `V8` (contrat facultatif) et `V7` (table `synchro`) s'appliquent aussi si vous venez d'une version antérieure.

Nouveautés :
- **Plusieurs véhicules.** Un sélecteur dans la barre de menu apparaît à partir de deux véhicules : la synthèse, les recharges, le kilométrage,
  l'export et l'import portent sur le véhicule affiché. **Paramètres → Véhicules** liste, ajoute et modifie les véhicules (nom, VIN, contrat
  facultatif, consommation essence de comparaison). Pas de suppression de véhicule.
- **Relevés automatiques par véhicule** (compte MyRenault unique). Au premier passage (démarrage, puis chaque jour), l'application rapproche les
  véhicules du compte de ses propres véhicules d'après le VIN :
  - si votre véhicule existant n'a pas de VIN et que le compte n'en contient qu'un, son VIN lui est rattaché ;
  - les autres véhicules du compte sont créés (nom « marque modèle », suivi à partir du mois courant, compteur de départ = kilométrage actuel,
    sans contrat, consommation essence de 5,0 L/100 km à ajuster dans Paramètres) ;
  - **cas ambigu** : si le compte contient plusieurs véhicules et que l'un de vos véhicules n'a pas de VIN, rien n'est créé (un avertissement est
    journalisé : `sudo docker logs zoe-backend | grep "rapprochement ambigu"`). Renseigner alors le VIN du véhicule dans Paramètres, ou limiter
    les véhicules suivis avec `RENAULT_VIN`.
  - `RENAULT_VIN` (facultatif) accepte maintenant plusieurs VIN séparés par des virgules : seuls ces véhicules sont suivis.
- **Page Consolidation** (à partir de deux véhicules) : une ligne par véhicule, un total, et le coût mensuel d'électricité par véhicule. Chaque
  véhicule est compté depuis son propre début de suivi ; l'écart au contrat et la pénalité ne sont jamais additionnés.
- **Export / import Excel par véhicule.** L'import remplace les recharges, relevés et paramètres du véhicule affiché. Avec un seul véhicule, les
  tarifs, prix de l'essence et lieux sont aussi remplacés ; avec plusieurs, ils sont seulement complétés (l'existant n'est jamais modifié, les
  différences sont signalées après l'import).
- **Messages d'erreur lisibles** : les erreurs de validation (contrat incomplet, VIN invalide, recharge de plus de 48 h…) arrivaient en 403 sans
  message (constaté sur la 2.11.0) ; elles s'affichent maintenant à l'écran.

Retour en arrière vers la 2.11.0 : restaurer le dump de l'étape 1 (une base migrée en `V9` ne convient pas à l'ancienne version).

---

## Mise à jour depuis la version 2.10.0 (ou 2.9.0, ou 2.8.0)

1. **Sauvegarder la base** et vérifier le dump avant de continuer :
   ```bash
   sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.11.0.dump
   sudo docker exec -i zoe-db pg_restore -l < zoe-avant-2.11.0.dump | grep -c "TABLE DATA"   # environ 10 tables
   ```
2. Remplacer `docker-compose.yml` par celui de ce dossier (images en `2.11.0`), puis
   `sudo docker compose pull && sudo docker compose up -d`. Aucune variable à ajouter au `.env`.
3. Les migrations s'appliquent seules au démarrage (`sudo docker logs zoe-backend --since 60s`, chercher « Successfully applied »).
   - `V8` (toutes versions) : la durée, le kilométrage du contrat et la pénalité par km deviennent facultatifs. Aucune donnée n'est modifiée.
   - `V7` (seulement depuis la 2.8.0) : crée la table `synchro` (date de dernière mise à jour des relevés automatiques).

Nouveauté : **le contrat de location est facultatif** (véhicule acheté, par exemple). Page Paramètres : le début du suivi et le compteur
de départ restent obligatoires, mais la durée et le kilométrage du contrat peuvent être laissés vides (ils vont ensemble ; la pénalité
n'a de sens qu'avec eux). Sans contrat, la synthèse suit les kilomètres, les coûts et la comparaison avec l'essence, sans écart, pénalité
ni projection.
Après la **fin d'un contrat**, le suivi continue : les mois suivants sont marqués « hors contrat », l'écart et la pénalité restent figés au
bilan final du contrat, et la projection disparaît. L'export et l'import Excel acceptent un contrat vide (cellules `B1`, `A2` et `L5`).

Retour en arrière vers la 2.10.0 : restaurer le dump de l'étape 1 (non testé : une base migrée en `V8` avec un contrat laissé vide ne
convient pas à l'ancienne version).

---

## Mise à jour depuis la version 2.7.0

1. **Sauvegarder la base** (`sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.8.0.dump`), remplacer `docker-compose.yml`
   par celui de ce dossier et lancer `sudo docker compose pull && sudo docker compose up -d`. Aucune migration, aucune variable à ajouter.

Nouveauté : **relevé hebdomadaire du kilométrage**, chaque dimanche à 6h30 (voir « Kilométrage hebdomadaire » ci-dessous).

Retour en arrière vers la 2.7.0 : restaurer le dump de l'étape 1.

---

## Mise à jour depuis la version 2.6.0

1. **Sauvegarder la base** (`sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.7.0.dump`).
2. Ajouter dans `.env` (voir `.env.example`) : `RENAULT_EMAIL` et `RENAULT_PASSWORD` (compte MyRenault), `RENAULT_VIN` (facultatif s'il n'y a
   qu'un véhicule sur le compte). Le mot de passe est en clair dans ce fichier : le garder hors de git et en `chmod 600`.
3. Remplacer `docker-compose.yml` par celui de ce dossier, puis `sudo docker compose pull && sudo docker compose up -d`. Aucune migration de base.

Nouveauté : **relevé automatique depuis la Zoé**. Un nouveau conteneur `zoe-renault-sidecar` (aucun port publié, joint uniquement par le backend)
interroge l'API MyRenault en lecture seule.
- **Kilométrage** : chaque jour à 6h15 et au démarrage, s'il n'y a pas de relevé au 1er du mois, il en ajoute un daté du 1er, à condition
  d'être dans les 3 premiers jours du mois. Un kilométrage inférieur au dernier relevé est ignoré.
- **Kilométrage hebdomadaire** : chaque dimanche à 6h30, un relevé daté du jour met à jour le « km actuel ». Il n'est pas créé si le mois n'a encore
  aucun relevé (celui du 1er a manqué), car la synthèse prend le premier relevé du mois comme début de mois : à saisir alors à la main.
- **Recharges** : chaque jour à 10h et au démarrage, les recharges terminées des 30 derniers jours sont ajoutées (lieu « Maison », début, fin,
  kWh et % de batterie). Les dates Renault (UTC) sont converties en heure de Paris. Une recharge qui chevauche une recharge existante est ignorée :
  une saisie manuelle n'est jamais modifiée ni doublée. Une recharge supprimée à la main sera réimportée pendant 30 jours. Le lieu est à
  corriger à la main (parc relais).
- Désactiver avec `RENAULT_AUTO=false`. Si Renault change son API, le sidecar renvoie une erreur : un avertissement est journalisé et rien n'est écrit.

Retour en arrière vers la 2.6.0 : restaurer le dump de l'étape 1.

---

## Mise à jour depuis la version 2.5.0

1. **Sauvegarder la base** (`sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.6.0.dump`), puis remplacer `docker-compose.yml`
   par celui de ce dossier et lancer `sudo docker compose pull && sudo docker compose up -d`.
2. La migration `V6` ajoute la colonne `source` à la table des tarifs ; tous les tarifs existants sont marqués « Manuel ».

Nouveauté : **relevé automatique des tarifs d'électricité**. Chaque jour à 6h45 et au démarrage, le serveur lit l'historique officiel des
tarifs réglementés de vente (EDF Bleu, option HP/HC, TTC) publié en open data par la CRE. Si le tarif en vigueur est plus récent que le
dernier tarif de l'application, il l'ajoute à sa date d'effet officielle (ex. 01/08/2026) avec la source « Auto » ; les heures creuses
(absentes du fichier de la CRE) sont reprises du tarif précédent. Un tarif existant n'est jamais modifié et un ancien tarif n'est jamais
réintroduit. À désactiver avec `ELECTRICITE_AUTO=false` si vous quittez le tarif réglementé (les prix des offres de marché ne sont pas publiés).
Le prix des recharges déjà enregistrées est recalculé avec le nouveau tarif dès sa date d'effet.

Retour en arrière vers la 2.5.0 : restaurer le dump de l'étape 1.

---

## Mise à jour depuis la version 2.4.0

1. **Sauvegarder la base** avant de démarrer (la migration est irréversible : elle supprime la colonne `tarif.prix_essence`) :
   ```bash
   sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-avant-2.5.0.dump
   ```
2. Remplacer `docker-compose.yml` par celui de ce dossier, puis `sudo docker compose pull && sudo docker compose up -d`.
3. Rien à saisir à la main : la migration `V5` s'applique toute seule au démarrage. Elle crée la table `prix_essence`, y reprend
   l'historique du prix de l'essence (un prix par date d'effet des tarifs existants, valeurs inchangées) puis supprime la colonne
   de la table des tarifs. La synthèse donne donc les mêmes résultats qu'avant.

Nouveautés :
- Page **Tarifs** : le prix de l'essence a son propre tableau (colonne « Source » : Manuel ou Auto).
- **Relevé automatique** : chaque mois, le prix moyen du SP95-E10 des stations du département (35 par défaut) est ajouté à la date du 1er
  du mois, depuis l'open data `data.economie.gouv.fr` (sans clé ni compte). Le serveur tente chaque jour à 6h30 et au démarrage
  tant que le mois n'a pas de prix, puis ne fait plus rien : un prix déjà saisi à la main n'est jamais écrasé.
  Variables facultatives dans `.env` : `ESSENCE_DEPARTEMENT` (défaut `35`), `ESSENCE_AUTO=false` pour désactiver.
  Seul le code du département est envoyé à l'API ; le NAS doit pouvoir sortir en HTTPS.
- **Export / import Excel** : nouvel onglet « Prix Essence ». Un ancien classeur (prix de l'essence dans la colonne E de « Prix Electricité »)
  s'importe toujours.

Retour en arrière vers la 2.4.0 : restaurer le dump de l'étape 1 (l'image 2.4.0 ne fonctionne pas sur une base migrée).

---

## Mise à jour depuis la version 2.0.0

1. Ajouter dans `/volume1/docker/zoe/.env` les comptes (choisir de vrais mots de passe) :
   ```
   ADMIN_USERNAME=admin
   ADMIN_PASSWORD=...
   USER_USERNAME=utilisateur
   USER_PASSWORD=...
   ```
2. Récupérer les images : `sudo docker compose pull` (ou importer les archives, voir « Solution de repli »).
3. Remplacer `docker-compose.yml` par celui de ce dossier.
4. Container Manager > Projet > zoe > Arrêter, puis Construire / Démarrer (ou `sudo docker compose up -d`).

La base n'a rien à migrer à la main : la table des sessions est créée automatiquement au démarrage.

---

## Mise à jour depuis la version 1.0.0 (PostgreSQL 16)

Suivre d'abord la procédure ci-dessous, en ajoutant directement les comptes dans `.env` (voir « Comptes de connexion »).

PostgreSQL 19 ne sait pas lire les fichiers d'une base PostgreSQL 16 : il faut exporter les données puis les restaurer.
L'ancienne base (`data/postgres`) n'est pas modifiée, elle sert de solution de repli.

1. **Exporter les données** (l'ancienne stack doit tourner) :
   ```bash
   sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > zoe-pg16.dump
   ```
2. **Arrêter le projet** : Container Manager > Projet > zoe > Arrêter (ou `sudo docker compose down`).
3. **Récupérer les nouvelles images** (`sudo docker compose pull`, ou importer les archives : voir « Solution de repli »).
4. **Remplacer `docker-compose.yml`** par celui de ce dossier. Garder le `.env` existant (même mot de passe).
5. **Créer le dossier de la nouvelle base** :
   ```bash
   sudo mkdir -p /volume1/docker/zoe/data/pg
   ```
6. **Démarrer la base seule et restaurer** :
   ```bash
   sudo docker compose up -d db
   sleep 10
   sudo docker exec -i zoe-db pg_restore -U zoe -d zoe --no-owner < zoe-pg16.dump
   ```
7. **Démarrer le reste** : `sudo docker compose up -d` (ou Container Manager > Projet > zoe > Démarrer).
   Si Container Manager signale que le projet a changé, choisir « Construire » / « Recréer ».
8. Vérifier l'appli. Une fois satisfait, supprimer l'ancien dossier `data/postgres` et `zoe-pg16.dump`.

Alternative sans SSH : à l'étape 6, démarrer tout le projet sur une base vide, puis réimporter `electricite.xlsx`
(Paramètres > Import). Les saisies faites dans l'appli depuis le dernier import Excel sont alors perdues.

Retour arrière : remettre l'ancien `docker-compose.yml` (images 1.0.0, `postgres:16-alpine`, `./data/postgres`) et redémarrer.

---

## Première installation

1. Créer `/volume1/docker/zoe` (File Station), y copier `docker-compose.yml` et `.env.example` renommé en `.env`.
   Modifier `DB_PASSWORD` et les mots de passe des comptes dans `.env` avant le premier démarrage.
2. Créer le dossier de la base (Container Manager ne le crée pas tout seul) : dans File Station, `zoe` > `data` > `pg`,
   ou `sudo mkdir -p /volume1/docker/zoe/data/pg`.
3. Se connecter à GHCR (voir plus haut) puis `sudo docker compose pull`
   (ou importer les archives : Container Manager > Image > Importer, voir « Solution de repli »).
4. Container Manager > Projet > Créer : chemin `/volume1/docker/zoe`, « Utiliser le docker-compose.yml existant ».
5. Ouvrir `http://<ip-du-nas>:8090`, puis Paramètres > Import du fichier Excel pour reprendre l'historique.

---

## Sauvegarde

Les données sont dans `/volume1/docker/zoe/data/pg` (incluses dans Hyper Backup si le dossier `docker` est sauvegardé).
Dump SQL :
```bash
sudo docker exec zoe-db pg_dump -U zoe -d zoe -Fc > /volume1/docker/zoe/zoe-$(date +%F).dump
```
