# Couverture du SI de l'Entraide Nationale par le projet CEF-Manager

Analyse du code source du dépôt, macro-processus par macro-processus. Date de l'analyse : 29/12/2026.
Toutes les affirmations s'appuient sur un fichier du dépôt (chemins relatifs à la racine du dépôt). Les statuts
suivent la convention demandée : **RÉALISÉ** (de bout en bout), **PARTIEL**, **ABSENT**, **À CONFIRMER**.

**Résumé en une phrase.** CEF-Manager est une plateforme dédiée à un seul métier, la formation des centres d'éducation et de
formation (MP6), qu'elle couvre bien. Elle ne contient aucune fonction pour l'accueil social, le SAMU social, la protection de l'enfance,
l'aide spéciale ANSS, le handicap (COAPH) ni les subventions (MP1 à MP5), et seulement des éléments partiels pour les établissements (MP7)
et les partenariats (MP8).

---

## 1. Fiche du projet

| Rubrique | Contenu | Preuve |
|---|---|---|
| Nom | « CEF-Manager », affiché dans l'application sous le titre « منصة التتبع – التكوين التأهيلي بمراكز التربية والتكوين » | `README.md`, `captures_cef-manager/GEN_connexion.png` |
| Objectif | Suivre les bénéficiaires des centres d'éducation et de formation, de l'inscription au diplôme ; gérer les centres et les ressources humaines ; instruire les demandes d'ouverture de filière ; produire les statistiques officielles | `README.md` (début) |
| Utilisateurs et rôles | 3 profils actifs : **ADMIN** (tout, gère les comptes), **REGIONAL** (lecture seule sur sa région, valide les demandes de filière), **PROVINCIAL** (écrit sur sa province). 3 autres profils sont prévus dans la base mais non utilisés (responsable de centre, agent RH, lecture seule) | `backend/src/main/java/ma/entraidenationale/cef/security/AppRole.java`, `docs/data-model.md` |
| Technologies | Serveur : Java 21, Spring Boot 4.1, base MySQL 8 avec Flyway ; interface : Next.js 16, arabe (de droite à gauche) et français ; déploiement par Docker et proxy Nginx | `backend/pom.xml`, `docs/frontend.md`, `docker-compose.yml`, `deploy/` |
| Modules principaux | Organisation (régions, provinces, communes, centres, associations partenaires) ; Formation (filières, saisons) ; Bénéficiaires ; Inscriptions, examens, diplômes, bulletin ; Ressources humaines (dont import depuis SUIVI RH) ; Demandes de filière ; Statistiques ; Comptes et sécurité ; Journal d'audit | arborescence `backend/src/main/java/ma/entraidenationale/cef/` |
| État apparent | **En développement avancé, préparé pour un déploiement.** Version `0.1.0-SNAPSHOT` ; 227 tests automatisés (exécutés avec succès le 24/12/2026) ; profils `dev` (données fictives) et `prod` ; scripts d'installation et de mise à jour sur un serveur Ubuntu. Le code ne permet pas de savoir si le système est réellement en production : **À CONFIRMER** | `backend/pom.xml`, `backend/src/main/resources/application-prod.yml`, `deploy/installer-ubuntu.sh`, `docs/deploiement.md` |

---

## 2. Synthèse MP1 à MP8

