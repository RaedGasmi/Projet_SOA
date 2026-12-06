# ParkingFlow

Application de **gestion de parking, de stationnement et de tarification**.
Mini-projet du cours *Architecture SOA et services web* (LSI3, Faculté des Sciences de Sfax, 2026-2027).

ParkingFlow est une application orientée services qui combine :

- **XML / XSD / XPath** (JAXP) pour modéliser, valider et interroger un rapport de parking ;
- un service **SOAP** (Jakarta XML Web Services + JAXB) qui porte le moteur métier ;
- un service **REST** (JAX-RS / Jersey) connecté à **MySQL** (JPA / Hibernate) pour le CRUD ;
- une interface graphique **JavaFX** qui remplace la console et consomme les deux services.

## Ce qui distingue le sujet

Au-delà d'un simple stockage de places et de tickets, l'application applique de vraies règles métier :

- une place **électrique** est réservée aux véhicules électriques (`SPOT_RESERVED_FOR_EV`) ;
- un **abonné** bénéficie de **20 % de réduction** ;
- la durée est **arrondie à l'heure commencée supérieure** (minimum 1 h) puis multipliée par le tarif horaire de la place ;
- la base garantit **un seul ticket ouvert par place et par véhicule** (colonnes générées + contraintes `UNIQUE`), ainsi que des contraintes `CHECK` sur les codes, types, statuts, tarifs et dates.

## Architecture

| Module | Technologie | Rôle |
|---|---|---|
| `parkingflow-core` | JPA / Hibernate 6 + MySQL | Entités, DAO, persistance partagée (source unique de vérité) |
| `parkingflow-xml` | JAXP (validation XSD + XPath) | `parking-report.xml` / `.xsd` + `ParkingReportTool` |
| `parkingflow-soap` | Jakarta XML Web Services + JAXB | Moteur métier : `registerEntry`, `calculateExitFee`, `ParkingRuleFault` |
| `parkingflow-rest` | JAX-RS (Jersey 3) sur Tomcat 10.1 | CRUD `spots`, `vehicles`, `tickets` (JSON) |
| `parkingflow-fx` | JavaFX 17 | Interface graphique : REST + proxy SOAP (wsimport) + outils XML |

### Schéma d'architecture

```mermaid
flowchart TB
    subgraph PRES["Couche présentation"]
        FX["<b>Interface JavaFX 17</b><br/>parkingflow-fx<br/>3 onglets : REST · SOAP · XML"]
    end

    subgraph SERV["Couche services"]
        SOAP["<b>Service SOAP</b><br/>Jakarta XML Web Services + JAXB<br/>Endpoint · port 8081<br/>registerEntry · calculateExitFee"]
        REST["<b>Service REST</b><br/>JAX-RS / Jersey 3 sur Tomcat 10.1<br/>port 8080 · JSON<br/>/spots · /vehicles · /tickets"]
        XML["<b>Outils XML</b><br/>JAXP : XSD + XPath<br/>parking-report.xml / .xsd"]
    end

    subgraph DATA["Couche modèle et données"]
        CORE["<b>parkingflow-core</b><br/>Entités JPA + DAO<br/>Hibernate 6"]
        DB[("<b>MySQL 8</b><br/>parkingflow<br/>parking_spot · vehicle · parking_ticket")]
    end

    FX -- "SOAP/HTTP<br/>proxy généré depuis le WSDL" --> SOAP
    FX -- "HTTP / JSON<br/>GET · POST · PUT · DELETE" --> REST
    FX -- "appel Java (JAXP)" --> XML
    SOAP -- "règles métier" --> CORE
    REST -- "CRUD" --> CORE
    CORE -- "JDBC" --> DB
```

### Cycle de vie d'un appel SOAP (exemple : `calculateExitFee`)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client JavaFX<br/>(proxy / stub)
    participant S as Service SOAP<br/>(skeleton JAX-WS)
    participant M as ParkingServiceImpl<br/>(métier)
    participant D as core (JPA)
    participant DB as MySQL

    C->>S: GET ?wsdl (contrat WSDL + XSD)
    S-->>C: WSDL
    C->>S: SOAP Request calculateExitFee(ticketId, exitIsoDate)
    S->>M: appel de la méthode (JAXB : XML → objets)
    M->>D: charger le ticket, la place, le véhicule
    D->>DB: SELECT
    DB-->>D: données
    alt règle respectée
        M->>M: durée arrondie à l'heure sup. × tarif (−20 % si abonné)
        M->>D: fermer le ticket (CLOSED) + montant
        D->>DB: UPDATE
        M-->>S: BillingSummary
        S-->>C: SOAP Response (JAXB : objets → XML)
    else règle violée
        M-->>S: ParkingRuleFault
        S-->>C: SOAP Fault (code, détail)
    end
