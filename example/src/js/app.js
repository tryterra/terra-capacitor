import { SplashScreen } from '@capacitor/splash-screen';

import { connect, connectionForPlatform, readLastSevenDays } from './terra';

window.customElements.define(
  'terra-demo',
  class extends HTMLElement {
    constructor() {
      super();
      const root = this.attachShadow({ mode: 'open' });
      root.innerHTML = `
    <style>
      :host {
        display: block;
        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
        padding: calc(env(safe-area-inset-top) + 16px) 16px calc(env(safe-area-inset-bottom) + 16px);
        color: #111;
      }
      h1 { font-size: 1.25em; margin: 0 0 4px; }
      p { margin: 0 0 16px; color: #555; }
      .actions { display: flex; gap: 8px; margin-bottom: 16px; }
      button {
        flex: 1;
        padding: 12px;
        border: 0;
        border-radius: 8px;
        background: #111;
        color: #fff;
        font-size: 1em;
      }
      button:disabled { opacity: 0.4; }
      pre {
        margin: 0;
        padding: 12px;
        border-radius: 8px;
        background: #f4f4f5;
        font-size: 0.8em;
        white-space: pre-wrap;
        word-break: break-word;
      }
    </style>
    <h1>Terra Capacitor example</h1>
    <p id="connection"></p>
    <div class="actions">
      <button id="connect">Connect</button>
      <button id="read" disabled>Read last 7 days</button>
    </div>
    <pre id="log"></pre>
    `;
    }

    connectedCallback() {
      SplashScreen.hide();

      const root = this.shadowRoot;
      const connectButton = root.querySelector('#connect');
      const readButton = root.querySelector('#read');
      const logEl = root.querySelector('#log');
      const log = (line) => {
        logEl.textContent += `${line}\n`;
      };
      const fail = (error) => log(`Error: ${error.message || error}`);

      let connection;
      try {
        connection = connectionForPlatform();
        root.querySelector('#connection').textContent = `Connection: ${connection}`;
      } catch (error) {
        connectButton.disabled = true;
        fail(error);
        return;
      }

      connectButton.addEventListener('click', () => {
        connectButton.disabled = true;
        connect(connection, log)
          .then(() => {
            readButton.disabled = false;
            return readLastSevenDays(connection, log);
          })
          .catch(fail)
          .finally(() => {
            connectButton.disabled = false;
          });
      });

      readButton.addEventListener('click', () => {
        readButton.disabled = true;
        readLastSevenDays(connection, log)
          .catch(fail)
          .finally(() => {
            readButton.disabled = false;
          });
      });
    }
  },
);
