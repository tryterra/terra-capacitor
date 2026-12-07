# terra-capacitor

Wrap TerraiOS and TerraAndroid for capacitor projects

## Capacitor compatibility

| Plugin version | Capacitor version |
| -------------- | ----------------- |
| 2.x            | 8.x               |
| 0.1.x          | 5.x               |

## Install

```bash
npm install terra-capacitor
npx cap sync
```

### iOS

Version 2.x supports both dependency managers used by Capacitor 8 apps:

- CocoaPods: resolved through `TerraCapacitor.podspec`, which pulls in the
  `TerraiOS` pod automatically.
- Swift Package Manager: resolved through `Package.swift`, which pulls in
  `TerraiOS` from https://github.com/tryterra/TerraiOS.

The iOS deployment target is 15.0, in line with Capacitor 8.

#### Apple Health setup

1. In Xcode, select the App target and open **Signing & Capabilities**. Add:
   - **HealthKit**, with **Background Delivery** checked
   - **Background Modes**, with **Background fetch** and
     **Background processing** checked
2. Add these keys to `ios/App/App/Info.plist`:

   | Key                                   | Value                                               |
   | ------------------------------------- | --------------------------------------------------- |
   | `NSHealthShareUsageDescription`       | Why your app reads Health data                      |
   | `NSHealthUpdateUsageDescription`      | Why your app writes Health data                     |
   | `BGTaskSchedulerPermittedIdentifiers` | An array containing `co.tryterra.data.post.request` |

#### Background delivery

The plugin does not turn on background delivery for you, and `schedulerOn` has
no effect on iOS. Call `Terra.setUpBackgroundDelivery()` from your
`AppDelegate` at every launch. It has to run natively in
`application(_:didFinishLaunchingWithOptions:)` because iOS can relaunch your
app in the background to hand over new HealthKit data, before any JavaScript
has loaded.

```swift
import UIKit
import Capacitor
import TerraiOS

@UIApplicationMain
class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
    ) -> Bool {
        Terra.setUpBackgroundDelivery()
        return true
    }
}
```

With CocoaPods, `TerraiOS` is importable from the App target as soon as
`npx cap sync` has run (this is how the example app is set up). With Swift
Package Manager, if Xcode cannot find the `TerraiOS` module, add
https://github.com/tryterra/TerraiOS to the App target as a package
dependency, using the same version range as `Package.swift`.

