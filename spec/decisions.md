# Decisions

Each one says what was chosen, what it was chosen over, and why. Any of them can be changed.

**D1. Slat's scope, on the phone only.** No desktop app, no syncing. What comes from doto is the way of working and the look.

**D2. Kotlin only.** doto has a core in Zig because two apps share it. Here there is one app, and what it decides about clips is about a hundred lines.

**D3. One service and one permission.** Slat had a service in the foreground for the panel, an accessibility service for noticing copies, a notification to keep the first alive and a receiver to start it again. Android already keeps an accessibility service running, starts it with the phone and lets it draw over apps. So the first service, "Display over other apps", the notification and the receiver are gone, and setting up is one switch.

**D4. Hidden while locked.** The price of D3: windows of an accessibility service show over the lock screen, where Slat's didn't.

**D5. The history is in memory, and SQLite keeps it.** There are 500 clips at most. In memory the rules are plain code that runs in a test without a phone, search needs no query, and the panel opens with its list ready. SQLite is Android's own; Room would bring a compiler and a library for one table.

**D6. Limits on letters and bytes as well as clips.** 500 clips say nothing about memory or storage when one can be a whole book or a 20 MB photo.

**D7. Images as they were copied.** Slat made them smaller and wrote them again as PNG. That loses quality, turns a small JPEG into a large PNG and keeps the same image twice.

**D8. Undo instead of "Are you sure?".** Deleting and clearing are done at once and can be undone while the message shows. An image's file goes when the message does.

**D9. A clip is read once.** Slat read the clipboard again each time the panel opened, so a clip that was just deleted came back.

**D10. The panel follows the finger.** Slat asked to swipe and then hold for a quarter of a second. Following says at once that it works, and can be taken back.

**D11. No Material.** The controls are doto's, over Compose's foundation. It makes the app smaller, and the two look like they belong together.

**D12. Sensitive clips are kept, masked.** As in Slat. They are in Cupy's private storage like the rest, not encrypted: whoever can read that storage can read everything else on the phone too.

**D13. Cards in columns.** At first a clip was plain words on the page, as a todo is in doto. But clips aren't alike: where one ended was hard to see, and an address looked like a code. In cards of their own height, twice as many fit and each kind can look like what it is. What a text is gets guessed from the text alone; a wrong guess only changes how it looks.

**D14. The handle has colors of its own, the panel has the theme's.** The handle is over other apps, whose colors no theme knows, so it may need one that stands out. The panel is a page of Cupy, with 34 themes to choose from; a second color for it could make its words unreadable.

**D15. The splash is the app's own.** Android's shows an icon in a circle and nothing else, so it has no room for the name. It only shows the color ours starts with, the page of the chosen theme, so that nothing flashes on the way in. The logo keeps its colors in every theme.

**D16. A second permission, for the edge without accessibility.** D3 did without "Display over other apps". But banks' apps refuse to run beside accessibility, and turning it off took the handle away too. So there is one more permission, asked for only when it is needed. A window over other apps also keeps Cupy running, so it still needs no notification. Android may end it anyway, and then starts it again; after the phone restarts, the handle is back once Cupy is opened.

**D17. Saving an edited clip copies it too.** A clip is edited to be pasted, so the button does both and says so. A sensitive text can't be edited: a keyboard may learn the words that are typed or changed in it. A very long one can't either, as the phone lays out all of it again for every letter.
