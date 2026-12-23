# The Fridge Door

*Le frigo n'oublie rien.* · *The fridge never forgets.*

<img src="docs/icon.png" alt="" width="96" align="right">

Un widget d'agenda Android, simple : **tes événements et tes tâches à venir, jour par jour**,
comme la page aimantée sur la porte du frigo.

Il remplace [Todo Agenda](https://github.com/andstatus/todoagenda) pour un usage précis :
quelques agendas (synchronisés par DAVx5, par exemple), des listes de tâches Tasks.org, Agendula ou Task Norris,
une liste qui défile. Le code est réécrit à neuf, bien plus petit ; seuls les réglages utiles sont
gardés.

## Ce qu'il affiche

| | |
|---|---|
| **Sources** | agendas du téléphone (anniversaires compris, s'ils sont dans un agenda) ; listes de tâches de Tasks.org, d'[Agendula](https://codeberg.org/jlmakiola/agendula) et de [Task Norris](https://github.com/auborddulit/task-norris) (en synchro intégrée ; s'il passe par Agendula, ses listes se choisissent dans Agendula) |
| **Liste** | dates en en-tête (« SATURDAY, FEBRUARY 6, 2027 », format libre), journées entières d'abord, puis par heure |
| **Éléments** | couleur de l'agenda par une barre ou par un symbole (un caractère choisi par agenda ou liste), titre, heure de début et de fin, lieu, « in 2 days », « Day 2/3 » sur plusieurs jours |
| **Tâches** | à leur échéance ; en retard : aujourd'hui ; sans date : tout en haut, au-dessus de la date du jour ; une tâche répétée d'Agendula à chacune de ses occurrences, à partir d'aujourd'hui ; les éléments de Task Norris n'ont pas de date : ils vont tout en haut |
| **Toucher** | un événement l'ouvre dans l'agenda, une tâche dans Tasks.org ou Agendula, un élément de Task Norris ouvre sa liste, une date ouvre ce jour dans l'agenda |
| **Mise à jour** | dès qu'un agenda change, toutes les N minutes, et juste après minuit |

## Réglages

L'appli suit le [kit graphisme commun](https://github.com/auborddulit/kit-graphisme-app) des apps
d'auborddulit : mêmes couleurs, même police pour le nom (Outfit), mêmes écrans. Chaque réglage
s'applique tout de suite. Les [maquettes validées](docs/maquettes) montrent chaque écran, en clair et en sombre.

**Réglages de l'appli** (roue ⚙ de l'accueil) : fréquence d'actualisation, commune à tous les widgets ;
thème (Système · Clair · Sombre) et couleur d'accent (Système ou un des 6 accents du kit) ;
langue de l'appli (Android 13 et plus) ; export et import des réglages ; « À propos ».

**Réglages d'un widget** (en le posant, depuis l'accueil, ou avec le crayon du launcher), avec un aperçu
en direct en haut : sources ; nombre de jours ; dates en en-tête (format, majuscules, trait, langue du
widget) ; heure de fin, lieu, délai, titres sur plusieurs lignes, événements terminés, « (end of list) » ;
apparence :

- **fond** opaque, semi-transparent ou transparent (la couleur des cartes du kit, pleine ou à 50 %) ;
  sur un fond, le texte prend les couleurs du kit et suit le mode clair ou sombre du téléphone ;
- **texte** clair ou sombre, sur fond transparent : ce qui se lit le mieux sur ton fond d'écran ;
- **couleur des dates** : Système (la couleur du fond d'écran), un des 6 accents, ou Perso ;
  l'événement en cours prend cette couleur en teinte douce ;
- couleur de l'agenda montrée par une barre (et sa largeur) ou par un symbole ; taille du texte.

Les couleurs des événements restent celles de leurs agendas. En bas, un seul bouton :
« Ajouter le widget » pour un nouveau widget, « Enregistrer » pour un widget déjà posé.

Les widgets posés avant le kit sont convertis une fois, sans changer d'un coup : fond opaque s'il
l'était à 90 % ou plus, semi-transparent de 40 à 89 %, transparent en dessous ; texte clair s'il était
clair ; les dates gardent leur couleur (en Perso, gris compris). La fréquence d'actualisation prend la
plus petite des widgets.

### Exporter et importer les réglages

⚙ › « Mes données » enregistre tous les réglages dans un fichier `.json` : ceux de l'appli et ceux de
chaque widget. L'import se fait au même endroit (on choisit quelle configuration va à quel widget) ou
en haut des réglages d'un widget. Il demande les autorisations qui manquent, et se défait avec « Annuler ».

Les agendas et les listes sont retrouvés par leur nom et leur compte ; ceux qui manquent sont signalés.
Le fichier contient ces noms et ces comptes, mais aucun événement ni aucune tâche. Il ne dépend ni du nom
ni de l'identifiant de l'appli.

### Symboles

Chaque agenda et chaque liste de tâches est marqué soit par une **barre** de sa couleur, soit par
un **symbole** dans sa couleur : un caractère de police (● ★ ♥ ✓ ☐ ✈ ♪…, une palette de 60, ou
n'importe quel caractère tapé), ● par défaut. Le symbole s'affiche toujours en version texte, jamais
en emoji couleur, et remplace l'emoji écrit en tête des titres de son agenda :
« 🎂 Mike (1980) » devient « ★ Mike (1980) ».

## Installer

1. Sur le téléphone, ouvrir **[Releases → latest](../../releases/tag/latest)** et toucher `TheFridgeDoor.apk`.
2. Appui long sur l'accueil › Widgets › The Fridge Door. Les réglages s'ouvrent : autoriser l'accès
   aux agendas (et à Tasks.org, Agendula ou Task Norris), puis
   « Ajouter le widget ».

Chaque push sur `main` lance les tests, compile l'APK (GitHub Actions), publie une version
numérotée (`vX.Y.N`, préfixe dans `gradle.properties`) et met à jour `latest`.

### Clé de signature

Secrets GitHub Actions : `KEYSTORE_BASE64` (le `.jks` en base64) et `KEYSTORE_PASSWORD`.
`KEY_ALIAS` est facultatif (sans lui, la première clé du fichier). Sans ces secrets, l'APK est
signé avec une clé de debug et rien n'est publié.

## Vie privée

Rien ne sort du téléphone : l'appli n'a pas accès à Internet (pas de permission `INTERNET`, vérifié
par un test). Elle lit tes agendas et tes tâches (Tasks.org, Agendula, Task Norris) sur le téléphone, pour les afficher.

## Organisation du code

```
app/src/main/java/fr/auborddulit/fridgedoor/
├─ format/    DatePattern : format libre des dates ; CharSymbols : symboles (testés)
├─ agenda/    AgendaBuilder : événements et tâches → lignes du widget ; Occurrences, TimeUntil, Titles (testés)
├─ data/      WidgetConfig et Look (réglages d'un widget, conversion des anciens, testés), ConfigStore, AppPrefs,
│             SettingsBackup (fichier de réglages : export et import, testé)
├─ sources/   CalendarSource (agendas d'Android), TasksOrgSource (Tasks.org), AgendulaSource (Agendula),
│             TaskNorrisSource (Task Norris)
├─ widget/    AgendaWidget, Renderer (mise en forme), WidgetColors (couleurs du kit), Scheduler (mises à jour), OpenActivity (relais)
├─ settings/  ConfigActivity (réglages d'un widget), AppSettingsActivity, ImportActivity, SettingsTransfer, AboutActivity,
│             ColorPickerDialog, SymbolPickerDialog
├─ ui/        Kit : les éléments du kit graphisme dessinés avec les vues d'Android (sans Material ni AppCompat)
├─ core/      Palette (accents du kit), Util
└─ MainActivity (accueil)
```

Le kit graphisme est un sous-module Git (`kit-graphisme-app/`, module `kit-base` : couleurs, textes
communs, police Outfit). Après un clonage : `git submodule update --init`. L'icône au trait est dans
`branding/arcticons/inspector_widget.svg`.

Les tests JVM (`app/src/test`) couvrent le format des dates, le rangement de l'agenda (journées
entières, plusieurs jours, fuseaux, tâches), les réglages, leur export et leur import, la conversion des
anciens réglages, les traductions, la typographie française et l'absence d'accès à Internet.

## Langues / Translations

The Fridge Door est en **anglais** (langue par défaut) et en **français**. L'appli suit la langue du
téléphone ou celle choisie dans ses réglages ; le widget a sa propre langue (réglage « Langue du
widget ») : par défaut l'anglais, même sur un téléphone en français.

### Translating The Fridge Door

All texts live in `app/src/main/res/values/strings.xml` (English, the reference) and
`app/src/main/res/values-<lang>/strings.xml` (one per translation). To add a language:

1. Copy `values/strings.xml` to `values-<lang>/strings.xml` and translate every text (not `app_name`).
2. Keep the placeholders (`%1$s`, `%1$d`, `%d`, `%%`) and escape apostrophes (`\'`).
3. Add the language to `app/src/main/res/xml/locales_config.xml`, and to the language choices in
   `settings/ConfigActivity.kt` and `settings/AppSettingsActivity.kt` (`languages`), and to `LANGUAGES` in `data/AppPrefs.kt`. Common texts
   (Settings, Theme, About…) come from the graphic kit (`kit-graphisme-app`).
4. Open a pull request: `TranslationsTest` checks that every text exists with the same placeholders.

## Licence

GPL-3.0, voir [LICENSE](LICENSE). Inspiré de Todo Agenda (Apache-2.0), sans en reprendre le code.

Bibliothèques : AndroidX Annotation (Apache-2.0), bibliothèque standard de Kotlin (Apache-2.0),
[kit graphisme](https://github.com/auborddulit/kit-graphisme-app) (MIT), police Outfit (OFL-1.1).
