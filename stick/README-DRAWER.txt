Shortcut Drawer 0.4.0 (NEMESIS package "gen5w-drawer", HMG-API mod "gen5w-drawer")
==================================================================================

A drawer you pull down from the top edge of the screen (or up from the
bottom edge), like the one on an Android phone, with up to 6 shortcuts:
NEMESIS packages, HMG-API mods, apps and the car's own screens.
It works over every screen, Android Auto and CarPlay included. The car's
rear camera, surround and parking views show over it, open or closed.
Do everything below parked, never while reversing.

The NEMESIS package is for legacy NEMESIS 1.16.8 to 1.17.2 only (tested on
1.16.9), and 0.4.0 is its last release: later versions are HMG-API mods
only. Do not install it on NEMESIS 1.17.3 or later, or alongside it: from
1.17.3, NEMESIS Manager has a shortcut drawer of its own (Settings >
Shortcut drawer), on by default. Use that one, or the HMG-API mod. If you
have the NEMESIS package, uninstall it when you update NEMESIS (see
Uninstall). Keep one drawer at a time: with the HMG-API mod on NEMESIS
1.17.3 or later, untick NEMESIS Manager > Settings > Shortcut drawer.

Use
- Swipe down from the top edge of the screen, in the pull area (by default
  the middle third of the edge). A short flick opens it too.
- With the HMG-API mod you can also hold the star button on the head unit
  to open the drawer (or close it). A short press still does what the
  car's star-key menu says. To use the steering wheel's star button
  instead, or none: HMG-API app > Mods > Shortcut Drawer > Settings, then
  Apply changes.
- Tap a shortcut to open it. Tap outside the drawer, or push it back, to
  close it. Nobody touching it for 8 seconds closes it too.
- The gear in the drawer's top right corner opens its settings:
  - Shortcuts: what can be added on the left, what is in the drawer (up to
    6) on the right. The arrows move one across or up and down; or hold a
    row and drag it. Tap Refresh, above the left list, after installing
    something new.
  - Pull Area: the top edge (pull down) or the bottom edge (pull up), and
    which part of it: the left, middle or right third, or all of it. A tap
    that lands on the pull area goes to the drawer, not to the screen
    underneath, so put it where your screens have nothing to tap.
  - Auto Close: 8 seconds (the default), 12, 20, or never.
  - Colors: Auto follows the car's day and night display, light by day and
    dark at night. Day or Night keeps it as it says.
- With HMG-API 2.0.0 or later, which comes without NEMESIS, NEMESIS is not
  looked for.
- Each thing is listed once. HMG-API also shows up as NEMESIS packages:
  those copies are left out, and a shortcut you had on one moves to
  HMG-API's own. Mods and packages with nothing to open (settings only, or
  ones that only change how something else works) are not listed.
- The car's own screens are listed after the rest, marked "Car screen":
  each screen of the car's apps that has a launcher icon, except popups,
  ones with no name, and Android's developer tools. Where several share a
  name, their second line says which. Try one parked before relying on it.
- A package that brings no picture of its own gets a colored circle with
  its first letter. The color comes from its name, so it is always the same.
- Save logs to USB (in the settings) writes a DRAWER/ folder to the stick
  that is plugged in. The logs list what is installed; nothing personal.

Install with HMG-API (1.1.0 or later)
1. Unzip gen5w-drawer-hmgapi-stick-<version>.zip onto the top level of a USB
   stick (HMGAPI/updates/ and README-DRAWER.txt at the root).
2. Plug it in, open the HMG-API app > Check USB updates, and tap Shortcut
   Drawer. HMG-API warns about a mod whose author is not on its trusted
   list; install mods only from authors you trust.
3. Go back to the main screen and tap Apply changes, then restart the head
   unit (turn the car off and on again). From then on the drawer is there,
   with a Shortcut Drawer tile in the app menu (its settings), "Open the
   shortcut drawer" in the star key's list of actions, and a held star
   button opening it.

Install with NEMESIS (1.16.8 to 1.17.2 only; 0.4.0 is the last)
1. Unzip gen5w-drawer-stick-0.4.0.zip onto the top level of a USB stick
   (NEMESIS.data, README-DRAWER.txt and packages/ at the root). Always the
   -stick zip: the plain gen5w-drawer-0.4.0.zip is the bare package for
   the NEMESIS Package Store and does nothing on a stick by itself.
2. With the car on and Android running, plug the stick in, confirm the
   install, and leave the stick in until it has finished.
3. The drawer works straight away; no restart is needed. Open its settings
   from NEMESIS Manager > My Packages > Shortcut Drawer > Launch, or from the
   gear in the drawer.
Install one of them, not both.

Update
HMG-API: put the new zip in HMGAPI/updates/ and install it the same way.
NEMESIS (up to 1.17.2): plug in the new version's stick and confirm. Your
shortcuts and settings are kept either way.

Uninstall
HMG-API: in the HMG-API app, tap Remove under Shortcut Drawer, confirm, then
Apply changes.
NEMESIS: NEMESIS Manager > My Packages > Shortcut Drawer > Uninstall. The
drawer and its settings are removed.

If the drawer does not appear
- Open its settings and look at Status. "Drawer is off": turn on "Drawer
  on". "could not be shown over other screens": save the logs (below) and
  report it. "crashed ... times": after 3 crashes within 10 minutes the
  drawer stays off until the head unit restarts; save the logs and report
  it.
- Tap Refresh (Shortcuts page, above the left list) if a package you just
  installed is not listed.
- A shortcut marked "Not found now" is no longer installed: take it out
  with its left arrow.
- Save logs to USB and share the DRAWER/ folder with the issue report.

If the drawer gets in the way (turning it off without the screen)
1. Put an empty file named DRAWER-OFF at the top level of a USB stick
   (DRAWER-OFF.txt works too, as Windows names a new text file).
2. Plug it in with the car on. Within about 5 seconds the drawer and its
   pull area are gone. They stay gone until the head unit restarts, even
   if you take the stick out.
3. Uninstall it (see Uninstall), or restart the head unit without the
   stick to have it back.

What it does not do
It writes nothing to /system and changes nothing in Android itself or the
car's apps. It runs only once Android has finished starting, as an ordinary
app, so it cannot stop the head unit from starting. A small script keeps it
running and starts it again at most 5 times per car start.

Source and issues: https://github.com/alexkozler/Gen5W-Drawer
