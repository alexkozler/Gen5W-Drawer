Shortcut Drawer 0.1.0 (NEMESIS package "gen5w-drawer", HMG-API mod "gen5w-drawer")
==================================================================================

A drawer you pull down from the top edge of the screen, like the one on an
Android phone, with up to 6 shortcuts: NEMESIS packages, HMG-API mods and apps.
It works over every screen, Android Auto and CarPlay included. The drawer
and its pull area are taken away whenever the rear camera may be showing.
Do everything below parked, never while reversing.

Use
- Swipe down from the top edge of the screen, in the pull area (by default
  the middle third of the edge). A short flick down opens it too.
- Tap a shortcut to open it. Tap outside the drawer, or swipe it back up, to
  close it.
- The gear in the drawer's top right corner opens its settings: tick up to 6
  shortcuts, set their order with the arrows, and choose where along the top
  edge the pull area is (left, middle, right or the whole edge) and how tall
  it is. A tap that lands on the pull area itself goes to the drawer, not to
  the screen underneath, so it is kept thin.
- Colours (in the settings): Auto follows the car's day and night display,
  light by day and dark at night. Day or Night keeps it as it says.
- A package that brings no picture of its own gets a coloured circle with
  its first letter. The colour comes from its name, so it is always the same.
- Save logs to USB (in the settings) writes a DRAWER/ folder to the stick
  that is plugged in. The logs list what is installed; nothing personal.

Install with NEMESIS (1.16.8 or later)
1. Unzip gen5w-drawer-stick-<version>.zip onto the top level of a USB stick
   (NEMESIS.data, README-DRAWER.txt and packages/ at the root). Always the
   -stick zip: the plain gen5w-drawer-<version>.zip is the bare package for
   the NEMESIS Package Store and does nothing on a stick by itself.
2. With the car on and Android running, plug the stick in, confirm the
   install, and leave the stick in until it has finished.
3. The drawer works straight away; no restart is needed. Open its settings
   from NEMESIS Manager > My Packages > Shortcut Drawer > Launch, or from the
   gear in the drawer.

Install with HMG-API (1.1.0 or later)
1. Unzip gen5w-drawer-hmgapi-stick-<version>.zip onto the top level of a USB
   stick (HMGAPI/updates/ and README-DRAWER.txt at the root).
2. Plug it in, open the HMG-API app > Check USB updates, and tap Shortcut
   Drawer. HMG-API warns about a mod whose author is not on its trusted
   list; install mods only from authors you trust.
3. Go back to the main screen and tap Apply changes, then restart the head
   unit (turn the car off and on again). From then on the drawer is there,
   with a Shortcut Drawer tile in the app menu (its settings) and "Open the
   shortcut drawer" in the star key's list of actions.
Use one or the other, not both: with HMG-API, install the HMG-API mod.

Update
NEMESIS: plug in the new version's stick and confirm. HMG-API: put the new
zip in HMGAPI/updates/ and install it the same way. Your shortcuts and
settings are kept either way.

Uninstall
NEMESIS: NEMESIS Manager > My Packages > Shortcut Drawer > Uninstall. The
drawer and its settings are removed.
HMG-API: in the HMG-API app, tap Remove under Shortcut Drawer, confirm, then
Apply changes.

If the drawer does not appear
- Open its settings and look at Status. "Drawer is off": turn on "Drawer
  on". "could not be shown over other screens": save the logs (below) and
  report it. "crashed ... times": after 3 crashes within 10 minutes the
  drawer stays off until the head unit restarts; save the logs and report
  it.
- Tap Refresh if a package you just installed is not listed.
- A shortcut marked "Not found now" is no longer installed: untick it.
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
