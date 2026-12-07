# tp-devsecops — democyber

Application Spring Boot 4.2 (Java 21) avec une interface web (« Console DevSecOps ») et un pipeline CI/CD sécurisé.
Ce dépôt couvre les 4 TP : Git/Docker/CI (TP1), Gitleaks + Trivy (TP2), SonarCloud (TP3), Prometheus + Grafana (TP4).

## Interface web

Lancer l'application puis ouvrir <http://localhost:8080> :

- **État** : santé Actuator, uptime, mémoire JVM, graphique temps réel
- **Pipeline** : les étapes du workflow `ci.yml`
- **Suivi des TP** : checklists cochables avec les commandes à copier
- **Scanner** : démo de détection de secrets (API `POST /api/scan`, règles proches de Gitleaks)
- **Outils** : liens Actuator, Prometheus, Grafana, SonarCloud, Docker Hub

API : `GET /api/info`, `POST /api/scan`, `/actuator`, `/actuator/prometheus`.

## Lancer en local

```bash
mvn clean package
java -jar target/democyber-0.0.1-SNAPSHOT.jar          # http://localhost:8080

docker build -t <user>/democyber:latest .
docker run -p 8080:8080 <user>/democyber:latest

cd monitoring && docker compose up -d                   # Prometheus :9090, Grafana :3001 (admin/admin)
```

## Secrets GitHub Actions à créer

Settings → Secrets and variables → Actions :

| Secret | Valeur |
|---|---|
| `DOCKERHUB_USERNAME` | nom d'utilisateur Docker Hub |
| `DOCKERHUB_TOKEN` | Personal Access Token Docker Hub |
| `SONAR_TOKEN` | jeton SonarCloud (`sonar-token`) |
| `SONAR_ORGANIZATION` | clé de l'organisation SonarCloud |
| `SONAR_PROJECT_KEY` | clé du projet SonarCloud |

Tant qu'un secret manque, l'étape correspondante (login/push Docker Hub, SonarCloud) est sautée au lieu de faire échouer le pipeline.

---

# Compte rendu

## TP1 — Git, Maven, Docker, CI de base

- Dépôt `tp-devsecops` créé sans README, puis `git init`, `git add .`, `git commit -m "Initial commit"`, `git branch -M main`, `git remote add origin …`, `git push -u origin main`.
- `mvn clean package` produit `target/democyber-0.0.1-SNAPSHOT.jar` ; `java -jar` lance l'app sur le port 8080.
- Le `Dockerfile` est multi-étapes : build Maven puis image `eclipse-temurin:21-jre-alpine`, exécutée avec un utilisateur non-root et un `HEALTHCHECK`.
- `-p 8080:8080` relie le port 8080 du conteneur au port 8080 de la machine.
- `docker run --pull always` force le téléchargement de la dernière image publiée sur Docker Hub.
- Le jeton Docker Hub (PAT) permet à GitHub Actions de s'authentifier sans exposer le mot de passe réel ; il peut être révoqué à tout moment et limité en droits.

## TP2 — Gitleaks et Trivy

**Que fait Gitleaks ?** Il parcourt le code et l'historique Git à la recherche de secrets (jetons GitHub, clés AWS, clés privées, mots de passe…) à l'aide de règles regex et d'un calcul d'entropie. Placé avant la compilation, il bloque le pipeline dès qu'un secret est trouvé.

**Faux secret injecté** (`GITHUB_TOKEN = "ghp_…"`) : le pipeline échoue car le motif correspond à la règle `github-pat`. Gitleaks empêche la fuite de secrets dans un dépôt (souvent public), leur réutilisation par un attaquant et leur persistance dans l'historique.

**Déroulé réel sur ce dépôt (GitHub Actions)** :
- run #8 `test: inject fake secret` → **échec** (Gitleaks, règle `github-pat`)
- run #9 `test: comment out fake secret` → **échec aussi**
- run #10 `fix: remove fake secret from source code` → Gitleaks repasse au vert

**Si on commente la ligne :** le pipeline **échoue toujours**. Gitleaks analyse le texte brut, commentaires compris. Il faut supprimer le secret ; et comme il reste dans l'historique Git, il faut surtout le **révoquer**, puis éventuellement réécrire l'historique (`git filter-repo`, BFG) ou ajouter une exception (`.gitleaksignore`) pour un faux positif.

**Rapport `results.sarif`** : liste chaque fuite (règle, fichier, ligne, commit, auteur, date). L'analyser permet de savoir quoi révoquer et depuis quand le secret est exposé. Si un secret est détecté : révoquer/renouveler immédiatement, le retirer du code, nettoyer l'historique, le stocker dans GitHub Secrets ou un coffre (Vault), vérifier les journaux d'accès.

**Docker build + test** : l'étape vérifie que l'image se construit et que le conteneur démarre et répond en HTTP (`curl -f`). Tester avant de pousser évite de publier sur Docker Hub une image cassée qui serait ensuite déployée.