```

<details>
<summary>Version texte du schéma (si Mermaid ne s'affiche pas)</summary>

```
Interface JavaFX --HTTP/JSON--> REST (Tomcat :8080) --\
                 --SOAP/WSDL--> SOAP (Endpoint :8081) --+--> core (JPA) --> MySQL
                 --JAXP-------> XML / XSD / XPath
```

</details>

**Séparation des couches** : modèle (`core`), métier (règles dans le service SOAP), services (SOAP et REST), présentation (JavaFX).

## 1. Prérequis

| Outil | Version |
|---|---|
| JDK | 17 ou plus (17 recommandé) |
| Maven | 3.9+ (connexion internet nécessaire au premier build) |
| MySQL | 8.0.16+ (les contraintes `CHECK` ne sont appliquées qu'à partir de cette version) |
| Apache Tomcat | **10.1.x** (espace de noms Jakarta EE 10 ; Tomcat 9 ne fonctionne **pas**) |

JavaFX est téléchargé par Maven (aucune installation manuelle). SoapUI et Postman sont optionnels, pour les tests.

## 2. Créer la base de données

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

Connexion par défaut utilisée par le code : `jdbc:mysql://localhost:3306/parkingflow`, utilisateur `root`, **mot de passe vide**.
Pour la modifier, définissez des variables d'environnement dans le terminal qui lance le service SOAP **et** dans celui qui lance Tomcat :

```bash
# Linux / macOS
export DB_URL="jdbc:mysql://localhost:3306/parkingflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USER=root
export DB_PASSWORD=votre_mot_de_passe

# Windows (cmd)        : set DB_USER=root     et   set DB_PASSWORD=votre_mot_de_passe
# Windows (PowerShell) : $env:DB_PASSWORD="votre_mot_de_passe"
```

## 3. Compiler le projet

```bash
mvn clean install
```

Cette commande exécute aussi `wsimport` (module `parkingflow-fx`) sur `src/main/resources/wsdl/ParkingService.wsdl`
pour générer le **proxy** du client SOAP dans le package `com.parkingflow.parkingflow.client.soap`.
Le service SOAP n'a **pas** besoin d'être démarré pour la compilation.

> **Remarque IntelliJ** : le proxy est généré par Maven pendant la phase `generate-sources`. Ne créez ni ne modifiez
> manuellement de classes dans `target/generated-sources`. Si IntelliJ affiche d'anciens imports, utilisez
> *File → Invalidate Caches… → Invalidate and Restart*, puis rechargez tous les projets Maven.

## 4. Démarrer les trois parties (3 terminaux)

### 4.1 Service SOAP (port 8081)

```bash
mvn -pl parkingflow-soap exec:java
```

- Endpoint : `http://localhost:8081/parkingflow/ParkingService`
- **WSDL** : `http://localhost:8081/parkingflow/ParkingService?wsdl` (à ouvrir dans un navigateur ; le XSD est généré avec le WSDL)
- Autre URL : `mvn -pl parkingflow-soap exec:java -Dexec.args="http://localhost:9000/pf"`

### 4.2 Service REST (Tomcat, port 8080)

```bash
cp parkingflow-rest/target/parkingflow-rest.war $CATALINA_HOME/webapps/    # Windows : copier dans %CATALINA_HOME%\webapps
$CATALINA_HOME/bin/startup.sh                                               # Windows : bin\startup.bat
```

URL de base : `http://localhost:8080/parkingflow-rest/api`. Vérification rapide :

```bash
curl "http://localhost:8080/parkingflow-rest/api/spots?status=AVAILABLE&type=ELECTRIC"
```

