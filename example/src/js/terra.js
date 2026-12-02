import { Capacitor } from '@capacitor/core';
import { Connections, Terra } from 'terra-capacitor';

import { TERRA_CONFIG } from './config';

const DAY_MS = 24 * 60 * 60 * 1000;

// The plugin resolves failures as { success: false, error } instead of
// rejecting, so turn them into thrown errors to keep one error path.
function unwrap(step, result) {
  if (!result || !result.success) {
    throw new Error(`${step} failed: ${(result && result.error) || 'no error message returned'}`);
  }
  return result;
}

/**
 * Apple Health on iOS, Health Connect on Android.
 */
export function connectionForPlatform() {
  const platform = Capacitor.getPlatform();
  if (platform === 'ios') return Connections.APPLE_HEALTH;
  if (platform === 'android') return Connections.HEALTH_CONNECT;
  throw new Error(`Terra needs a native iOS or Android app. Current platform: ${platform}`);
}

/**
 * Initialise Terra, then connect the user if they are not connected yet.
 * Call this on every app launch.
 */
export async function connect(connection, log) {
  if (!TERRA_CONFIG.devId) {
    throw new Error('Set devId in src/js/config.js');
  }

  unwrap('initTerra', await Terra.initTerra({ devId: TERRA_CONFIG.devId, referenceId: TERRA_CONFIG.referenceId }));
  log('initTerra: ok');

  // A connection survives app restarts, and a token works only once, so skip
  // initConnection when this device is already connected.
  const { userId } = await Terra.getUserId({ connection });
  if (userId) {
    log(`Already connected as Terra user ${userId}`);
    return userId;
  }

  if (!TERRA_CONFIG.authToken) {
    throw new Error('Set authToken in src/js/config.js. Generate it on your backend, see the comment there.');
  }

  unwrap(
    'initConnection',
    await Terra.initConnection({
      connection,
      token: TERRA_CONFIG.authToken,
      // Android: also asks for Health Connect background access so Terra can
      // keep syncing to your webhook. iOS ignores it; see the README.
      schedulerOn: true,
      // Empty means every data type enabled for your dev ID in the dashboard.
      customPermissions: [],
      // Only used by FreeStyle Libre on Android.
      startIntent: null,
    }),
  );

  const connected = await Terra.getUserId({ connection });
  log(`initConnection: ok, Terra user ${connected.userId}`);
  return connected.userId;
}

function summarise(data) {
  if (!data) return 'no payload';
  try {
    const payload = JSON.parse(data);
    if (Array.isArray(payload.data)) return `${payload.data.length} record(s)`;
    return 'payload received';
  } catch (e) {
    return 'payload is not valid JSON';
  }
}

/**
 * Read the last 7 days of each data type back into the app.
 *
 * toWebhook: false returns the data to the app. Use true to have Terra send it
 * to your webhook instead, which is what production apps usually want.
 */
export async function readLastSevenDays(connection, log) {
  const endDate = new Date();
  const startDate = new Date(endDate.getTime() - 7 * DAY_MS);
  const range = { connection, startDate, endDate, toWebhook: false };
  const results = {};

  const reads = [
    ['getDaily', () => Terra.getDaily(range)],
    ['getActivity', () => Terra.getActivity(range)],
    ['getSleep', () => Terra.getSleep(range)],
    ['getBody', () => Terra.getBody(range)],
  ];

  for (const [name, read] of reads) {
    const result = unwrap(name, await read());
    results[name] = result.data;
    log(`${name}: ${summarise(result.data)}`);
  }
  return results;
}