**Trivy** — paramètres :
- `image-ref` : image à scanner
- `format` : `table` (lisible dans les logs) ou `sarif`/`json` (rapport exploitable, uploadé en artifact `trivy-report`)
- `severity: CRITICAL,HIGH` : seuls ces niveaux sont pris en compte
- `exit-code: '1'` : le job échoue si une vulnérabilité de ces niveaux est trouvée (`0` = rapport seulement)
- `ignore-unfixed: true` : ignore les CVE sans correctif disponible

> Note sécurité : en mars 2026, les tags `aquasecurity/trivy-action` ≤ 0.34.2 (dont `0.20.0` cité dans le TP) ont été compromis puis supprimés (CVE-2026-33634). Le workflow épingle donc la version sûre **v0.35.0 par SHA de commit** et le binaire Trivy **v0.69.3** : c'est précisément une bonne pratique de sécurité de la chaîne d'approvisionnement.

**Résultat obtenu sur ce projet** : le premier scan Trivy a **fait échouer le pipeline** avec **31 vulnérabilités (9 CRITICAL, 22 HIGH)**, toutes dans les bibliothèques Java embarquées dans `app.jar` (Jackson notamment), apportées par Spring Boot 3.5.7. L'image de base Alpine n'en avait aucune. Correctif : mise à jour vers **Spring Boot 4.2.0** → nouveau scan : **0 vulnérabilité**, pipeline vert. C'est exactement le rôle de Trivy : empêcher la publication d'une image vulnérable et forcer la mise à jour des dépendances.

**Push** : `docker push` publie l'image ; vérifier avec `docker pull <user>/democyber:latest`.

## TP3 — SonarCloud

**Rôle** : SonarCloud fait de l'analyse statique (SAST) du code source : bugs, vulnérabilités, *security hotspots*, code smells, duplications, couverture de tests. Son **Quality Gate** sert de barrière : le code qui ne respecte pas les seuils ne devrait pas être fusionné/déployé.

**Statut final et notes (projet `medrayenfr_tp-devsecops`)** :
- Quality Gate : **Passed**
- Reliability : **A** (0 bug) · Maintainability : **A** (0 code smell) · Duplications : 0 %
- Couverture de tests : **96,2 %** (rapport JaCoCo généré par `mvn verify`)
- Security : la première analyse complète a donné **C**, avec 6 vulnérabilités, toutes **dans le pipeline lui-même** (`ci.yml`) et pas dans le code Java :
  - actions tierces référencées par tag au lieu d'un SHA de commit (`githubactions:S7637`) ;
  - secrets développés directement dans un bloc `run` (`githubactions:S7636`) ;
  - `curl` sans forcer HTTPS (`githubactions:S6506`).
  Corrections appliquées : épinglage par SHA, secrets passés via `env:`, `curl --proto '=https' --tlsv1.2` → Security **A**.

Leçon : la sécurité de la chaîne CI/CD fait partie du code à analyser (cf. l'attaque sur `trivy-action` en 2026).

**Règles de Quality Gate proposées** (sur le nouveau code) :
- 0 vulnérabilité, note Security = A
- 100 % des Security Hotspots revus
- note Reliability = A (0 bug bloquant/critique)
- note Maintainability = A (dette technique < 5 %)
- couverture de tests ≥ 80 %
- duplications ≤ 3 %
- pipeline bloqué si le Quality Gate échoue (`sonar.qualitygate.wait=true`)

**Différences** :

| Outil | Analyse | Cible | Détecte |
|---|---|---|---|
| Gitleaks | recherche de secrets | code + historique Git | jetons, mots de passe, clés |
| SonarCloud | SAST / qualité | code source | bugs, failles (injection…), code smells, couverture |
| Trivy | SCA / scan d'image | image Docker, dépendances, IaC | CVE des paquets OS et bibliothèques, mauvaises configurations |

Ils sont complémentaires : secrets → qualité/sécurité du code → sécurité de l'artefact livré.

## TP4 — Prometheus et Grafana

- `spring-boot-starter-actuator` + `micrometer-registry-prometheus` dans `pom.xml`.
- `application.properties` expose tous les endpoints et `/actuator/prometheus` (le TP indique `management.endpoint.prometheus.enabled=true`, syntaxe Spring Boot 3 ; en Spring Boot 4 l'équivalent est `management.endpoint.prometheus.access=unrestricted`).
- Le pipeline vérifie aussi, dans le conteneur, que `/actuator/prometheus` renvoie bien `jvm_memory_used_bytes`.
- `monitoring/docker-compose.yml` lance **trois services** sur le réseau `monitoring` : l'application `democyber` (construite depuis le Dockerfile), Prometheus (:9090) et Grafana (:3001 → port 3000 du conteneur).
- `monitoring/prometheus.yml` scrape `democyber:8080/actuator/prometheus` toutes les 5 s (Prometheus → Status → Targets doit afficher `UP`).
- Sous Windows : double-cliquer `scripts\start-monitoring.bat` (Docker Desktop démarré) ; équivalent de `cd monitoring && docker compose up -d --build`.
- Grafana : Connections → Data sources → Prometheus, URL `http://prometheus:9090`, Save & Test ; puis Import du dashboard **11378** (JVM, CPU, requêtes HTTP).
- Métrique métier ajoutée : `democyber_secret_scans_total` (nombre d'analyses lancées depuis l'interface web).