| Macro-processus | Couverture | Explication |
|---|---|---|
| MP1 Accueil, écoute et orientation sociale | **Aucun** | Aucun dossier de demande sociale, ni orientation, ni suivi AMO. Seul un inventaire des locaux (« espace d'accueil et d'orientation », « espace d'aide sociale ») figure dans la fiche d'un centre |
| MP2 Mise à l'abri et urgence (SAMU social) | **Aucun** | Aucune tournée, intervention, place d'hébergement ni nuitée |
| MP3 Protection de l'enfance et familles | **Aucun** | Aucun signalement ni dossier d'enfant. Les crèches n'existent que comme type de local d'un centre |
| MP4 Aide spéciale aux enfants (ANSS) | **Aucun** | Aucune fonction d'éligibilité, de dépôt ni de réclamation |
| MP5 Handicap (COAPH) | **Aucun** | Le handicap n'est qu'une case de la situation sociale d'un bénéficiaire de formation (catégorie statistique). Pas de stock, d'aide technique ni de subvention |
| MP6 Formation et insertion (CEF) | **Fort** | Inscription, examens, diplômes, bulletin, statistiques officielles, demandes d'ouverture de filière : de bout en bout. Manquent : l'assiduité au jour le jour, l'insertion à six mois et l'enquête de réponse |
| MP7 Établissements de protection sociale | **Partiel** | Référentiel détaillé des centres de formation (territoire, bâtiment, locaux, gestion, partenaires). Manquent la capacité, l'occupation, les admissions et sorties d'établissement, les besoins de mise à niveau |
| MP8 Partenariats, conventions, subventions | **Partiel** | Associations partenaires et description d'une convention par centre (objet, date, référence, évaluation). Manquent les montants, versements, justificatifs, eWorld et ONCF |

---

## 3. Détail par macro-processus

Aucune section n'est rédigée pour MP1 à MP5 : le code ne contient rien qui les concerne au-delà des éléments déjà cités dans la
synthèse. Les « évolutions » sont des pistes ; l'effort est une estimation de l'analyste (petit = quelques jours,
moyen = quelques semaines, grand = plusieurs mois), à confirmer avec l'équipe de développement.

### 3.1 MP1 à MP5 : ce qui est présent et ce qui peut être réutilisé

| Macro-processus | Statut global | Élément existant le plus proche | Fichier preuve |
|---|---|---|---|
| MP1 | ABSENT | Inventaire des locaux d'un centre : 19 types d'espaces dont « espace d'accueil et d'orientation », « espace d'aide sociale », « incubateur social ». C'est un inventaire, pas un suivi de dossiers | `backend/src/main/resources/db/migration/V1__organization.sql`, `V15__spaces_and_beneficiary_precisions.sql` |
| MP2 | ABSENT | Aucun | recherche dans le code : aucun terme lié (tournée, nuitée, hébergement) |
| MP3 | ABSENT | Locaux « crèche », « jardin d'enfants », « espace enfants » dans l'inventaire d'un centre. Aucune inscription d'enfant, aucun signalement | `V15__spaces_and_beneficiary_precisions.sql` |
| MP4 | ABSENT | Aucun | idem |
| MP5 | ABSENT | Champ « type de handicap » du bénéficiaire de formation ; sert uniquement à la catégorie statistique « personnes en situation de handicap » | `V3__beneficiaries.sql`, `docs/statistics-rules.md` |

**Éléments techniques réutilisables pour ces macro-processus** (ce qui existe déjà et éviterait de repartir de zéro) :
la hiérarchie région > province > commune ; la gestion des comptes avec portée territoriale
(`backend/.../security/ScopeSql.java`) ; le journal d'audit ; le circuit de validation par étapes avec pièces jointes
(`backend/.../filiererequest/`) ; les exports Excel et PDF. **Évolution proposée** : un nouveau module par macro-processus,
sur le modèle du circuit des demandes de filière. Effort : **grand** par macro-processus (modèle de données et règles métier
à définir avec les directions concernées).

### 3.2 MP6 Formation et insertion (CEF, E-Formation)

**a. Besoins et statuts**

| Besoin | Statut | Fonctionnalité existante | Fichier preuve |
|---|---|---|---|
| Inscription | **RÉALISÉ** | Fiche du bénéficiaire (identité, situation sociale à choix multiple, niveau d'études) ; inscription à une filière d'un centre pour une saison ; une inscription par saison ; une filière n'est accessible que si elle est affectée au centre ; départ avec date et motif ; réintégration ; suppression | `backend/.../enrollment/api/EnrollmentController.java`, `V3__beneficiaries.sql`, `V4__enrollment_exams.sql`, `docs/data-model.md` |
| Assiduité | **ABSENT** | Pas de présence ni d'absence au jour le jour. Le statut « absent » désigne uniquement l'absence à l'examen final | `backend/.../enrollment/domain/EnrollmentStatus.java`, `docs/statistics-rules.md` |
| Certification | **RÉALISÉ** | Session d'examen normale puis rattrapage ; saisie des trois moyennes ; seuil de réussite (10/20 modifiable) ; résultat et mention calculés ; clôture (diplômé, recalé, absent) ; enregistrement du diplôme (numéro de série, date de remise) ; bulletin de notes imprimable en PDF | `backend/.../enrollment/service/EnrollmentService.java`, `ExamService.java`, `DiplomaService.java`, `ExamCalculatorTest.java`, `MP6_fiche-beneficiaire.png`, `MP6_bulletin-notes.png` |
| Insertion à six mois | **ABSENT** | Aucune donnée sur le devenir après la formation. Le mot « insertion » n'apparaît que dans le nom d'un ministère de la liste des organismes | recherche dans le code et les migrations |
| Taux de réponse à l'enquête | **ABSENT** | Aucune enquête ni relance | idem |

**b. Fonctionnalités utiles non demandées dans la liste**

| Fonctionnalité | Description | Fichier preuve |
|---|---|---|
| Demandes d'ouverture ou de modification de filière | Circuit en 4 étapes (province > région > administration centrale > attribution au centre), 8 pièces PDF (20 Mo max.), renvoi, rejet, historique | `backend/.../filiererequest/`, `V7__filiere_requests.sql`, `MP6_fiche-demande-filiere.png` |
| Catalogue de 94 filières et affectation aux centres | Gestion et activation des filières ; saisons de formation | `V13__filiere_catalog.sql`, `backend/.../training/` |
| Ressources humaines des centres | Fiche des agents par type (agent, bénévole, coordinateur pédagogique, formateur invité) et statut administratif ; mutations ; enseignements ; prestations et rémunération des formateurs invités (brut, impôt 30 %, net) ; import depuis SUIVI RH pour le personnel de l'Entraide Nationale | `backend/.../hr/`, `V5__employees.sql`, `V16__employee_types_and_salary.sql`, `docs/api.md` |
| Statistiques officielles | Tableau région > province > filière > catégorie ; export Excel et PDF (voir section 5) | `backend/.../statistics/`, `docs/statistics-rules.md` |
| Historique des modifications | Qui a modifié quoi sur un bénéficiaire, un agent ou une demande | `backend/.../audit/` |

**c. Ce qui manque et évolution proposée**

| Manque | Évolution proposée | Effort |
|---|---|---|
| Assiduité | Feuille de présence par séance, taux d'assiduité par filière | Moyen |
| Insertion à six mois et enquête | Fiche de suivi post-formation (situation à 6 mois, relances, taux de réponse) | Moyen |
| Lien avec E-Formation | **À CONFIRMER** : aucun lien technique avec E-Formation n'existe dans le code. À définir avec le métier | À évaluer |
| Identifiant national du bénéficiaire | Le numéro d'inscription n'est unique que dans un centre ; le numéro de pièce d'identité n'est pas contrôlé comme unique (voir section 4) | Petit |

### 3.3 MP7 Établissements de protection sociale

Périmètre réel : **uniquement les centres d'éducation et de formation (CEF)**, pas les autres établissements de protection sociale.

**a. Besoins et statuts**

| Besoin | Statut | Fonctionnalité existante | Fichier preuve |
|---|---|---|---|
| Référentiel des sites : catégorie | **PARTIEL** | Un seul type d'établissement (centre de formation). Pas de catégorie d'établissement | `V1__organization.sql` |
| Référentiel : gestionnaire | **PARTIEL** | Mode de gestion (direct, association avec directeur de l'Entraide Nationale, association seule) et association partenaire | `V1__organization.sql` (`management_mode`, `center_association`) |
| Référentiel : financeurs | **PARTIEL** | 23 organismes partenaires (gendarmerie, INDH, OCP…) et 13 organismes mettant le terrain à disposition. Aucun montant ni rôle de financeur | `V11__reference_data.sql`, `docs/data-model.md` |
| Référentiel : fiche du site | **RÉALISÉ** | Territoire (région, province, commune), adresse, type de bâtiment, étages et surfaces, 19 types d'espaces, situation foncière, mode de gestion, filières du centre, effectifs | `backend/.../organization/`, `MP7_fiche-centre.png`, `MP7_formulaire-centre.png` |
| Capacité autorisée | **ABSENT** | Aucune capacité ni nombre de places | recherche : aucune colonne de capacité |
| Présences simultanées | **ABSENT** | Aucune | idem |
| Admissions et sorties | **PARTIEL** | Inscriptions et départs de bénéficiaires de formation, par saison. Pas d'admissions ni de sorties d'établissement au sens hébergement ou protection | `V4__enrollment_exams.sql` |
| Demandes en attente | **ABSENT** | Aucune file de demandes d'admission (la file « actionnable » des demandes de filière est un autre sujet) | `backend/.../filiererequest/` |
| Fermetures | **PARTIEL** | Un centre peut être désactivé ou réactivé ; ni date, ni motif de fermeture | `backend/.../organization/api/CenterController.java` (`PATCH /{id}/active`) |
| Besoins de mise à niveau | **ABSENT** | Aucun champ ni écran | recherche dans le code |
| Date de dernière mise à jour | **PARTIEL** | Le centre enregistre la date et l'auteur de sa dernière modification dans la base, mais cette information n'est pas exploitée dans une liste ni un indicateur. De plus, les modifications des centres ne sont pas reprises dans le journal d'audit | `V1__organization.sql` (`updated_at`, `updated_by`), `backend/.../organization/service/` (aucun appel d'audit) |
| Taux d'occupation | **ABSENT** | Impossible sans capacité | — |
| Urbain et rural | **PARTIEL** | Chaque centre est marqué urbain ou rural ; cette information n'entre dans aucune statistique | `V1__organization.sql` (`area_type`), `backend/.../statistics/StatisticsService.java` (non utilisé) |

**b. Fonctionnalités utiles non demandées**

Export Excel de la liste des centres ; fiche avec décomptes automatiques (bénéficiaires, agents, filières) ; contrainte garantissant
qu'une commune appartient bien à la province du centre ; découpage territorial officiel complet (12 régions, 82 provinces, 1 523 communes)
(`docs/data-model.md`, `backend/.../organization/api/CenterController.java`).

**c. Ce qui manque et évolution proposée**

| Manque | Évolution proposée | Effort |
|---|---|---|
| Typologie d'établissements (autres que les CEF) | Ajouter la catégorie d'établissement et ses spécificités | Grand |
| Capacité, occupation, taux d'occupation | Capacité autorisée par site, effectif présent saisi périodiquement, taux calculé | Moyen |
| Fermetures, besoins de mise à niveau | Historique de fermeture (dates, motif) ; fiche de besoins | Petit à moyen |
| Statistiques urbain / rural | Ajouter ce regroupement aux statistiques existantes | Petit |
| Traçabilité des modifications de centres | Brancher le journal d'audit sur les centres | Petit |

### 3.4 MP8 Partenariats, conventions et subventions

**a. Besoins et statuts**

| Besoin | Statut | Fonctionnalité existante | Fichier preuve |
|---|---|---|---|
| Profils associatifs | **PARTIEL** | Une association n'a que son nom (arabe et français). Création et modification par l'administration ; pas d'adresse, de représentant, de statut juridique ni d'identifiant | `V1__organization.sql` (table `association`), `backend/.../organization/api/AssociationController.java` |
| Conventions et engagements | **PARTIEL** | Pour chaque centre : association, objet, date et référence de la convention, partenaires concernés, évaluation du partenariat (bonne à faible), mesure prise (étendre, poursuivre, mettre fin). Descriptif seulement : pas de durée, d'engagements chiffrés ni de statut | `V1__organization.sql` (`center_association`), `MP7_fiche-centre.png`, `MP8_centre-associations-partenaires.png` |
| Montants prévus et versés | **ABSENT** | Aucun montant (les seuls montants du projet sont la rémunération horaire des formateurs invités) | `V16__employee_types_and_salary.sql` |
| Dates de paiement | **ABSENT** | Aucune | — |
| Prestations justifiées | **ABSENT** | Aucune. Les 8 pièces des demandes de filière sont des pièces d'ouverture (dont la convention de partenariat), pas des justificatifs de prestation | `V7__filiere_requests.sql` |
| Identifiants communs | **ABSENT** | L'association n'a que son numéro interne ; pas d'identifiant partagé avec d'autres systèmes | `V1__organization.sql` |
| eWorld, ONCF | **ABSENT** | Aucune mention dans le code, la configuration ni la documentation | recherche dans tout le dépôt |

**b. Fonctionnalités utiles non demandées** : la convention de partenariat est exigée comme pièce (2 fichiers PDF) dans les demandes d'ouverture
de filière (`docs/api.md`, `backend/.../filiererequest/`).

**c. Ce qui manque et évolution proposée**

| Manque | Évolution proposée | Effort |
|---|---|---|
| Profil associatif complet | Fiche association (statut, représentant, coordonnées, identifiant) | Petit |
| Convention et engagements financiers | Entité convention distincte du centre, avec durée, montants prévus et versés, échéancier, pièces justificatives | Grand |
| Liens eWorld et ONCF | **À CONFIRMER** : nature des échanges (fichier, interface) à définir avec les directions concernées | À évaluer |

---

## 4. Données et échanges

**Principales entités** (`docs/data-model.md`, `backend/src/main/resources/db/migration/V1…V18`) : direction régionale, direction provinciale,
commune, centre, espace et type d'espace, association, partenaire, filière, saison, bénéficiaire, inscription, session d'examen, diplôme,
agent, affectation, enseignement, prestation de formateur invité, demande de filière, pièce, étape de validation, compte utilisateur,
jeton de session, journal d'audit.

**Identifiants utilisés**

| Objet | Identifiant | Remarque | Preuve |
|---|---|---|---|
| Bénéficiaire | Numéro interne ; numéro d'inscription unique **par centre** ; numéro d'ordre par centre ; numéro de pièce d'identité facultatif | Pas d'identifiant national unique ; pas de contrôle de doublon d'identité entre centres | `V3__beneficiaries.sql` |
| Association | Numéro interne et nom arabe (unique) | Aucun identifiant partagé | `V1__organization.sql` |
| Établissement (centre) | Code unique (ex. `CAS-01` dans les données de démonstration) | | `V1__organization.sql` |
| Agent | Numéro interne ; pour le personnel de l'Entraide Nationale, le numéro de matricule venant de SUIVI RH est conservé comme numéro d'ordre | Le PPR sert à l'import mais n'est pas conservé | `backend/.../hr/suivirh/SuiviRhService.java` |

**Interfaces de programmation** : API REST complète documentée dans `docs/api.md` ; documentation interactive (Swagger) activée en développement.

**Imports** : import de personnel depuis SUIVI RH (lecture seule, authentification par jeton ou signature) ; aucun import Excel de bénéficiaires ou de centres.
**Exports** : Excel des bénéficiaires, centres, ressources humaines et statistiques ; PDF des statistiques et du bulletin de notes
(`backend/.../*/api/*Controller.java`).

**Liens avec d'autres systèmes** : SUIVI RH uniquement. Le fonctionnement réel de cette liaison dépend de l'accès réseau interne
(**À CONFIRMER** côté exploitation). Aucun lien avec E-Formation, eWorld, ONCF, AMO, RSU ou ANSS.

---

## 5. Indicateurs et tableaux de bord déjà calculables

Définitions : `docs/statistics-rules.md`, `backend/.../statistics/StatisticsService.java`.

| Indicateur | Définition | Où |
|---|---|---|
| Inscrits | Toutes les inscriptions de la saison, quel que soit leur statut final | Tableau de bord, statistiques |
| Partis | Statut « parti » avant l'examen final | idem |
| Diplômés | Statut « diplômé » | idem |
| Recalés | Statut « recalé » | idem |
| Absents | Statut « absent » à l'examen ; compté à part des recalés | idem |
| En cours | Inscrits − partis − diplômés − recalés − absents | Tableau de bord |
| Taux de réussite | Diplômés ÷ (diplômés + recalés) ; partis et absents exclus (cette règle est notée « à confirmer » dans la documentation) | idem |
| Catégorie bénéficiaire | Chaque personne comptée une seule fois, par priorité : migrant, handicap, femme en situation de précarité, autres | idem |
| Ventilation | Garçons / filles / total, par région, province, filière et catégorie, filtrable par saison, centre, filière | Statistiques (`MP6_statistiques.png`) |
| Dossiers à compléter | Diplômés sans diplôme, sessions sans numéro d'examen, départs sans motif | Tableau de bord |
| Effectifs du personnel | Par type d'agent et statut (`/api/employees/summary`) | Page Ressources humaines |
| Demandes de filière par statut | Nombre par statut et file d'attente du profil | Page Demandes |

**Non calculables aujourd'hui** : taux d'assiduité, insertion à six mois, taux d'occupation, capacités, montants de subvention, statistiques urbain / rural.

---

## 6. Sécurité

| Sujet | Constat | Preuve |
|---|---|---|
| Authentification | Connexion par e-mail et mot de passe ; session par cookies protégés (inaccessibles au navigateur côté script), jeton d'accès de 15 minutes, jeton de renouvellement de 7 jours stocké sous forme hachée, protection contre les requêtes forgées (jeton CSRF), origines autorisées restreintes | `backend/.../config/SecurityConfig.java`, `backend/.../auth/`, `docs/api.md` |
| Mots de passe | Haché (bcrypt). Politique : 12 à 72 caractères avec majuscule, minuscule, chiffre et caractère spécial ; mots prévisibles refusés ; changement imposé à la première connexion et après 6 mois ; verrouillage 15 minutes après 5 échecs ; message d'échec identique pour tous les cas | `backend/.../auth/PasswordPolicy.java`, `backend/src/main/resources/application.yml`, `PasswordPolicyTest.java`, `AuthApiIT.java` |
| Rôles | 3 profils (voir section 1). Restriction par profil côté serveur sur les écritures, puis filtre territorial appliqué à chaque lecture (un provincial ne voit que sa province, un régional que sa région) | `ScopeSql.java`, `@PreAuthorize` dans les contrôleurs |
| Journalisation | Journal d'audit (qui, quand, quoi, valeurs avant et après, adresse IP) pour : bénéficiaires, inscriptions, examens, diplômes, demandes de filière, agents, comptes. **Non journalisés** : centres, associations, filières, saisons, connexions réussies ou refusées. Les mots de passe et empreintes ne sont jamais écrits dans le journal (test dédié) | `backend/.../audit/`, `V6__security_audit.sql`, `UserApiIT.java` |
| Protection des données sensibles | Les numéros de pièce d'identité, téléphones, adresses, situation de handicap ou de migration sont stockés **en clair** dans la base et affichés en clair aux profils habilités. Aucun chiffrement ni masquage au niveau de la base ou de l'écran n'a été trouvé. Les pièces jointes sont stockées sur disque dans un volume dédié | `V3__beneficiaries.sql`, `backend/.../filiererequest/service/RequestFileStorage.java` |
| Documentation de l'API | Désactivable ; activée par défaut en profil de développement | `application-dev.yml`, `application-prod.yml` |
| Alerte d'outil | Pendant la capture, l'outil de développement de l'interface a signalé que la version de Next.js installée est concernée par une faille connue. Cette alerte n'a pas été vérifiée ; **À CONFIRMER** par l'équipe (mise à jour de dépendance à planifier) | sortie de l'outil, non reproduite dans le dépôt |

---

## 7. Captures d'écran

Prises le 29/12/2026 sur une instance **locale et jetable** (base vide dédiée, profil de développement avec données fictives du fichier
`backend/src/main/resources/db/seed-dev/V100__seed_dev.sql`, déclaré fictif dans son en-tête). Aucune base réelle ni production n'a été utilisée.
Les noms de personnes sont des noms génériques inventés ; les numéros d'identité, de type « BK100001 », sont fictifs. Le compte affiché
(« Administrateur », adresse de test en `.test`) a été créé pour la capture. L'image de la page de connexion fait partie de l'application.
Dossier : `captures_cef-manager/`. L'interface est affichée en arabe (langue par défaut).

| Fichier | MP | Ce que l'écran montre | Besoin auquel il répond |
|---|---|---|---|
| `GEN_connexion.png` | Commun | Écran de connexion | Accès sécurisé |
| `GEN_tableau-de-bord.png` | MP6 | Indicateurs de la saison, inscrits et diplômés par filière, par catégorie, dossiers à compléter, dernières inscriptions | Indicateurs MP6 |
| `GEN_mon-compte.png` | Commun | Profil et changement du mot de passe | Sécurité des comptes |
| `GEN_utilisateurs.png` | Commun | Liste des comptes et profils | Gestion des rôles |
| `GEN_saisons.png` | MP6 | Saisons de formation | Découpage temporel |
| `MP6_liste-beneficiaires.png` | MP6 | Liste filtrable des bénéficiaires | Inscription |
| `MP6_formulaire-beneficiaire.png` | MP6 | Formulaire de saisie d'un bénéficiaire | Inscription |
| `MP6_fiche-beneficiaire.png` | MP6 | Fiche : situation sociale, inscription, résultats d'examen, diplôme, historique | Inscription, certification |
| `MP6_bulletin-notes.png` | MP6 | Bulletin de notes imprimable | Certification |
| `MP6_catalogue-filieres.png` | MP6 | Catalogue des filières | Offre de formation |
| `MP6_fiche-filiere.png` | MP6 | Détail d'une filière (affichée dans le catalogue) | Offre de formation |
| `MP6_liste-demandes-filiere.png` | MP6 | Suivi des demandes d'ouverture de filière par statut | Suivi des statuts |
| `MP6_formulaire-demande-filiere.png` | MP6 | Formulaire d'une demande de filière | Saisie |
| `MP6_fiche-demande-filiere.png` | MP6 | Circuit en 4 étapes, 9 pièces attendues, historique (brouillon créé pour la capture) | Suivi des statuts |
| `MP6_statistiques.png` | MP6 | Tableau officiel région > province > filière > catégorie ; export Excel et PDF | Statistiques, exports |
| `MP6_liste-personnel.png` | MP6 | Liste du personnel des centres | Ressources humaines |
| `MP6_formulaire-personnel.png` | MP6 | Formulaire d'un agent | Ressources humaines |
| `MP6_fiche-personnel.png` | MP6 | Fiche d'un agent | Ressources humaines |
| `MP7_liste-centres.png` | MP7 | Liste des centres | Référentiel des sites |
| `MP7_formulaire-centre.png` | MP7 | Formulaire d'un centre (territoire, bâtiment, locaux, foncier, gestion) | Référentiel des sites |
| `MP7_fiche-centre.png` | MP7, MP8 | Fiche : surfaces, association partenaire et convention, filières | Référentiel, partenariat |
| `MP8_centre-associations-partenaires.png` | MP8 | Formulaire de modification d'un centre avec la section des associations partenaires | Conventions |

**Écrans non capturés** car non existants : toutes les fonctions de MP1 à MP5, la capacité et l'occupation (MP7), les montants et
subventions (MP8). Les captures de « fiche de signalement », « suivi des statuts d'un dossier social », etc. ne peuvent pas être produites.
Pas de capture non plus de : l'import SUIVI RH (nécessite l'accès à ce système externe), les fenêtres de saisie des examens après ouverture manuelle (visibles dans la fiche bénéficiaire),
les exports Excel et PDF eux-mêmes (seul l'écran de déclenchement est capturé).

---

## 8. Questions auxquelles le code ne répond pas

1. **Déploiement** : le système est-il en production aujourd'hui ? Depuis quand ? Sur quelle infrastructure et avec quelle sauvegarde (le dépôt décrit un déploiement sur un serveur, sans en prouver l'existence) ?
2. **Territoires couverts** : le découpage national est chargé (12 régions, 82 provinces), mais quelles directions provinciales utilisent réellement l'outil ?
3. **Nombre d'utilisateurs** : combien de comptes, par profil ? (le profil « responsable de centre » est prévu mais non activé).
4. **Volumes** : nombre de centres, de bénéficiaires et d'inscriptions par saison en réel ; les seules données du dépôt sont fictives.
5. **Responsable métier** : qui valide les règles (taux de réussite, ordre des catégories), qui administre les comptes ?
6. **Périmètre métier prévu** : les macro-processus MP1 à MP5 et MP8 sont-ils destinés à entrer dans cette plateforme, ou dans d'autres systèmes de l'Entraide Nationale ?
7. **Liaisons** : E-Formation, eWorld, ONCF, AMO, ANSS, COAPH : quels échanges de données sont attendus (fichier, interface, identifiant commun) ?
8. **Identifiant commun** : quel identifiant national doit relier un bénéficiaire, une association et un établissement entre les systèmes ?
9. **Données personnelles** : quel cadre juridique et quelle politique de conservation s'appliquent aux données de situation sociale, de handicap et de migration ?
10. **Insertion à six mois** : quel dispositif existe aujourd'hui pour la mesurer, hors de cette plateforme ?
