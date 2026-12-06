# Services web et applications réparties - synthèse pour le rapport (critère B6 / A2)

## 1. Le besoin : des composants sur des machines différentes
Une application répartie est composée de composants qui s'exécutent sur des machines distinctes et coopèrent par
messages. Il faut donc : (1) décrire l'interface d'un composant distant, (2) rendre l'appel distant aussi simple qu'un appel
local, (3) transporter et coder les données, (4) retrouver le composant distant, (5) gérer les pannes.
RMI et CORBA répondent à ce besoin avec des middlewares **fortement couplés** à un langage (RMI : Java seul) ou à un
protocole binaire (CORBA : GIOP/IIOP, ORB). Les services web répondent au même besoin avec des **standards du Web**
(XML, HTTP) et visent l'**interopérabilité** entre plateformes et langages, y compris à travers les pare-feu.

## 2. Table de correspondance

| Concept réparti | RMI | CORBA | Service web SOAP | Service web REST | Dans ParkingFlow |
|---|---|---|---|---|---|
| Contrat d'interface | interface `Remote` | IDL | **WSDL** (+ XSD) | description informelle / OpenAPI, URI + verbes | `ParkingService.wsdl` (`?wsdl`), table d'URI REST |
| Côté client | **stub** | stub | **proxy** généré (wsimport) | client HTTP (`HttpClient`) | `com.parkingflow.parkingflow.client.soap` + `RestClient` |
| Côté serveur | skeleton (tie) | skeleton / POA | **skeleton** / endpoint JAX-WS (runtime) | ressource JAX-RS (`@Path`) | `ParkingServiceImpl` / `SpotResource`... |
| Annuaire / localisation | rmiregistry | Naming Service | URL du endpoint dans le WSDL (UDDI historique) | URI de la ressource | `Endpoint.publish(url, impl)` |
| Format des données (marshalling) | sérialisation Java | CDR | **XML** via **JAXB** | **JSON** via Jackson | `@XmlType`, `BillingSummary` / entités JSON |
| Protocole | JRMP / IIOP | GIOP / IIOP | SOAP sur HTTP | HTTP (verbes + codes) | port 8081 / 8080 |
| Erreurs distantes | `RemoteException` | exceptions IDL | **SOAP Fault** typé (`@WebFault`) | codes HTTP 4xx/5xx + corps JSON | `ParkingRuleFault` / 400-404-409 |
| Etat | souvent objet distant avec état | objets avec identité | opérations sans état | ressources sans état (HATEOAS en option) | état dans MySQL |
| Interopérabilité | Java uniquement | multi-langages mais ORB spécifique | tout langage avec XML + HTTP | tout client HTTP | JavaFX consomme les deux |

## 3. Cycle de vie d'un service SOAP (A3) et lien avec le middleware
1. **Exposition** : `@WebService`, `@WebMethod`, `@WebParam` sur l'interface/implémentation (équivalent de l'interface `Remote`).
2. **Publication** : `Endpoint.publish(...)` démarre le serveur HTTP léger et génère le **WSDL + XSD** (équivalent de l'enregistrement dans le registry / Naming Service).
3. **Contrat** : le client récupère `?wsdl` ; il décrit opérations, messages typés (XSD), binding SOAP et adresse.
4. **Consommation** : `wsimport` génère le **proxy** (stub) ; l'appel `port.calculateExitFee(...)` devient un message SOAP, transporté en HTTP, décodé par le **skeleton** du runtime JAX-WS qui invoque `ParkingServiceImpl`.
5. **Test et erreurs** : SoapUI ; `ParkingRuleFault` devient un `<soap:Fault>` dont le `<detail>` contient le bean JAXB `ParkingFaultInfo` ; le proxy le re-transforme en exception Java.
6. **Echange d'objets métier** : JAXB convertit `TicketInfo` / `BillingSummary` en XML et inversement (équivalent de la sérialisation RMI ou du CDR CORBA, mais neutre vis-à-vis du langage).

## 4. Pourquoi SOAP *et* REST dans ParkingFlow (A2, vidéo B4)
- **SOAP pour le moteur métier** (`registerEntry`, `calculateExitFee`) : opérations (verbes métier) avec règles strictes, contrat WSDL typé, erreurs métier **typées** (`SOAP Fault`), génération de proxy. C'est un style RPC orienté opération, proche de RMI/CORBA mais interopérable.
- **REST pour les ressources** (`spots`, `vehicles`, `tickets`) : CRUD simple, URI = noms de ressources, verbes HTTP, codes de statut, JSON léger, facile à mettre en cache et à tester (Postman, curl).
- **Séparation des couches** : modèle (`core` : entités JPA), métier (règles dans le service SOAP), services (SOAP et REST), présentation (JavaFX). Les deux services partagent la même base : une seule source de vérité.
- **Interopérabilité** : un client .NET ou Python peut consommer le WSDL ou l'API JSON sans connaître Java, ce qui est impossible avec RMI.
- **XML/XSD/XPath** : le rapport `parking-report.xml` valide la structure et les valeurs (pattern, enumeration, minInclusive, key/keyref) ; XPath interroge le document. Limite d'XSD 1.0 : on ne peut pas exprimer `exitTime >= entryTime` (XSD 1.1 `xs:assert`), d'où la complémentarité avec XPath et avec les règles du service.

## 5. Limites et comparaison honnête
| | RMI / CORBA | SOAP | REST |
|---|---|---|---|
| Performance | binaire, rapide | XML verbeux, plus lent | JSON léger |
| Couplage | fort | contrat fort mais neutre | faible, contrat implicite |
| Pare-feu | ports dédiés | HTTP | HTTP |
| Outillage | ORB / rmic | wsimport, WSDL, SoapUI | tout client HTTP |
| Typage fort | oui (IDL / interfaces) | oui (XSD) | non (validation côté serveur) |

## 6. Idées de captures pour le rapport
WSDL dans le navigateur ; SoapUI (requête + Fault `SPOT_NOT_AVAILABLE`) ; Postman (201, 400, 404, 409) ; MySQL avant/après ;
les 3 onglets JavaFX ; sortie de `ParkingReportTool` (valide / invalide) ; schéma d'architecture du README.
