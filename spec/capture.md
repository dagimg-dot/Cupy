# Noticing a copy

Since Android 10 an app may read the clipboard only while its window has the focus, and isn't told when it changes. So Cupy has to notice a copy by other signs, and then take the focus for a moment.

## Signs of a copy

One accessibility service hears three kinds of events. Any of these means "look now":

| Event | Sign |
|---|---|
| A window of the system's own | Android 13 and later show a small preview after every copy. It works in every language, so it is the main sign. Android 17 doesn't name it, but it says at most what was copied, and the shade says much more. |
| A tap | The thing tapped says Copy or Cut, in one of the languages listed |
| Any tap within ten seconds of a copy, but not on a text field | While the preview is still up, another copy opens no new window |
| A message | "Copied to clipboard" and the like, but never one about pasting |

A wrong sign costs one look and saves nothing twice, so signs may be generous.

## Looking

1. Put up a window of one pixel that takes the focus and leaves the keyboard alone.
2. When it has the focus, read the clip and take the window away. After 400 ms it goes in any case.
3. Skip the clip if its time stamp is the one read last, or if Cupy put it there. While saving is off, only the time stamp is noted, so what was copied then isn't kept when saving is on again.

The last time stamp is kept across restarts. Otherwise a clip that was deleted would come back with the next look.

The panel and the app also look when they get the focus. That catches a copy no sign was seen for.

## What is taken

The first item of the clip. An image is copied byte for byte into Cupy's own folder, under the hash of its content, so the same one twice is one file. More than 20 MB is left alone. Anything else is taken as text. Blank text is left alone, and so is text of more than 500,000 letters: Android's database can't give back a row that large.

Nothing about a clip is ever written to the log.

## The windows

The service draws the handle and the panel itself. Such windows also show over a locked phone, so both go when the screen turns off and come back when the phone is unlocked.

Without accessibility they are ordinary windows over other apps, of the application and not of the service. The panel's gets the focus like the other, so it reads the clipboard when it opens. It can't tell which app a clip came from.
