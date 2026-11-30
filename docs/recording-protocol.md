# Recording protocol

Goal: build a set of real, annotated trips (metro line D and tram T4 in Lyon) to tune the detection engine.

## During a trip

1. **Before entering the station** (or boarding the bus): choose the mode (Metro, Tram, Bus, Train), type the trip (e.g. "D vers Gare de Vénissieux"), then **Start**. Allow location and motion the first time.
2. Phone in your pocket as usual. The screen can be locked.
3. Tap the markers **as soon as possible**:

| Marker | When |
|---|---|
| **Boarded** | the doors close with you inside |
| **Stopped** | the vehicle is completely still at a station |
| **Departing** | the vehicle starts moving again |
| **Got off** | you have set foot on the arrival platform or sidewalk |

4. **Stop the recording** once you are out of the station.

### With a transfer

Keep **a single recording** from departure to arrival, for example "D Parilly → Guillotière puis T1 → Croix-Luizet". At the transfer, tap **Got off** when leaving the metro, walk (it is useful), then **Boarded** in the tram: Recorder asks you each time what you are boarding (Metro, Tram, Bus, Train). The walk and the wait on the platform are kept: they help learn to tell them apart from the ride on board.

The same guide is in the app ("?" button, shown on first launch). Each tap makes the phone vibrate: no need to look at the screen to know it was registered. A marker a few seconds late is still useful; a forgotten marker much less so, so tap anyway as soon as you remember.

## Collection target

- **10 trips per line and per direction**: D in both directions, T4 in both directions, so 40 trips.
- Mix **off-peak** and **peak hours** (crowded trains, longer stops).
- Vary the phone's position (trouser pocket, jacket pocket, bag) and note it in the trip field if it is unusual.

## Getting the data

- **Export** button next to a recording: zip through the share sheet (AirDrop, mail, Files...).
- Or the **Files > On My iPhone > Recorder** app.

Then check on Arch:

```bash
./gradlew :tools:inspect:run --args="path/to/export.zip"
```

The tool shows the duration, the actual sampling rates, GPS gaps (underground sections), the markers and the battery used.
