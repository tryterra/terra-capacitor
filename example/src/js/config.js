// -----------------------------------------------------------------------------
// Example configuration. Fill these in before running the app.
// -----------------------------------------------------------------------------
//
// Do not ship real values in source control. This file exists so the example
// has one obvious place to put them.

export const TERRA_CONFIG = {
  // Your Terra developer ID, from https://dashboard.tryterra.co.
  // It identifies your Terra account and is safe to embed in an app.
  devId: '',

  // Your own identifier for the signed-in user (for example your database
  // user ID). Terra sends it back on every webhook so you can match data to
  // the user. Use null if you do not need it.
  referenceId: null,

  // A single-use SDK auth token for this user.
  //
  // Generate it on YOUR BACKEND, never in the app:
  //
  //   curl --request POST \
  //     --url https://api.tryterra.co/v2/auth/generateAuthToken \
  //     --header 'dev-id: <YOUR-DEV-ID>' \
  //     --header 'x-api-key: <YOUR-API-KEY>'
  //
  // The call needs your Terra API key, which must never be bundled into a
  // mobile app. In a real app, fetch the token from your own backend right
  // before calling initConnection. For a quick local test you can paste a
  // freshly generated token here. Each token works once.
  authToken: '',
};
