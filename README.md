# Ma Zoé – suivi de consommation électrique

Remplace le classeur `electricite.xlsx` : Angular 22 (nginx) + Spring Boot 4.2 (Java 25) + PostgreSQL 19, le tout dans Docker.

Déploiement sur le Synology : voir [deploy/LISEZMOI.md](deploy/LISEZMOI.md) (archives d'images + compose, procédure de mise à jour).
Les archives d'images se génèrent avec `./deploy/build-images.sh`.

| Écran | Équivalent Excel |
|---|---|
| **Synthèse** | onglet « Synthèse » (contrat, kilométrage, conso, comparaison essence, tableau mensuel) + 2 graphiques |
| **Recharges** | onglet « Zoe » (heures HC/HP, coût HC, coût HP et total calculés automatiquement) |
| **Kilométrage** | colonne « Kilométrage » de la synthèse + km actuel (un relevé au 1er de chaque mois) |
| **Tarifs** | onglet « Prix Electricité » (+ plage d'heures creuses par tarif, nouveaux tarifs réglementés relevés automatiquement), prix de l'essence (SP95-E10, relevé automatique chaque mois) et lieux de recharge |
| **Relevés Zoé** | kilométrage (1er du mois) et recharges relevés automatiquement via le sidecar MyRenault (`renault-sidecar/`), pour chaque véhicule du compte |
| **Consolidation** | tous les véhicules sur un écran : une ligne par véhicule, total, coût mensuel d'électricité empilé (à partir de deux véhicules) |
| **Paramètres** | véhicules (nom, VIN, contrat facultatif : durée, km, pénalité ; compteur de départ ; conso essence), **export et import Excel** du véhicule affiché |

**Plusieurs véhicules** : un sélecteur dans la barre de menu choisit le véhicule affiché (synthèse, recharges, kilométrage, export, import).
Les véhicules du compte MyRenault sont créés automatiquement (`RENAULT_VIN` peut limiter la liste) ; les tarifs, prix de l'essence et lieux
de recharge sont communs à tous les véhicules.

Connexion obligatoire, deux comptes définis dans `.env` : **administrateur** (`ADMIN_USERNAME` / `ADMIN_PASSWORD`, accès à tout)
et **utilisateur** (`USER_USERNAME` / `USER_PASSWORD`, sans les onglets Tarifs et Paramètres ni l'import).
Les droits sont vérifiés côté API (Spring Security), pas seulement dans le menu.

Sur le réseau local (`LOCAL_NETWORK=192.168.1.0/24` dans `.env`), les appareils sont connectés automatiquement en **consultation seule** ;
le bouton « Mode admin » ouvre la connexion administrateur (session de 30 minutes d'inactivité). Détails dans [deploy/LISEZMOI.md](deploy/LISEZMOI.md).

## Déploiement sur le NAS

```bash
cp .env.example .env      # puis changer DB_PASSWORD, les mots de passe des comptes, le port
docker compose up -d --build
```

L'appli est ensuite sur `http://<ip-du-nas>:8090`. Les données PostgreSQL sont dans `DATA_DIR/pg` (par défaut `./data/pg`).

Pour reprendre l'historique : **Paramètres → Import du fichier Excel** avec `electricite.xlsx`. Avec un seul véhicule, l'import remplace toutes les données ; avec plusieurs, il remplace celles du véhicule affiché et complète les tarifs, prix de l'essence et lieux sans toucher à l'existant.

Si le NAS ne peut pas construire les images (trop peu de RAM), construis-les sur le PC pour la bonne architecture puis transfère-les :

```bash
docker buildx build --platform linux/amd64 -t zoe-backend:latest --load backend   # linux/arm64 pour un NAS ARM
docker buildx build --platform linux/amd64 -t zoe-frontend:latest --load frontend
docker save zoe-backend:latest zoe-frontend:latest | gzip > zoe-images.tar.gz
# sur le NAS : docker load < zoe-images.tar.gz && docker compose up -d
```

Sauvegarde de la base :

```bash
docker compose exec db pg_dump -U zoe -d zoe -Fc > zoe-$(date +%F).dump
```

## Règles de calcul

- **Coût d'une recharge** : puissance moyenne (kWh ÷ durée) × heures HC × prix HC + puissance × heures HP × prix HP. Au parc relais, toutes les heures sont au prix « parc relais ». Le tarif retenu est le dernier dont la date d'effet est ≤ date de début (comme le `XLOOKUP(..., -1)`).
- **Heures creuses** : la plage (ex. 22:00 → 06:20) est portée par chaque tarif ; le calcul gère les recharges sur plusieurs nuits.
- **Mois** : une recharge compte dans le mois de sa date de début ; km mensuel = compteur du 1er du mois suivant (ou dernier relevé pour le mois en cours) − compteur du 1er du mois.
- **Écart au contrat** : positif = km en trop. La pénalité s'applique à l'écart des mois clos.
- **Simulation essence** : km du mois ÷ 100 × conso (L/100) × prix du litre en vigueur le 1er de ce mois (même règle que les tarifs : dernier prix dont la date d'effet est ≤ date).
- **Tarifs de l'électricité** : chaque jour à 6h45 (et au démarrage), le serveur lit l'historique open data de la CRE (tarif réglementé EDF Bleu HP/HC, TTC). Si le tarif en vigueur est plus récent que le dernier tarif connu, il est ajouté à sa date d'effet officielle (source « Auto », heures creuses reprises du tarif précédent) ; un tarif existant n'est jamais modifié. `ELECTRICITE_AUTO=false` désactive le relevé (à faire hors tarif réglementé).
- **Prix de l'essence** : table distincte des tarifs d'électricité. Chaque jour à 6h30 (et au démarrage), si le mois courant n'a pas encore de prix, le serveur relève la moyenne du SP95-E10 des stations du département (`ESSENCE_DEPARTEMENT`, 35 par défaut) sur l'open data des prix des carburants et l'enregistre au 1er du mois (source « Auto »). `ESSENCE_AUTO=false` désactive le relevé.

- **Relevés depuis la Zoé** : le conteneur `renault-sidecar` (profil Docker `renault` en local, actif par défaut dans `deploy/`) interroge MyRenault avec `RENAULT_EMAIL` / `RENAULT_PASSWORD` (`.env`). Chaque jour, le backend ajoute le kilométrage du 1er du mois (dans les 3 premiers jours) et, chaque dimanche, un relevé hebdomadaire et les recharges terminées (lieu Maison, % de batterie, dates converties en heure de Paris) sans jamais doubler ni modifier une recharge existante. `RENAULT_AUTO=false` désactive le relevé.

## Développement

```bash
export ADMIN_PASSWORD=... USER_PASSWORD=...   # ou un fichier .env
docker compose up -d db                       # base seule, port non exposé : ajouter "5432:5432" si besoin
cd backend && mvn spring-boot:run             # API sur :8080 (Java 25, Maven 3.9)
cd frontend && npm install && npx ng serve    # Node >= 22.22.3 ou 24, http://localhost:4200, proxy /api -> :8080
```