(Avec IntelliJ, vous pouvez aussi créer une configuration d'exécution Tomcat avec le WAR comme artefact.)

### 4.3 Interface JavaFX

```bash
mvn -pl parkingflow-fx javafx:run
```

URL personnalisées : définissez `REST_URL` et `SOAP_URL` avant le lancement, par exemple :

```bash
REST_URL=http://hote:8080/parkingflow-rest/api SOAP_URL=http://hote:8081/parkingflow/ParkingService mvn -pl parkingflow-fx javafx:run
```

(PowerShell : `$env:SOAP_URL="..."`)

### 4.4 XML / XSD / XPath en console (sans serveur)

```bash
mvn -pl parkingflow-xml exec:java
```

L'onglet 3 de l'interface graphique fait la même chose de façon interactive.

## 5. Scénarios de démonstration et de test

Remise à zéro des données entre deux démos : relancer `schema.sql` puis `data.sql`.

### 5.1 SOAP (onglet 2 de l'interface, ou SoapUI : *New SOAP project* avec l'URL `?wsdl`)

| Scénario | Entrée | Résultat attendu |
|---|---|---|
| Entrée nominale | plaque `401-TUN-7789`, place `A-02` | ticket `OPEN`, la place passe à `OCCUPIED` |
| Place non disponible | plaque `401-TUN-7789`, place `A-01` | Fault `SPOT_NOT_AVAILABLE` (A-01 est occupée) |
| Place en maintenance | place `A-03` | Fault `SPOT_NOT_AVAILABLE` |
| Règle « bonus » | plaque `401-TUN-7789` (voiture), place `B-02` (électrique) | Fault `SPOT_RESERVED_FOR_EV` |
| Plaque / place inconnue | `999-TUN-1`, `Z-99` | Fault `VEHICLE_NOT_FOUND` / `SPOT_NOT_FOUND` |
| Tarif standard | ticket **1** (A-01, 2,00/h), sortie `2026-12-04T10:30:00` | 2 h 30 → 3 h → **6,00 TND** |
| Tarif abonné | ticket **2** (B-01, 3,50/h, abonné), sortie `2026-12-04T10:00:00` | 1 h → 3,50 − 20 % = **2,80 TND** |
| Tarif VIP + abonné | ticket **3** (V-01, 6,00/h, abonné), sortie `2026-12-04T10:45:00` | 3 h 15 → 4 h → 24,00 − 20 % = **19,20 TND** |
| Sortie avant l'entrée | ticket 1, sortie `2026-12-04T07:00:00` | Fault `INVALID_EXIT_TIME` |
| Ticket non ouvert | ticket **4** (`CLOSED`) | Fault `TICKET_NOT_OPEN` |

Requête SOAP brute avec `curl` :

```bash
curl -s -H "Content-Type: text/xml; charset=utf-8" http://localhost:8081/parkingflow/ParkingService -d '
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:pf="http://parkingflow.tn/soap">
  <soapenv:Body>
    <pf:calculateExitFee>
      <ticketId>1</ticketId>
      <exitIsoDate>2026-12-04T10:30:00</exitIsoDate>
    </pf:calculateExitFee>
  </soapenv:Body>
</soapenv:Envelope>'
```

### 5.2 REST (onglet 1 de l'interface, ou Postman / curl)

| Méthode + URI | Succès | Erreurs |
|---|---|---|
| `GET /spots?status=AVAILABLE&type=ELECTRIC` | 200 | 400 valeur d'énumération invalide |
| `GET /spots/{id}` | 200 | 404 |
| `POST /spots` | 201 + en-tête `Location` | 400 validation, 409 code déjà existant |
| `PUT /spots/{id}` | 200 | 400, 404, 409 |
| `DELETE /spots/{id}` | 204 | 404, 409 (la place a des tickets) |
| `GET/POST/PUT/DELETE /vehicles[...]` (`?vehicleType=&hasSubscription=`) | idem | idem (409 plaque en double / véhicule avec tickets) |
| `GET/POST/PUT/DELETE /tickets[...]` (`?status=&spotCode=&licensePlate=`) | idem | 400 dates ou références invalides, 409 place indisponible / véhicule déjà garé |

```bash
# 201 Created
curl -i -X POST http://localhost:8080/parkingflow-rest/api/spots -H "Content-Type: application/json" \
     -d '{"code":"D-01","type":"VIP","hourlyRate":8.00,"status":"AVAILABLE"}'

# 409 Conflict (même code une 2e fois)
curl -i -X POST http://localhost:8080/parkingflow-rest/api/spots -H "Content-Type: application/json" \
     -d '{"code":"D-01","type":"VIP","hourlyRate":8.00,"status":"AVAILABLE"}'

# 400 Bad Request (code et tarif invalides)
curl -i -X POST http://localhost:8080/parkingflow-rest/api/spots -H "Content-Type: application/json" \
     -d '{"code":"bad","type":"VIP","hourlyRate":0.1,"status":"AVAILABLE"}'

# 409 Conflict (la place 1 a des tickets)
curl -i -X DELETE http://localhost:8080/parkingflow-rest/api/spots/1
```

Les erreurs ont toujours la même forme : `{"status":409,"error":"Conflict","message":"..."}`.

### 5.3 XML / XSD / XPath

Onglet 3 : « Valid sample » → *Validate* = **VALID** ; « Invalid sample » → *Validate* = **4 erreurs** (pattern, enumeration, minInclusive, keyref).

Résultats XPath attendus :

| Requête | Résultat |
|---|---|
| Places électriques disponibles | `B-02`, `B-03` |
| Tickets ouverts | `123-TUN-4567`, `245-TUN-8812`, `310-TUN-9054` |
| Chiffre d'affaires total | `32.20` |
| Chiffre d'affaires VIP | `19.20` |
| Abonnés | `245-TUN-8812`, `310-TUN-9054` |
| Places en maintenance | `1` |

> Limite de XSD 1.0 : on ne peut pas exprimer « heure de sortie ≥ heure d'entrée » (il faudrait `xs:assert` de XSD 1.1).
> Cette règle est donc vérifiée par le service et par la contrainte `CHECK` de la base.

## 6. Régénérer le proxy SOAP à la main (optionnel, pour le rapport)

Maven le fait automatiquement. Pour montrer l'étape manuelle du cycle de vie avec le service démarré, utilisez un `wsimport`
indépendant du JDK (le JDK 17 ne le fournit plus), par exemple celui de la distribution Jakarta XML Web Services :

```bash
wsimport -keep -p com.parkingflow.parkingflow.client.soap -s out http://localhost:8081/parkingflow/ParkingService?wsdl
```

`wsgen` permet de générer de la même façon le WSDL et le XSD à partir de `ParkingServiceImpl` (approche *code-first* ou *contract-first*, à discuter dans le rapport).

## 7. Dépannage

| Symptôme | Cause probable / solution |
|---|---|
| `404` sur `/parkingflow-rest/api/...` | WAR non déployé ou Tomcat < 10 ; vérifier que `webapps/parkingflow-rest` existe et consulter les logs Tomcat |
| `Communications link failure` / `Access denied` | MySQL arrêté ou `DB_URL` / `DB_USER` / `DB_PASSWORD` incorrects (pour Tomcat, définir les variables **avant** `startup`) |
| L'interface affiche « SOAP call failed » | Démarrer d'abord le service SOAP (4.1) ; le WSDL doit s'ouvrir dans le navigateur |
| Port 8081 / 8080 déjà utilisé | Changer l'URL SOAP (`exec.args`) et passer la même valeur à l'interface ; changer le port de Tomcat dans `conf/server.xml` |
| Contraintes `CHECK` ignorées | MySQL antérieur à 8.0.16 |
| `javafx:run` signale un problème de runtime JavaFX | Utiliser JDK 17+, lancer depuis la racine du projet, laisser Maven télécharger les artefacts `org.openjfx` |

## 8. Contenu du dépôt

```
parkingflow/
├── pom.xml                 POM parent (modules, versions)
├── sql/                    schema.sql + data.sql (création de la base et jeu de test)
├── parkingflow-core/       entités JPA, DAO
├── parkingflow-xml/        parking-report.xml / .xsd + ParkingReportTool
├── parkingflow-soap/       service SOAP (JAX-WS + JAXB)
├── parkingflow-rest/       service REST (Jersey) -> parkingflow-rest.war
├── parkingflow-fx/         interface JavaFX + WSDL du proxy
└── docs/                   SYNTHESE_THEORIQUE.md (services web et applications réparties)
```

Les dossiers générés (`target/`, `.idea/`) ne sont pas versionnés.

## 9. Lien avec le cours

La synthèse théorique (correspondance WSDL ↔ interface `Remote` de RMI ↔ IDL de CORBA, proxy ↔ stub, skeleton, choix SOAP / REST,
comparaison des middlewares) se trouve dans [`docs/SYNTHESE_THEORIQUE.md`](docs/SYNTHESE_THEORIQUE.md).

## Auteurs

Mohamed Amin Guirat et son binôme : *(ajoutez ici le nom de votre binôme)* — LSI3, Faculté des Sciences de Sfax.