Background delivery only sends data for a user who has connected through
`initConnection`, and only for the data types enabled for your dev ID in the
[Terra dashboard](https://dashboard.tryterra.co).

### Android

Requires `minSdkVersion` 28 or higher (needed by `terra-android`). Capacitor 8
projects default to compileSdk/targetSdk 36. The plugin uses
`co.tryterra:terra-android` 1.7.4.

#### Health Connect setup

Use `Connections.HEALTH_CONNECT` to read Health Connect.

`terra-android` already merges the Health Connect read permissions and the
`<queries>` entry for the Health Connect app into your manifest. You still
need to give Health Connect a privacy policy screen, or it will not show the
permission dialog. In `android/app/src/main/AndroidManifest.xml`, inside
`<application>`:

```xml
<!-- On the activity that shows your privacy policy (MainActivity in the
     example app). Used on Android 13 and lower. -->
<activity android:name=".MainActivity" ...>
    ...
    <intent-filter>
        <action android:name="androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" />
    </intent-filter>
</activity>

<!-- Used on Android 14 and higher. -->
<activity-alias
    android:name="ViewPermissionUsageActivity"
    android:exported="true"
    android:targetActivity=".MainActivity"
    android:permission="android.permission.START_VIEW_PERMISSION_USAGE">
    <intent-filter>
        <action android:name="android.intent.action.VIEW_PERMISSION_USAGE" />
        <category android:name="android.intent.category.HEALTH_PERMISSIONS" />
    </intent-filter>
</activity-alias>
```

Before you release, apply to Google for access to the Health Connect data types
you read, and remove the permissions you do not use, for example:

```xml
<uses-permission
    android:name="android.permission.health.READ_HEART_RATE"
    tools:node="remove" />
```

(`tools:node` needs `xmlns:tools="http://schemas.android.com/tools"` on the
`<manifest>` element.)

Things to know when connecting through this plugin:

- Health Connect must be installed and available on the device. On Android 13
  and lower it is a separate app from Google Play. Otherwise `initConnection`
  fails with a "Health Connect is not available" error.
- `initConnection` can resolve as soon as the Health Connect permission screen
  opens, before the user has finished granting access. Read data after the
  user is back in your app.
- With `schedulerOn: true`, Terra also asks for Health Connect's background-read
  permission. If the user grants it after `initConnection` has resolved, Terra
  schedules background sync to your webhook the next time `initTerra` runs, so
  call `initTerra` on every app launch.

#### Google Fit (deprecated)

`Connections.GOOGLE` still works so existing integrations do not break, but
Google Fit has been shut down. On `terra-android` 1.x it already reads through
Health Connect while registering the user with Terra under the legacy Google Fit
provider. Use `Connections.HEALTH_CONNECT` for new integrations.

## Usage

### Auth tokens

`initConnection` needs a single-use auth token for the user. Generate it **on
your backend** and pass it to the app. Never generate it in the app: the call
needs your Terra API key.

```bash
curl --request POST \
  --url https://api.tryterra.co/v2/auth/generateAuthToken \
  --header 'dev-id: <YOUR-DEV-ID>' \
  --header 'x-api-key: <YOUR-API-KEY>'
```

This is the call Terra's 1.x SDK guides use. Terra's API reference marks the
`/auth/generateAuthToken` path as deprecated in favour of `POST /auth/tokens`,
which does the same thing, and says the old path stays available. Both accept
an optional `reference_id` query parameter that binds the token to your user.
See [Authentication](https://docs.tryterra.co/reference/health-and-fitness-api/authentication).

### Connect and read

```typescript
import { Capacitor } from '@capacitor/core';
import { Connections, Terra } from 'terra-capacitor';

const connection =
  Capacitor.getPlatform() === 'ios' ? Connections.APPLE_HEALTH : Connections.HEALTH_CONNECT;

// Call on every app launch.
const init = await Terra.initTerra({ devId: 'YOUR_DEV_ID', referenceId: 'your-user-id' });
if (!init.success) throw new Error(init.error ?? 'initTerra failed');

// Connect once. The connection survives restarts and a token works only once.
const { userId } = await Terra.getUserId({ connection });
if (!userId) {
  const token = await fetchTokenFromYourBackend();
  const res = await Terra.initConnection({
    connection,
    token,
    schedulerOn: true,
    customPermissions: [],
    startIntent: null,
  });
  if (!res.success) throw new Error(res.error ?? 'initConnection failed');
}

// Last 7 days of daily data, returned to the app instead of your webhook.
const endDate = new Date();
const startDate = new Date(endDate.getTime() - 7 * 24 * 60 * 60 * 1000);
const daily = await Terra.getDaily({ connection, startDate, endDate, toWebhook: false });
if (!daily.success) throw new Error(daily.error ?? 'getDaily failed');
const payload = JSON.parse(daily.data ?? 'null');
```

Most methods resolve with `success: false` and an `error` message rather than
rejecting, so check `success` on every result. `getAthlete`, `getMenstruation`
and `activateSensor` are not implemented on Android and reject there.

The [example app](example/) shows the full flow.

## API

<docgen-index>

* [`echo(...)`](#echo)
* [`initTerra(...)`](#initterra)
* [`initConnection(...)`](#initconnection)
* [`getUserId(...)`](#getuserid)
* [`getBody(...)`](#getbody)
* [`getActivity(...)`](#getactivity)
* [`getDaily(...)`](#getdaily)
* [`getNutrition(...)`](#getnutrition)
* [`getMenstruation(...)`](#getmenstruation)
* [`getSleep(...)`](#getsleep)
* [`getAthlete(...)`](#getathlete)
* [`activateSensor()`](#activatesensor)
* [`readGlucoseData()`](#readglucosedata)
* [Interfaces](#interfaces)
* [Type Aliases](#type-aliases)
* [Enums](#enums)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

### echo(...)

```typescript
echo(options: { value: string; }) => Promise<{ value: string; }>
```

| Param         | Type                            |
| ------------- | ------------------------------- |
| **`options`** | <code>{ value: string; }</code> |

**Returns:** <code>Promise&lt;{ value: string; }&gt;</code>

--------------------


### initTerra(...)

```typescript
initTerra(options: { devId: string; referenceId: string | null; }) => Promise<SuccessMessage>
```

| Param         | Type                                                         |
| ------------- | ------------------------------------------------------------ |
| **`options`** | <code>{ devId: string; referenceId: string \| null; }</code> |

**Returns:** <code>Promise&lt;<a href="#successmessage">SuccessMessage</a>&gt;</code>

--------------------


### initConnection(...)

```typescript
initConnection(options: { connection: Connections; token: string; schedulerOn: boolean; customPermissions: CustomPermissions[]; startIntent: string | null; }) => Promise<any>
```

Connect the user to a health data source and show its permission screen.

`token` is a single-use SDK auth token that your backend generates with
Terra's API. Never call that endpoint from the app: it needs your Terra
API key.

On Android, Health Connect connections request background-read access
when `schedulerOn` is true. On iOS `schedulerOn` has no effect; call
`Terra.setUpBackgroundDelivery()` from your AppDelegate instead.

| Param         | Type                                                                                                                                                                           |
| ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; token: string; schedulerOn: boolean; customPermissions: CustomPermissions[]; startIntent: string \| null; }</code> |

**Returns:** <code>Promise&lt;any&gt;</code>

--------------------


### getUserId(...)

```typescript
getUserId(options: { connection: Connections; }) => Promise<GetUserId>
```

| Param         | Type                                                                 |
| ------------- | -------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; }</code> |

**Returns:** <code>Promise&lt;<a href="#getuserid">GetUserId</a>&gt;</code>

--------------------


### getBody(...)

```typescript
getBody(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getActivity(...)

```typescript
getActivity(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getDaily(...)

```typescript
getDaily(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getNutrition(...)

```typescript
getNutrition(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getMenstruation(...)

```typescript
getMenstruation(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getSleep(...)

```typescript
getSleep(options: { connection: Connections; startDate: Date; endDate: Date; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                                                                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; startDate: <a href="#date">Date</a>; endDate: <a href="#date">Date</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### getAthlete(...)

```typescript
getAthlete(options: { connection: Connections; toWebhook: boolean; }) => Promise<DataMessage>
```

| Param         | Type                                                                                     |
| ------------- | ---------------------------------------------------------------------------------------- |
| **`options`** | <code>{ connection: <a href="#connections">Connections</a>; toWebhook: boolean; }</code> |

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### activateSensor()

```typescript
activateSensor() => Promise<DataMessage>
```

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### readGlucoseData()

```typescript
readGlucoseData() => Promise<DataMessage>
```

**Returns:** <code>Promise&lt;<a href="#datamessage">DataMessage</a>&gt;</code>

--------------------


### Interfaces


#### DataMessage

| Prop          | Type                        | Description                                                                                                |
| ------------- | --------------------------- | ---------------------------------------------------------------------------------------------------------- |
| **`success`** | <code>boolean</code>        |                                                                                                            |
| **`data`**    | <code>string \| null</code> | The payload as a JSON-encoded string. Parse it with `JSON.parse`. Missing or null when the request failed. |
| **`error`**   | <code>string \| null</code> | Why the request failed. Missing when it succeeded.                                                         |


#### Date

Enables basic storage and retrieval of dates and times.

| Method                 | Signature                                                                                                    | Description                                                                                                                             |
| ---------------------- | ------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------- |
| **toString**           | () =&gt; string                                                                                              | Returns a string representation of a date. The format of the string depends on the locale.                                              |
| **toDateString**       | () =&gt; string                                                                                              | Returns a date as a string value.                                                                                                       |
| **toTimeString**       | () =&gt; string                                                                                              | Returns a time as a string value.                                                                                                       |
| **toLocaleString**     | () =&gt; string                                                                                              | Returns a value as a string value appropriate to the host environment's current locale.                                                 |
| **toLocaleDateString** | () =&gt; string                                                                                              | Returns a date as a string value appropriate to the host environment's current locale.                                                  |
| **toLocaleTimeString** | () =&gt; string                                                                                              | Returns a time as a string value appropriate to the host environment's current locale.                                                  |
| **valueOf**            | () =&gt; number                                                                                              | Returns the stored time value in milliseconds since midnight, January 1, 1970 UTC.                                                      |
| **getTime**            | () =&gt; number                                                                                              | Gets the time value in milliseconds.                                                                                                    |
| **getFullYear**        | () =&gt; number                                                                                              | Gets the year, using local time.                                                                                                        |
| **getUTCFullYear**     | () =&gt; number                                                                                              | Gets the year using Universal Coordinated Time (UTC).                                                                                   |
| **getMonth**           | () =&gt; number                                                                                              | Gets the month, using local time.                                                                                                       |
| **getUTCMonth**        | () =&gt; number                                                                                              | Gets the month of a <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                             |
| **getDate**            | () =&gt; number                                                                                              | Gets the day-of-the-month, using local time.                                                                                            |
| **getUTCDate**         | () =&gt; number                                                                                              | Gets the day-of-the-month, using Universal Coordinated Time (UTC).                                                                      |
| **getDay**             | () =&gt; number                                                                                              | Gets the day of the week, using local time.                                                                                             |
| **getUTCDay**          | () =&gt; number                                                                                              | Gets the day of the week using Universal Coordinated Time (UTC).                                                                        |
| **getHours**           | () =&gt; number                                                                                              | Gets the hours in a date, using local time.                                                                                             |
| **getUTCHours**        | () =&gt; number                                                                                              | Gets the hours value in a <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                       |
| **getMinutes**         | () =&gt; number                                                                                              | Gets the minutes of a <a href="#date">Date</a> object, using local time.                                                                |
| **getUTCMinutes**      | () =&gt; number                                                                                              | Gets the minutes of a <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                           |
| **getSeconds**         | () =&gt; number                                                                                              | Gets the seconds of a <a href="#date">Date</a> object, using local time.                                                                |
| **getUTCSeconds**      | () =&gt; number                                                                                              | Gets the seconds of a <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                           |
| **getMilliseconds**    | () =&gt; number                                                                                              | Gets the milliseconds of a <a href="#date">Date</a>, using local time.                                                                  |
| **getUTCMilliseconds** | () =&gt; number                                                                                              | Gets the milliseconds of a <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                      |
| **getTimezoneOffset**  | () =&gt; number                                                                                              | Gets the difference in minutes between the time on the local computer and Universal Coordinated Time (UTC).                             |
| **setTime**            | (time: number) =&gt; number                                                                                  | Sets the date and time value in the <a href="#date">Date</a> object.                                                                    |
| **setMilliseconds**    | (ms: number) =&gt; number                                                                                    | Sets the milliseconds value in the <a href="#date">Date</a> object using local time.                                                    |
| **setUTCMilliseconds** | (ms: number) =&gt; number                                                                                    | Sets the milliseconds value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                              |
| **setSeconds**         | (sec: number, ms?: number \| undefined) =&gt; number                                                         | Sets the seconds value in the <a href="#date">Date</a> object using local time.                                                         |
| **setUTCSeconds**      | (sec: number, ms?: number \| undefined) =&gt; number                                                         | Sets the seconds value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                   |
| **setMinutes**         | (min: number, sec?: number \| undefined, ms?: number \| undefined) =&gt; number                              | Sets the minutes value in the <a href="#date">Date</a> object using local time.                                                         |
| **setUTCMinutes**      | (min: number, sec?: number \| undefined, ms?: number \| undefined) =&gt; number                              | Sets the minutes value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                   |
| **setHours**           | (hours: number, min?: number \| undefined, sec?: number \| undefined, ms?: number \| undefined) =&gt; number | Sets the hour value in the <a href="#date">Date</a> object using local time.                                                            |
| **setUTCHours**        | (hours: number, min?: number \| undefined, sec?: number \| undefined, ms?: number \| undefined) =&gt; number | Sets the hours value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                     |
| **setDate**            | (date: number) =&gt; number                                                                                  | Sets the numeric day-of-the-month value of the <a href="#date">Date</a> object using local time.                                        |
| **setUTCDate**         | (date: number) =&gt; number                                                                                  | Sets the numeric day of the month in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                        |
| **setMonth**           | (month: number, date?: number \| undefined) =&gt; number                                                     | Sets the month value in the <a href="#date">Date</a> object using local time.                                                           |
| **setUTCMonth**        | (month: number, date?: number \| undefined) =&gt; number                                                     | Sets the month value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                     |
| **setFullYear**        | (year: number, month?: number \| undefined, date?: number \| undefined) =&gt; number                         | Sets the year of the <a href="#date">Date</a> object using local time.                                                                  |
| **setUTCFullYear**     | (year: number, month?: number \| undefined, date?: number \| undefined) =&gt; number                         | Sets the year value in the <a href="#date">Date</a> object using Universal Coordinated Time (UTC).                                      |
| **toUTCString**        | () =&gt; string                                                                                              | Returns a date converted to a string using Universal Coordinated Time (UTC).                                                            |
| **toISOString**        | () =&gt; string                                                                                              | Returns a date as a string value in ISO format.                                                                                         |
| **toJSON**             | (key?: any) =&gt; string                                                                                     | Used by the JSON.stringify method to enable the transformation of an object's data for JavaScript Object Notation (JSON) serialization. |


### Type Aliases


#### SuccessMessage

<code>{ success: boolean; error: string | null; }</code>


#### GetUserId

<code>{ success: boolean; userId: string | null; }</code>


### Enums


#### Connections

| Members               | Value                          | Description                                                                                                                                                                                                                                                                                                     |
| --------------------- | ------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`APPLE_HEALTH`**    | <code>'APPLE_HEALTH'</code>    | Apple Health (HealthKit). iOS only.                                                                                                                                                                                                                                                                             |
| **`FREESTYLE_LIBRE`** | <code>'FREESTYLE_LIBRE'</code> | FreeStyle Libre sensor over NFC.                                                                                                                                                                                                                                                                                |
| **`GOOGLE`**          | <code>'GOOGLE'</code>          | Deprecated: use `HEALTH_CONNECT`. Legacy Google Fit connection, Android only. Google Fit has been shut down. On terra-android 1.x this connection already reads through Health Connect, but the user is registered with Terra under the legacy `GOOGLEFIT` provider. Use `HEALTH_CONNECT` for new integrations. |
| **`SAMSUNG`**         | <code>'SAMSUNG'</code>         | Samsung Health. Android only.                                                                                                                                                                                                                                                                                   |
| **`HEALTH_CONNECT`**  | <code>'HEALTH_CONNECT'</code>  | Health Connect. Android only. Requires the Health Connect manifest setup described in the README.                                                                                                                                                                                                               |


#### CustomPermissions

| Members                       | Value                                  |
| ----------------------------- | -------------------------------------- |
| **`WORKOUT_TYPES`**           | <code>'WORKOUT_TYPES'</code>           |
| **`ACTIVITY_SUMMARY`**        | <code>'ACTIVITY_SUMMARY'</code>        |
| **`LOCATION`**                | <code>'LOCATION'</code>                |
| **`CALORIES`**                | <code>'CALORIES'</code>                |
| **`STEPS`**                   | <code>'STEPS'</code>                   |
| **`HEART_RATE`**              | <code>'HEART_RATE'</code>              |
| **`HEART_RATE_VARIABILITY`**  | <code>'HEART_RATE_VARIABILITY'</code>  |
| **`VO2MAX`**                  | <code>'VO2MAX'</code>                  |
| **`HEIGHT`**                  | <code>'HEIGHT'</code>                  |
| **`ACTIVE_DURATIONS`**        | <code>'ACTIVE_DURATIONS'</code>        |
| **`WEIGHT`**                  | <code>'WEIGHT'</code>                  |
| **`FLIGHTS_CLIMBED`**         | <code>'FLIGHTS_CLIMBED'</code>         |
| **`BMI`**                     | <code>'BMI'</code>                     |
| **`BODY_FAT`**                | <code>'BODY_FAT'</code>                |
| **`EXERCISE_DISTANCE`**       | <code>'EXERCISE_DISTANCE'</code>       |
| **`GENDER`**                  | <code>'GENDER'</code>                  |
| **`DATE_OF_BIRTH`**           | <code>'DATE_OF_BIRTH'</code>           |
| **`BASAL_ENERGY_BURNED`**     | <code>'BASAL_ENERGY_BURNED'</code>     |
| **`SWIMMING_SUMMARY`**        | <code>'SWIMMING_SUMMARY'</code>        |
| **`RESTING_HEART_RATE`**      | <code>'RESTING_HEART_RATE'</code>      |
| **`BLOOD_PRESSURE`**          | <code>'BLOOD_PRESSURE'</code>          |
| **`BLOOD_GLUCOSE`**           | <code>'BLOOD_GLUCOSE'</code>           |
| **`BODY_TEMPERATURE`**        | <code>'BODY_TEMPERATURE'</code>        |
| **`MINDFULNESS`**             | <code>'MINDFULNESS'</code>             |
| **`LEAN_BODY_MASS`**          | <code>'LEAN_BODY_MASS'</code>          |
| **`OXYGEN_SATURATION`**       | <code>'OXYGEN_SATURATION'</code>       |
| **`SLEEP_ANALYSIS`**          | <code>'SLEEP_ANALYSIS'</code>          |
| **`RESPIRATORY_RATE`**        | <code>'RESPIRATORY_RATE'</code>        |
| **`NUTRITION_SODIUM`**        | <code>'NUTRITION_SODIUM'</code>        |
| **`NUTRITION_PROTEIN`**       | <code>'NUTRITION_PROTEIN'</code>       |
| **`NUTRITION_CARBOHYDRATES`** | <code>'NUTRITION_CARBOHYDRATES'</code> |
| **`NUTRITION_FIBRE`**         | <code>'NUTRITION_FIBRE'</code>         |
| **`NUTRITION_FAT_TOTAL`**     | <code>'NUTRITION_FAT_TOTAL'</code>     |
| **`NUTRITION_SUGAR`**         | <code>'NUTRITION_SUGAR'</code>         |
| **`NUTRITION_VITAMIN_C`**     | <code>'NUTRITION_VITAMIN_C'</code>     |
| **`NUTRITION_VITAMIN_A`**     | <code>'NUTRITION_VITAMIN_A'</code>     |
| **`NUTRITION_CALORIES`**      | <code>'NUTRITION_CALORIES'</code>      |
| **`NUTRITION_WATER`**         | <code>'NUTRITION_WATER'</code>         |
| **`NUTRITION_CHOLESTEROL`**   | <code>'NUTRITION_CHOLESTEROL'</code>   |

</docgen-api>
