# NutriTrack

App Android nativa (Kotlin + Jetpack Compose, Material 3 dark) per tracking nutrizionale, bilancio energetico e macro. 100% offline-first (Room); la rete serve solo per Open Food Facts.

## Scaricare l'APK
Ogni push su `main` compila l'app con GitHub Actions (`.github/workflows/build-apk.yml`):
- **Releases › latest**: `NutriTrack-release.apk` (link stabile da aprire dal telefono);
- in alternativa, tab **Actions** › ultima esecuzione › *Artifacts*.

Le build sono firmate con il keystore `app/debug.keystore` del repo, quindi ogni nuova versione si installa sopra la precedente. Per una firma privata aggiungi i secret `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` (cambiando firma va disinstallata la versione precedente).

## Architettura
```
domain/   model, engine (calcoli puri, testati), repository (interfacce), usecase
data/     Room (entity, dao, seed alimenti), Open Food Facts (Retrofit), repository impl
health/   Health Connect (passi, calorie attive)
notifications/  AlarmManager esatto + BootReceiver, WorkManager per l'acqua
ui/       Compose: onboarding/profilo, dashboard, diario, ricerca+scanner, sport, progressi, impostazioni
```

## Logica nutrizionale
- **BMR**: Katch-McArdle con % massa grassa, altrimenti Mifflin-St Jeor. **TDEE** = BMR × fattore attività (1.2 / 1.375 / 1.55 / 1.725).
- **Obiettivi**: dimagrimento −300/−500, ricomposizione −200 (proteine 2.2 g/kg), mantenimento, massa +250/+400. Minimo di sicurezza: mai sotto BMR (e 1500/1200 kcal).
- **Macro**: proteine e grassi in g/kg di un peso di riferimento (corretto per sovrappeso), grassi ≥ 20% kcal, carboidrati a completamento; fibre 14 g/1000 kcal; acqua 35 ml/kg. Tutto sovrascrivibile in Impostazioni.
- **Sport**: kcal nette = (MET − 1) × kg × ore (la quota a riposo è già nel TDEE) oppure kcal manuali. Le kcal extra vanno 70% carboidrati, 20% proteine, 10% grassi; +500 ml acqua/ora.
- **Health Connect anti-doppio conteggio**: si sommano solo i passi oltre la soglia del livello di attività (4000/6500/9000/12000) e non attribuibili agli allenamenti già registrati.
- **Stato**: In target se entro ±5% (min 100 kcal) dal target dinamico; mostrato anche il deficit/surplus reale rispetto al dispendio totale.
- **Colma il gap**: ricerca greedy di 1–3 alimenti con porzione ottimizzata che minimizza l'errore sui macro mancanti senza sforare le kcal.
- **Piano del giorno**: sedentaria (fattore 1.2), normale (livello del profilo) o sport. Lo sport previsto entra subito nel target e viene sostituito, mai sommato, da quello registrato.
- **Pasti fuori**: stime alte per tipo di locale; una volta prenotati riservano kcal e macro finché non passano nel diario.
- **Menù consigliato**: ricettario interno e pasti salvati, porzioni ottimizzate sui macro rimasti nelle fasce ancora aperte, nel rispetto di allergie e altre condizioni.
- **Ordine per frequenza**: locali, sport, quantità d'acqua, alimenti e pasti salvati mostrano per primi i più usati.
- **Peso**: media mobile su 7 giorni di calendario e velocità kg/settimana.
