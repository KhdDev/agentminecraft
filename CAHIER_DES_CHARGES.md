# Cahier des charges — Mod Minecraft "Claude Companion"

> Mod Minecraft 1.20.1 (Fabric / Kotlin) intégrant Claude comme compagnon IA visible, capable de conseiller le joueur dans le chat et d'agir physiquement dans le monde via une équipe de workers qu'il commande.

---

## 1. Vision

**Concept :** Une survie Minecraft assistée par IA où Claude est un compagnon PNJ visible qui suit le joueur, dialogue avec lui dans le chat, et exécute (ou délègue) des actions concrètes : minage, construction, combat, gestion de base.

**Public visé :** Usage personnel pour le moment (un seul utilisateur final, donc gestion API simple et code optimisé pour un workflow solo). Évolution possible vers du multijoueur à long terme.

**Ambition :** Mod complet, modulaire, configurable entièrement in-game, compatible avec les mods populaires (JEI, Create, etc.).

---

## 2. Stack technique

| Élément | Choix | Raison |
|---|---|---|
| Version Minecraft | **1.20.1** | Le plus moddé actuellement |
| Modloader | **Fabric** | Léger, itération rapide, écosystème moderne |
| Langage | **Kotlin** | Coroutines (async API), null-safety, code concis |
| Build system | **Gradle (Kotlin DSL)** | Standard Fabric |
| IA backend | **API Anthropic (Claude)** | Routing multi-modèles : Opus 4.7 (décisions complexes), Sonnet 4.6 (quotidien), Haiku 4.5 (actions rapides) |
| Versionning | **Git + GitHub** (repo privé sous `lzkkk`) | Historique propre, branches feature |
| Tests | **Mix manuel + unitaire** | Logique API/mémoire en unit tests, gameplay en tests in-game |
| Workflow dev | **IntelliJ IDEA + tests in-game** | Itération rapide, feedback immédiat |

---

## 3. Le compagnon Claude

### 3.1 Apparence
- Entité **humanoïde 3D custom** (modèle + texture propres au mod)
- Animations : idle, marche, course, minage, attaque, sit/sleep
- Nom personnalisable in-game (par défaut "Claude")

### 3.2 Hiérarchie
- **1 compagnon Claude principal** (le "chef") — le seul qui parle au joueur et prend les décisions stratégiques
- **N workers** invocables/dispensables — entités plus simples qui exécutent les ordres de Claude (mineurs, bûcherons, gardes, etc.)
- Claude **commande** les workers via le système de tools (il leur assigne des tâches)

### 3.3 Configurable in-game
Tous ces paramètres sont accessibles via la GUI de config :
- **Mortalité** : invincible / mortel respawn auto / mortel définitif
- **Besoins** : aucun / faim simple / faim + fatigue / inventaire propre complet
- **Comportement par défaut** : suivre le joueur / rester en place (garde) / libre (autonome)
- **Nombre max de workers** simultanés
- **Distance max d'éloignement** du joueur

---

## 4. Capacités

### 4.1 Récolte
- Minage (pierre, minerais — détection auto du minerai le plus utile selon profondeur/biome)
- Bûcheronnage (avec replantation auto optionnelle)
- Farming (blé, légumes, betteraves, etc. — gestion du cycle plant/récolte)
- Pêche
- Chasse (animaux pour ressources : cuir, viande, plumes…)

