# Gen5W-Drawer

A pull-down drawer for Gen5W head units (Android 4.4), like the one on an Android phone: swipe down from
the top edge of any screen (or up from the bottom edge, if you choose), Android Auto and CarPlay included,
and up to 6 shortcuts slide out. A shortcut opens a [NEMESIS](https://github.com/xwtk/hmg_nemesis) package, an
[HMG-API](https://github.com/Open-HMG/HMG-API) mod, an app, or one of the car's own screens.

![The drawer pulled down over the car's home screen, with three shortcuts: EQ Engine, NEMESIS Manager and HMG-API](docs/screenshots/drawer.png)

It comes as a NEMESIS package, for legacy NEMESIS only (1.16.8 or later, before 1.17), and as an HMG-API mod
(HMG-API 1.1.0 or later), from the same app.

> [!IMPORTANT]
> **On NEMESIS 1.17 or later, don't install the NEMESIS package.** From 1.17.3, NEMESIS Manager has a
> shortcut drawer of its own (Settings > Shortcut drawer), on by default: use that one, or this drawer's
> HMG-API mod. If you have the NEMESIS package, uninstall it when you update NEMESIS (NEMESIS Manager >
> My Packages > Shortcut Drawer > Uninstall). Keep one drawer at a time: with the HMG-API mod on NEMESIS
> 1.17.3 or later, untick NEMESIS Manager > Settings > Shortcut drawer.

> [!NOTE]
> **English** · The drawer and its settings are in English, Korean, French and Spanish. The first time the
> settings open, they ask which language to use, with the head unit's already marked; to change it later, tap
> the language button at the top right of the settings. This page is in English. The translations were made
> by an AI and have not been checked by native speakers: if something reads badly, [let us know](https://github.com/alexkozler/Gen5W-Drawer/issues).
>
> **한국어** · 서랍과 설정을 한국어로 사용할 수 있습니다. 설정을 처음 열면 사용할 언어를 묻고, 헤드유닛의 언어가 미리
> 선택되어 있습니다. 나중에 바꾸려면 설정 화면 오른쪽 위의 언어 버튼을 누르세요. 이 페이지는 영어로 되어 있습니다. 번역은
> AI가 했고 원어민이 확인하지 않았으니, 어색한 곳이 있으면 [알려 주세요](https://github.com/alexkozler/Gen5W-Drawer/issues).
>
> **Français** · Le tiroir et ses réglages sont disponibles en français. À la première ouverture des réglages,
> ils demandent quelle langue utiliser, celle de l'unité centrale étant déjà cochée ; pour la changer ensuite,
> touchez le bouton de langue en haut à droite des réglages. Cette page est en anglais. La traduction a été faite
> par une IA et n'a pas été vérifiée par un francophone : si un texte est maladroit, [dites-le-nous](https://github.com/alexkozler/Gen5W-Drawer/issues).
>
> **Español** · El cajón y sus ajustes están disponibles en español. La primera vez que se abren los ajustes,
> preguntan qué idioma usar, con el de la unidad principal ya marcado; para cambiarlo después, toque el botón de
> idioma arriba a la derecha de los ajustes. Esta página está en inglés. La traducción la hizo una IA y no la ha
> revisado un hablante nativo: si algún texto suena mal, [avísenos](https://github.com/alexkozler/Gen5W-Drawer/issues).

> [!WARNING]
> **Mostly written by AI. Use at your own risk.** The code and this README were mostly written by an AI
> assistant, directed by a person. It has been tested on a PC; check the release notes for what has been
> tested on a car. You are responsible for anything you install on your car. Do everything below parked.

## What it does

- **Pull it down** from the top edge of the screen, in the pull area: the middle third of the edge by
  default, or the left or right third, or the whole edge. Or choose the bottom edge, and pull it up
  (Settings > Pull Area). A short flick opens it too. Tap outside it, or push it back, to close it.
- **Or hold a button** (the HMG-API mod only): holding the star button on the head unit opens the
  drawer, or closes it when it is open. A short press of the star button still does what the car's
  star-key menu says, and that menu has "Open the shortcut drawer" too. To use the steering wheel's star
  button instead, or none: the HMG-API app > Mods > Shortcut Drawer > Settings, then Apply changes. If
  another mod takes the same hold, HMG-API gives it to one of them and says which; the drawer's Pull Area
  page says what is set now.
- **It closes by itself** once nobody has touched it for 8 seconds, so it does not sit over the map.
  Settings > Auto Close: 8 (the default), 12 or 20 seconds, or never.
- **Up to 6 shortcuts**, each an icon with its name below it (on up to two lines), as on the home screen.
  The gear in the drawer's corner opens the settings: what can be added on the left, what is in the
  drawer on the right. The arrows move a shortcut across and set the order, or hold a row and drag it.
- **Everything installed is listed, once**: NEMESIS packages (from NEMESIS itself, NEMESIS Manager first),
  the screens of HMG-API mods that are turned on, other apps you installed, and the car's own screens.
  HMG-API also lists itself and its mods as NEMESIS packages: those are left out while HMG-API's app is
  listed, and when NEMESIS and HMG-API list something by the same name, HMG-API's is kept. Of two that
  open the same screen, the first is kept (NEMESIS's, then HMG-API's, then apps, then the car's). A
  shortcut you had on a copy that is left out moves to the one kept.
- **The car's own screens**: every screen of the car's own apps that Android can open from a launcher
  icon (they differ between cars and software versions, so the drawer asks the car rather than keeping a
  list). Left out: popups and dialogs (a screen named as one), ones with no name or a program name for
  one, and Android's developer tools. Where several have the same name, the second line in the settings
  says which ("Car screen · UIClimate"). A screen opens the way Android opens an app; what it does when it
  opens (switch what is playing, say) is up to the car's app.
- **Only what can be opened**: a NEMESIS package with no app, launch script or instance service (one that
  only changes how something else works) is not listed, and neither is an HMG-API mod with settings only
  (its settings are in the HMG-API app's Mods tab; the HMG-API app itself can be a shortcut).
- **A stand-in icon** for a package that brings none: a colored circle with its first letter in white.
  The color comes from the name (an FNV-1a hash of its letters and digits, out of 14 colors), so the
  same name always gets the same color: "EQ Engine" is always an orange "E".
- **Day and night colors**: light by day and dark at night, following the car's display (Android's
  night mode). Settings > Colors: Auto (the default), Day or Night. The drawer lets a little of the
  screen behind it show through.
- **Looks like the car's own screens**: the settings fill the screen, with the pages on the left like the
  car's, tick boxes, radio lists and rounded buttons, in colors close to the car's Black and White themes.
  Its text is in the head unit's default font.
- **In English, Korean, French and Spanish.** The first time the settings open, they ask which language
  to use, with the head unit's marked (English when the head unit's is none of the four). The button at
  the top right of the settings, with the language's name on it, changes it later: Automatic follows the
  head unit's language. The translations were made by an AI and have not been checked by native speakers
  yet.

![The settings' Shortcuts page: what can be added on the left, what is in the drawer on the right, with arrows to move each one](docs/screenshots/settings-shortcuts.png)

### It keeps out of the rear camera's way

The drawer is an Android "system alert" window, over the app in front. It takes itself and its pull
area away whenever the rear camera may be showing: as soon as the car says it is reversing or a camera,
surround or parking view is on, or the camera's screen is in front. It comes back only once every one
of those has said it is over, and no sooner than 8 seconds after the camera was last seen. A camera
signal whose "over" never comes keeps the drawer away, with one exception: once the car has said "not
reversing" for a whole minute with no camera screen in front, a reverse signal or a camera window still
marked open is taken as over (a surround or parking view never is).

### The pull area takes the taps on it

The pull area is a strip 16 dp (24 pixels) deep along the top or bottom edge: a tap that lands on it goes
to the drawer, not to the screen underneath. Put it where the screens you use have nothing to tap
(Settings > Pull Area: the top or bottom edge, and its left, middle or right third or all of it). A bar
can show where it is.

![The settings' Pull Area page: the top or bottom edge, its left, middle or right third or all of it, and a picture of where the pull area is](docs/screenshots/settings-pull-area.png)

## Which one to install

| To install with | Use |
|---|---|
| NEMESIS 1.16.8 or later, before 1.17 | `gen5w-drawer-stick-<version>.zip` |
| NEMESIS 1.17 or later | not the NEMESIS package: from 1.17.3, NEMESIS Manager has its own drawer (Settings > Shortcut drawer) |
| HMG-API 1.1.0 or later | `gen5w-drawer-hmgapi-stick-<version>.zip` |

Install one of them, not both. Only the HMG-API mod can open the drawer with a held button. Each
release has:

| File | What it is |
|---|---|
| `gen5w-drawer-stick-<version>.zip` | a NEMESIS install stick, for NEMESIS before 1.17: unzip onto the top level of a USB stick |
| `gen5w-drawer-<version>.zip` | the bare NEMESIS package, for NEMESIS before 1.17 (for the NEMESIS Package Store; nothing by itself on a stick) |
| `gen5w-drawer-hmgapi-stick-<version>.zip` | an HMG-API stick (`HMGAPI/updates/` with the mod) |
| `gen5w-drawer-hmgapi-<version>.zip` | the HMG-API mod itself, signed with the author key |

## Install, update and uninstall

The steps are in [stick/README-DRAWER.txt](stick/README-DRAWER.txt), which is on every stick too. In short:

- **NEMESIS** (before 1.17): unzip the stick zip onto a USB stick, plug it in with the car on, confirm. It
  works at once; open the settings from NEMESIS Manager or the drawer's gear. Uninstall in NEMESIS Manager.
- **HMG-API**: put the stick's `HMGAPI/updates/` on a USB stick, then the HMG-API app > Check USB updates >
  Shortcut Drawer, Apply changes, and restart the head unit. Remove it in the HMG-API app. Its one
  setting there, which button opens the drawer, is under Mods > Shortcut Drawer.

Updates keep your shortcuts and settings.

## What it changes on the head unit

- It installs one app, `com.gen5w.drawer`, which asks for: drawing over other apps, seeing which app is
  in front (to keep out of the rear camera's way), and starting at boot.
- A small root script, the keeper, keeps the drawer running: it waits until Android has finished
  starting, starts the drawer, and starts it again if it stops (at most 5 times per car start). Its log
  is in RAM (`/dev/gen5w-drawer`) and is gone at the next car start.
- The NEMESIS package keeps your settings in `/data/gen5w-drawer`, so they outlive an update, and deletes
  that folder when it is uninstalled. The HMG-API mod keeps them in the app's own data.
- The HMG-API mod asks HMG-API, in its `mod.json`, for a menu tile, a star key action and the hold of a
  star button; HMG-API sends the last two to the app as broadcasts, so nothing is started over the screen
  in front. It brings no hooks of its own: nothing of the drawer runs inside the car's own apps.
- To list NEMESIS packages and open them the way NEMESIS Manager does, it uses NEMESIS's own command
  (`nemesis pkg-list`, `nemesis pkg-launch`), and NEMESIS's root access to read package folders that
  older NEMESIS versions made root-only. On such a unit the installer opens `/data/nemesis/apps` from
  0700 to 0711 for 40 seconds, so Android can read the app's file, then puts it back.

### It cannot stop the head unit from starting

- **Nothing is written to `/system`**, nothing is mounted or remounted, and no code is added to the car's
  apps or to Android's own processes. The build checks this: its tests fail if a script, the app's code
  or `mod.json` names a `/system` path other than the shell and NEMESIS's command, or mounts anything.
- **Nothing runs before Android has started.** The drawer is an ordinary app, and the keeper waits for
  Android to finish starting before it does anything. A broken drawer is a broken app, not a head unit
  that does not start.
- **A drawer that keeps crashing turns itself off.** After 3 crashes within 10 minutes in the same car
  start, the drawer stays off until the head unit restarts, and its settings say so under Status. The
  keeper gives up after 5 restarts too.
- **An off switch that needs no screen.** If the drawer ever gets in the way of the screen, put an empty
  file named `DRAWER-OFF` (or `DRAWER-OFF.txt`) at the top level of a USB stick and plug it in. Within about 5
  seconds the drawer and its pull area are gone, and they stay gone until the head unit restarts, even if
  the stick is taken out or something starts the drawer again. Then uninstall it in NEMESIS Manager or
  the HMG-API app.

## Reporting a problem

Open the drawer's settings, look at Status, then **Save logs to USB**: it writes a `DRAWER/` folder to the
stick with the drawer's log, the keeper's log, what it found installed (and what each NEMESIS package
opens), the car's own apps that have a launcher icon (and why any of them is not offered), its settings and, if it crashed, where. Nothing
personal is in it.
Attach it to an [issue](https://github.com/alexkozler/Gen5W-Drawer/issues).

## Building from source

The build runs on Linux, on Windows with WSL, or in Docker:

```
docker build -t drawer-build tools/build-env
docker run --rm -v "<repo>:/src" -w /src drawer-build sh build.sh
```

It needs, in `devtools/` (not in git; `DRW_TOOLS` can point elsewhere):

| File | From |
|---|---|
| `aapt2/aapt2` | `com.android.tools.build:aapt2:8.13.2-14304508:linux` (Google's Maven repository), unzipped |
| `r8-8.13.25.jar` | `com.android.tools:r8:8.13.25` (Google's Maven repository) |
| `apksig-8.13.2.jar` | `com.android.tools.build:apksig:8.13.2` (Google's Maven repository) |
| `android-4.1.1.4.jar` | `com.google.android:android:4.1.1.4` (Maven Central) |

and `car-files/framework-res.apk`, copied from your own head unit (`/system/framework/framework-res.apk`).
It is the car maker's file: it is never committed or published.

It also needs `car-files/camera-signals.txt`: the car's own names for the signals the rear-camera check
listens for, one `NAME=value` line for each name listed in `tools/carsignals/make_signals.py`. They are
not published. Without the file the build stops, since a drawer that could not see the camera would not
be safe, and it stops too if one of the names turns up in a file that goes into git.

The build checks the version is the same everywhere, runs the tests (the Java parts on the PC, the
install scripts under dash, bash and mksh against a simulated head unit, the descriptor and the texts),
builds and signs the app, and writes the four zips with fixed dates and order: the same source gives the
same app and NEMESIS zips, byte for byte. The HMG-API zips differ in their signature file only (an ECDSA
signature is different each time it is made; each one verifies).

**Keys.** `keys/drawer.keystore` signs the app and `keys/hmgapi-author.key` signs the HMG-API mod; HMG-API
only accepts an update signed with the same author key. Neither is ever committed: back them up. The
first build makes them with `DRW_NEW_KEY=1`; without that, a missing key stops the build.

## License and credits

No license has been chosen for this project yet.

Shortcut Drawer relies on [NEMESIS](https://github.com/xwtk/hmg_nemesis) by xwtk and works with
[HMG-API](https://github.com/Open-HMG/HMG-API); its mod signer is written from HMG-API's documented
format, with none of HMG-API's code. Learnings from [EQ Engine](https://github.com/alexkozler/Gen5W-EQ-Engine)
shaped how it is built.
