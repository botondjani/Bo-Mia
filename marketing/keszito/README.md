# A kampányvideók újragenerálása

1. `FramesTest.kt` → `app/src/test/java/app/tend/scratch/` (utána töröld), majd `FRAMES=<ez a mappa>/f ./gradlew testPlayDebugUnitTest --tests 'app.tend.scratch.FramesTest'`: képkockák a valódi appból.
2. `fredoka.ttf` és `nunito.ttf` ide az `app/src/main/res/font` mappából; `mkdir o st`.
3. `node r.js <1-8>` (néma videó), `python3 mus.py` (zene, mind a nyolc után), végül ffmpeg-gel összefűzni.

A szövegek és jelenetek a `v.html` `V` objektumában vannak, a zárókép a `cta` függvényben (megjelenéskor itt kell „Link a bióban” helyett a Google Play).
