# Preizkus klica na dve tablici

Samo za izolirane preizkuse v zaupanja vrednem lokalnem okolju. Posebna namestitev ne sme v distribucijo. Ne uporablja pravega imenika, prepisov ali FCM. Za vsako napravo je potreben ločen sintetični profil v paketu org.novarehab.duallab. Vnaprej preveri, da ta paket in preusmeritev na vratih 39586 še ne obstajata.

1. V čistem delovnem imeniku iz korena projekta zaženi `python tests/video-calls/lab/build.py` in `gradlew.bat -p build/lab88 :app:assembleDebug`. Pred namestitvijo preveri ID ločenega paketa. Namestitev samo za preizkus na SM-T575, SM-X306B in VOG-L29.
2. Zaženi `node tests/video-calls/lab/server.mjs`. Posluša le na 127.0.0.1 in preneha sprejemati zahteve po 30 minutah. Za vsako preverjeno napravo nastavi `adb -s SERIAL reverse tcp:39586 tcp:39586`. USB prenaša signalizacijo. Za neposredni WebRTC naj bodo vse tri naprave v istem lokalnem omrežju.
3. Na vsaki zaženi `adb -s SERIAL shell am start -n org.novarehab.duallab/com.rehab2.LabActivity`. Dovoli kamero in mikrofon za test. Zavrni uvoz podatkov. Preveri tri dogodke READY. Test uporablja ločen strežnik s preslikavo lokalnega stika, začasnimi poverilnicami v pomnilniku in simuliranimi potisnimi obvestili.
4. Iz testne aplikacije na telefonu pokliči osebo. Počakaj na obe okni. Sprejmi na eni tablici in preveri zaprtje drugega okna. Preveri oznake s `adb -s SERIAL logcat -d -s DualCheck:I`. MEDIA_OK zahteva prejete zvočne podatke in dekodirane slike. DURAK_COMPLETE zahteva zaključeno igro, LESSON_COMPLETE šest pravilnih odgovorov. Obe oznaki preveri na obeh napravah. CONTINUOUS preverja isti povezani PeerConnection. Končaj klic. Ponovi z drugo tablico.
5. Preveri zaključek seje. Odstrani izključno lastno preusmeritev 39586 in testni paket po preverjanju njegove kontrolne vsote. Ustavi testni strežnik. Ne spreminjaj nastavitev ali podatkov com.rehab2.

Ločeni test z `node --test backend/call-profiles.test.mjs` preverja tudi sočasni sprejem prek HTTP brez laboratorijske preslikave stikov.
