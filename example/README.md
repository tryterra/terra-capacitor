# terra-capacitor example

A minimal Capacitor 8 app that connects a user to Terra and reads their health
data back into the app:

- iOS connects to Apple Health (`Connections.APPLE_HEALTH`).
- Android connects to Health Connect (`Connections.HEALTH_CONNECT`).

Tap **Connect** to run `initTerra`, then `initConnection` if this device is not
connected yet, then read the last 7 days of daily, activity, sleep and body
data. Tap **Read last 7 days** to read again. Each step and any error is
printed on screen.

The Terra calls live in [`src/js/terra.js`](src/js/terra.js). The UI is in
[`src/js/app.js`](src/js/app.js).

## Configure

Open [`src/js/config.js`](src/js/config.js) and fill in:

- `devId`: your Terra developer ID, from the
  [Terra dashboard](https://dashboard.tryterra.co).
- `referenceId`: your own ID for the user, or `null`.
- `authToken`: a single-use SDK auth token.

The auth token must be generated **on your backend**, because the call needs
your Terra API key, which must never ship inside an app:

```bash
curl --request POST \
  --url https://api.tryterra.co/v2/auth/generateAuthToken \
  --header 'dev-id: <YOUR-DEV-ID>' \
  --header 'x-api-key: <YOUR-API-KEY>'
```

For a quick local test you can paste a freshly generated token into
`config.js`. In a real app, have your backend generate the token and return it
to the app right before `initConnection`. A token works once. After a
successful connection the app skips `initConnection` on later launches, because
`getUserId` already returns the Terra user ID.

## Run

The example uses the plugin from the repository root (`"terra-capacitor":
"file:.."`), so build the plugin first.

```bash
# from the repository root
npm install
npm run build

# then in example/
cd example
npm install
npm run build
npx cap sync
```

### iOS

```bash
npx cap open ios
```

Select your own development team under **Signing & Capabilities**, then run
on a physical iPhone. HealthKit has no data on the simulator unless you add it
in the Health app there.

The project is already set up for Apple Health and background delivery:

- `App/App.entitlements` turns on HealthKit with background delivery.
- `App/Info.plist` has the Health usage descriptions, the `fetch` and
  `processing` background modes, and `co.tryterra.data.post.request` in
  `BGTaskSchedulerPermittedIdentifiers`.
- `App/AppDelegate.swift` calls `Terra.setUpBackgroundDelivery()` in
  `application(_:didFinishLaunchingWithOptions:)`. This has to be native code:
  iOS can relaunch the app in the background to deliver new HealthKit data,
  before any JavaScript runs.

### Android

```bash
npx cap open android
```

Run on a device or emulator with Health Connect available. On Android 13 and
lower, install the Health Connect app from Google Play first. Add some data in
Health Connect (or connect an app that writes to it) so there is something to
read.

`android/app/src/main/AndroidManifest.xml` routes Health Connect's privacy
policy links to `MainActivity`, with an intent filter for Android 13 and lower
and an `activity-alias` for Android 14 and higher. Without these, Health
Connect does not show its permission screen. A production app should point
them at a screen that shows its privacy policy.

The Health Connect permission screen can still be open when `initConnection`
resolves. If the first read comes back empty, grant access and tap
**Read last 7 days** again.