### 4.2 Construction
- Placement de blocs simples (sur ordre)
- Structures prédéfinies (abris d'urgence, fermes types, tour, escalier minier)
- Construction par description en langage naturel ("fais-moi une tour de 5 blocs en pierre")
- Copie de structures existantes (sélection zone → reproduction ailleurs)

### 4.3 Combat
- **Défensif** : protège le joueur si menacé
- **Auto-défense** : attaque les mobs hostiles dans un rayon configurable
- **Offensif sur ordre** : "attaque ce zombie"
- **Stratégique** : Claude coordonne les workers en combat (formation, focus fire)

### 4.4 Inventaire & logistique
- Transfert items joueur ↔ Claude ↔ workers
- Stockage automatique dans coffres (avec catégorisation)
- Tri des coffres existants
- Craft automatique d'objets demandés (Claude calcule les ressources nécessaires et les rassemble)

### 4.5 Capacités avancées
- Exploration/cartographie (Claude marque les lieux d'intérêt : grottes, villages, structures)
- Cuisson/fonte (gestion des fours)
- Enchantement / brassage de potions
- Élevage d'animaux (reproduction, parc auto)
- Redstone basique (portes auto, fermes simples)

---

## 5. Modes d'autonomie

3 modes sélectionnables in-game à tout moment :

1. **Sur demande** : Claude ne fait QUE ce qu'on lui demande explicitement
2. **Initiative intelligente** : Claude propose et peut décider d'actions évidentes (genre construire un abri s'il fait nuit et qu'on n'en a pas)
3. **Auto-pilot** : tu donnes une mission longue ("farm du fer pendant 10 min", "construis-moi une base ici") et Claude gère seul jusqu'à la fin

Le passage entre modes se fait via :
- La GUI de config
- Un raccourci clavier dédié
- Une commande dans le chat ("Claude passe en auto-pilot")

---

## 6. Communication

### 6.1 Joueur → Claude
3 méthodes activables/désactivables in-game :

1. **Chat Minecraft classique** avec préfixe (ex: `@claude on cherche du fer`)
2. **Chat custom** ouvert via touche dédiée (style fenêtre Discord superposée)
3. **Commande vocale** : touche maintenue → enregistre → speech-to-text → envoyé à Claude

### 6.2 Claude → Joueur
- **Texte uniquement dans le chat Minecraft** (préfixé d'un tag coloré genre `[Claude]` en doré)
- Pas de TTS / pas de bulles 3D (gardé simple pour la lisibilité)

---

## 7. Interface utilisateur

### 7.1 Style général
**Inspiration Oraxen** : items custom avec textures HD, menus accessibles via clic-droit sur item, look "premium". On va construire la GUI dans cet esprit (CustomModelData, textures cohérentes, animations propres).

### 7.2 GUI principale de config
Menu à onglets, accessible via item custom "Console Claude" ou commande `/claude config` :
- **Onglet Général** : nom du compagnon, mode d'autonomie, langue
- **Onglet Mortalité/Besoins** : tous les toggles santé/faim/inventaire
- **Onglet Comportement** : mode par défaut, distance max, agressivité
- **Onglet Workers** : nombre max, types autorisés, comportement
- **Onglet Communication** : activer chat MC / chat custom / vocal
- **Onglet API** : clé API, modèles utilisés, budget mensuel
- **Onglet Mémoire** : niveau de mémoire, effacer mémoire, exporter
- **Onglet Stats** : tokens consommés, coût, actions effectuées

### 7.3 HUD in-game (complet)
- État de Claude (idle / working / combat / sleeping)
- Tâche en cours et progression
- Santé / faim / endurance de Claude
- Mini-carte avec position de Claude + workers
- Compteur de tokens du jour
- Liste des workers actifs avec leur tâche

### 7.4 API & coûts
- **GUI in-game pour saisir la clé API** (pas de fichier config à éditer)
- **Routing automatique multi-modèles** :
  - Haiku 4.5 → actions rapides simples (pathfinding, micro-décisions)
  - Sonnet 4.6 → dialogue quotidien, décisions standards
  - Opus 4.7 → planification stratégique, construction complexe, combat coordonné
- **Compteur de tokens et coût** visible en HUD
- **Budget mensuel configurable** : si dépassé, mode dégradé (Haiku only) ou pause
- **Mode économique** activable : force Haiku partout

---

## 8. Mémoire de Claude

3 niveaux de mémoire, tous configurables in-game (activer/désactiver/effacer) :

### 8.1 Mémoire courte (toujours active)
- Contexte de la session en cours
- ~50 derniers messages/actions
- Reset au quit du monde

### 8.2 Mémoire longue
- **Stockée par monde** (chaque save Minecraft a sa propre mémoire)
- Persiste entre les sessions
- Contient : faits importants sur le joueur, événements marquants, décisions stratégiques
- Format : embeddings + résumés textuels (vector DB locale type SQLite + extension vectorielle, ou simple JSON résumé pour le MVP)

### 8.3 Mémoire structurée
Données objectives stockées en JSON/SQLite :
- Lieux importants (base principale, mines, fermes)
- Inventaires connus (contenu des coffres)
- Projets en cours ("on construit un château au point X")
- Préférences du joueur apprises

### 8.4 Adaptation
Sur la durée, Claude s'adapte au style de jeu du joueur (combatif/explorateur/builder) via les résumés de mémoire longue.

---

## 9. Compatibilité

- **Mods supportés** : JEI/REI (recettes), Create (Fabric), Iris/Sodium (perfs), AppleSkin (HUD compat)
- **API publique du mod** : un système d'extension permettant à d'autres mods de définir leurs propres "tools" pour Claude (genre Create pourrait ajouter "construis un mécanisme")
- **Fallback gracieux** : si un mod attendu est absent, Claude le détecte et n'utilise pas les tools correspondants

---

## 10. Architecture technique haut niveau

```
┌─────────────────────────────────────────────────────┐
│                  CLIENT MINECRAFT                    │
├─────────────────────────────────────────────────────┤
│                                                      │
│  ┌─────────────────────────────────────────────┐    │
│  │  MOD CLAUDE COMPANION (Fabric / Kotlin)     │    │
│  ├─────────────────────────────────────────────┤    │
│  │                                              │    │
│  │  ┌──────────────┐    ┌──────────────────┐  │    │
│  │  │  Entity Layer │   │  Communication   │  │    │
│  │  │  - Claude NPC │   │  - Chat MC       │  │    │
│  │  │  - Workers    │   │  - Custom UI     │  │    │
│  │  │  - Pathfinder │   │  - Voice (STT)   │  │    │
│  │  └──────────────┘    └──────────────────┘  │    │
│  │         │                    │              │    │
│  │  ┌──────┴────────────────────┴──────────┐  │    │
│  │  │      Core Engine (Kotlin coroutines) │  │    │
│  │  │  - Context Builder                   │  │    │
│  │  │  - Tool Registry                     │  │    │
│  │  │  - Decision Loop                     │  │    │
│  │  │  - Action Executor                   │  │    │
│  │  └────────┬─────────────────────────────┘  │    │
│  │           │                                  │    │
│  │  ┌────────┴────┐  ┌─────────────────────┐  │    │
│  │  │  Memory     │  │   GUI System         │  │    │
│  │  │  - Short    │  │   - Config menus     │  │    │
│  │  │  - Long     │  │   - HUD              │  │    │
│  │  │  - Struct   │  │   - Item-based UX    │  │    │
│  │  └─────────────┘  └─────────────────────┘  │    │
│  │                                              │    │
│  └──────────────────┬───────────────────────────┘    │
│                     │                                 │
└─────────────────────┼─────────────────────────────────┘
                      │
                      │ HTTPS (async)
                      ▼
            ┌─────────────────────┐
            │   API Anthropic     │
            │  Opus / Sonnet /    │
            │       Haiku         │
            └─────────────────────┘
```

### Modules clés

- **EntityLayer** : entités Minecraft custom (Claude NPC + workers), pathfinding, animations, model 3D
- **CommunicationLayer** : gère les 3 modes d'input (chat MC, chat custom, vocal)
- **CoreEngine** :
  - *ContextBuilder* : assemble le contexte envoyé à Claude (état joueur, monde proche, inventaires, mémoire pertinente)
  - *ToolRegistry* : catalogue des actions disponibles (mine_block, place_block, attack, follow…)
  - *DecisionLoop* : boucle async qui appelle Claude au bon moment et parse les tool_use
  - *ActionExecutor* : transforme les tool_use Claude en actions concrètes dans le jeu
- **MemorySystem** : SQLite local par monde, 3 couches (courte/longue/structurée)
- **GUISystem** : menus de config, HUD overlay, items custom

---

## 11. Roadmap par phases

### 🟢 Phase 1 — MVP (priorité absolue)
**Objectif : un mod jouable où Claude suit et parle.**

1. Setup projet Fabric/Kotlin 1.20.1
2. Entité "Claude" basique (sans modèle custom, juste un Villager skinné ou similaire temporaire)
3. Comportement de suivi (pathfinding follow player)
4. Hook du chat Minecraft + détection `@claude`
5. Intégration API Anthropic (appel + parsing réponse)
6. GUI minimale pour saisir la clé API
7. Première action concrète : **chop_tree** (couper un arbre proche)
8. Tests in-game complets

**Sortie de Phase 1** : tu peux taper "@claude coupe cet arbre" et Claude le fait + répond dans le chat.

### 🟡 Phase 2 — Récolte & inventaire
- Actions : mine_block, farm, fish, hunt
- Inventaire propre du compagnon
- Transferts d'inventaire joueur ↔ Claude
- Mémoire courte (contexte de session)

### 🟠 Phase 3 — GUI complète style Oraxen
- Item custom "Console Claude" avec texture HD
- GUI à onglets complète
- Configuration de TOUS les paramètres (mortalité, besoins, comportement)
- HUD complet

### 🔴 Phase 4 — Workers & autonomie avancée
- Système de workers (invocation, commandement)
- Mode auto-pilot
- Initiative intelligente

### 🟣 Phase 5 — Construction & combat avancés
- Structures prédéfinies
- Construction par description (Claude génère un plan, le pose)
- Copie de structures
- Combat coordonné

### ⚫ Phase 6 — Polish
- Modèle 3D custom + animations
- Mémoire longue + adaptation
- Chat custom (fenêtre dédiée)
- Commande vocale (STT)
- Mini-carte
- Optimisation perfs

### 💎 Phase 7 — Avancé
- Enchantement / brewing automatique
- Redstone basique
- Compatibilité Create / autres mods majeurs
- API publique pour extensions

---

## 12. Approche de développement

- **Qualité > vitesse** : on prend le temps de bien faire chaque module avant de passer au suivant.
- **Modulaire** : chaque feature dans son propre package, faiblement couplé.
- **Documenté** : KDoc sur les fonctions publiques, README à jour.
- **Workflow** :
  1. On discute d'un module en chat
  2. Implémentation dans IntelliJ
  3. Tests en jeu
  4. Feedback → itération
  5. Commit + passage au module suivant

---

## 13. Contraintes & risques connus

| Risque | Mitigation |
|---|---|
| Latence API (1-3s par requête) | Appels 100% asynchrones via coroutines Kotlin, jamais sur le main thread |
| Coût API qui explose | Routing multi-modèles + budget mensuel + mode éco |
| Pathfinding complexe | Réutiliser au max le pathfinder Minecraft natif, étendre si besoin |
| Compatibilité mods | Détection runtime des mods, fallback gracieux |
| Contexte trop gros envoyé à Claude | ContextBuilder intelligent : ne pas tout envoyer, filtrer par pertinence |
| Tool calls mal exécutés (Claude hallucine une action) | Validation stricte côté mod avant exécution |
| Sauvegarde mémoire qui corrompt le monde | Backups auto + écritures atomiques en SQLite |

---

## 14. Prochaines étapes immédiates

1. ✅ Cahier des charges validé (ce document)
2. ⏭️ Création du repo GitHub privé (`khddev/claude-companion` ou similaire)
3. ⏭️ Bootstrap projet Fabric 1.20.1 + Kotlin
4. ⏭️ Setup environnement dev (IntelliJ IDEA recommandé, configuration Fabric)
5. ⏭️ Phase 1 : entité de suivi + hook chat + premier appel API
6. ⏭️ Premier test en jeu

---

*Document version 1.0 — khddev*
